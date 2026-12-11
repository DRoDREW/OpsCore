package com.opscore.eomp.organizations;

import com.opscore.eomp.identity.TokenHasher;
import com.opscore.eomp.shared.api.ApiException;
import com.opscore.eomp.shared.api.PageResponse;
import com.opscore.eomp.shared.audit.AuditService;
import com.opscore.eomp.shared.email.EmailSender;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrganizationService {
    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository memberRepository;
    private final InvitationRepository invitationRepository;
    private final TenantAuthorizationService authorizationService;
    private final AuditService auditService;
    private final EmailSender emailSender;
    private final String frontendUrl;
    private final SecureRandom secureRandom = new SecureRandom();

    public OrganizationService(
            OrganizationRepository organizationRepository,
            OrganizationMemberRepository memberRepository,
            InvitationRepository invitationRepository,
            TenantAuthorizationService authorizationService,
            AuditService auditService,
            EmailSender emailSender,
            @Value("${app.frontend-url}") String frontendUrl) {
        this.organizationRepository = organizationRepository;
        this.memberRepository = memberRepository;
        this.invitationRepository = invitationRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.emailSender = emailSender;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    @Transactional(readOnly = true)
    public List<OrganizationDtos.OrganizationResponse> listForUser(UUID userId) {
        return memberRepository.findAllByUser_IdAndActiveTrue(userId).stream()
                .filter(member -> member.getOrganization().isActive())
                .map(member -> OrganizationDtos.OrganizationResponse.from(member.getOrganization()))
                .toList();
    }

    @Transactional(readOnly = true)
    public OrganizationDtos.OrganizationResponse get(UUID organizationId, UUID actorId) {
        authorizationService.requirePermission(organizationId, actorId, "ORG_READ");
        OrganizationEntity organization = organizationRepository.findByIdAndActiveTrue(organizationId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "ORGANIZATION_NOT_FOUND", "Organization is not available."));
        return OrganizationDtos.OrganizationResponse.from(organization);
    }

    @Transactional
    public OrganizationDtos.OrganizationResponse update(
            UUID organizationId, UUID actorId, OrganizationDtos.UpdateOrganizationRequest request) {
        authorizationService.requirePermission(organizationId, actorId, "ORG_MANAGE");
        OrganizationEntity organization = organizationRepository.findByIdAndActiveTrue(organizationId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "ORGANIZATION_NOT_FOUND", "Organization is not available."));
        organization.updateName(request.name().trim());
        auditService.record(organizationId, actorId, "ORGANIZATION_UPDATED", "organization", organizationId);
        return OrganizationDtos.OrganizationResponse.from(organization);
    }

    @Transactional(readOnly = true)
    public PageResponse<OrganizationDtos.MemberResponse> listMembers(
            UUID organizationId, UUID actorId, Pageable pageable) {
        authorizationService.requirePermission(organizationId, actorId, "ORG_READ");
        return PageResponse.from(memberRepository
                .findAllByOrganization_IdAndActiveTrue(organizationId, pageable)
                .map(OrganizationDtos.MemberResponse::from));
    }

    @Transactional
    public OrganizationDtos.InvitationResponse invite(
            UUID organizationId, UUID actorId, OrganizationDtos.CreateInvitationRequest request) {
        authorizationService.requirePermission(organizationId, actorId, "MEMBER_MANAGE");
        String roleCode = request.roleCode().trim().toUpperCase(Locale.ROOT);
        if (OrganizationRole.fromCode(roleCode).isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ROLE", "Role is not an organization role.");
        }
        OrganizationEntity organization = organizationRepository.findByIdAndActiveTrue(organizationId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "ORGANIZATION_NOT_FOUND", "Organization is not available."));
        String rawToken = generateToken();
        Instant expiresAt = Instant.now().plus(7, ChronoUnit.DAYS);
        invitationRepository.save(new InvitationEntity(
                UUID.randomUUID(),
                organization,
                request.email().trim().toLowerCase(Locale.ROOT),
                roleCode,
                TokenHasher.sha256(rawToken),
                expiresAt,
                memberRepository
                        .findByOrganization_IdAndUser_IdAndActiveTrue(organizationId, actorId)
                        .orElseThrow()
                        .getUser()));
        auditService.record(organizationId, actorId, "INVITATION_CREATED", "organization", organizationId);
        String invitationLink = frontendUrl + "/invitations/accept#token=" + rawToken;
        emailSender.send(
                request.email().trim(),
                "Invitation to join " + organization.getName(),
                "You have been invited to join " + organization.getName() + " as " + roleCode
                        + ". Accept the invitation within 7 days:\n\n" + invitationLink);
        return new OrganizationDtos.InvitationResponse(request.email(), roleCode, expiresAt);
    }

    @Transactional
    public OrganizationDtos.MemberResponse changeRole(
            UUID organizationId, UUID memberId, UUID actorId, OrganizationDtos.UpdateRoleRequest request) {
        authorizationService.requirePermission(organizationId, actorId, "MEMBER_MANAGE");
        String roleCode = request.roleCode().trim().toUpperCase(Locale.ROOT);
        if (OrganizationRole.fromCode(roleCode).isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ROLE", "Role is not an organization role.");
        }
        OrganizationMemberEntity member = findMember(organizationId, memberId);
        if (member.getRoleCode().equals(OrganizationRole.ORG_ADMIN.name())
                && !roleCode.equals(OrganizationRole.ORG_ADMIN.name())
                && memberRepository.countByOrganization_IdAndRoleCodeAndActiveTrue(
                                organizationId, OrganizationRole.ORG_ADMIN.name())
                        == 1) {
            throw new ApiException(HttpStatus.CONFLICT, "LAST_ORG_ADMIN", "An organization must retain an administrator.");
        }
        member.changeRole(roleCode);
        auditService.record(organizationId, actorId, "MEMBER_ROLE_CHANGED", "organization_member", memberId);
        return OrganizationDtos.MemberResponse.from(member);
    }

    @Transactional
    public void deactivateMember(UUID organizationId, UUID memberId, UUID actorId) {
        authorizationService.requirePermission(organizationId, actorId, "MEMBER_MANAGE");
        OrganizationMemberEntity member = findMember(organizationId, memberId);
        if (member.getUser().getId().equals(actorId)) {
            throw new ApiException(HttpStatus.CONFLICT, "CANNOT_DEACTIVATE_SELF", "Administrators cannot deactivate themselves.");
        }
        if (member.getRoleCode().equals(OrganizationRole.ORG_ADMIN.name())
                && memberRepository.countByOrganization_IdAndRoleCodeAndActiveTrue(
                                organizationId, OrganizationRole.ORG_ADMIN.name())
                        == 1) {
            throw new ApiException(HttpStatus.CONFLICT, "LAST_ORG_ADMIN", "An organization must retain an administrator.");
        }
        member.deactivate();
        auditService.record(organizationId, actorId, "MEMBER_DEACTIVATED", "organization_member", memberId);
    }

    private OrganizationMemberEntity findMember(UUID organizationId, UUID memberId) {
        return memberRepository
                .findByIdAndOrganization_IdAndActiveTrue(memberId, organizationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MEMBER_NOT_FOUND", "Member is not available."));
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
