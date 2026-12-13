package com.opscore.eomp.organizations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.opscore.eomp.identity.UserEntity;
import com.opscore.eomp.shared.api.ApiException;
import com.opscore.eomp.shared.audit.AuditService;
import com.opscore.eomp.shared.email.EmailSender;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class OrganizationServiceTests {
    private final OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
    private final OrganizationMemberRepository memberRepository = mock(OrganizationMemberRepository.class);
    private final InvitationRepository invitationRepository = mock(InvitationRepository.class);
    private final TenantAuthorizationService authorizationService = mock(TenantAuthorizationService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final EmailSender emailSender = mock(EmailSender.class);
    private final OrganizationService service = new OrganizationService(
            organizationRepository,
            memberRepository,
            invitationRepository,
            authorizationService,
            auditService,
            emailSender,
            "http://localhost:3000/");

    @Test
    void inviteRejectsRolesOutsideTheOrganizationRoleSet() {
        UUID organizationId = UUID.randomUUID();
        ApiException error = assertThrows(
                ApiException.class,
                () -> service.invite(
                        organizationId,
                        UUID.randomUUID(),
                        new OrganizationDtos.CreateInvitationRequest("member@example.test", "UNRECOGNIZED")));

        assertEquals("INVALID_ROLE", error.getCode());
        verify(organizationRepository, never()).findByIdAndActiveTrue(organizationId);
    }

    @Test
    void changeRoleCannotDemoteTheLastOrganizationAdmin() {
        UUID organizationId = UUID.randomUUID();
        UUID memberId = UUID.randomUUID();
        OrganizationMemberEntity member = mock(OrganizationMemberEntity.class);
        when(memberRepository.findByIdAndOrganization_IdAndActiveTrue(memberId, organizationId))
                .thenReturn(Optional.of(member));
        when(member.getRoleCode()).thenReturn(OrganizationRole.ORG_ADMIN.name());
        when(memberRepository.countByOrganization_IdAndRoleCodeAndActiveTrue(
                        organizationId, OrganizationRole.ORG_ADMIN.name()))
                .thenReturn(1L);

        ApiException error = assertThrows(
                ApiException.class,
                () -> service.changeRole(
                        organizationId,
                        memberId,
                        UUID.randomUUID(),
                        new OrganizationDtos.UpdateRoleRequest(OrganizationRole.TECHNICIAN.name())));

        assertEquals("LAST_ORG_ADMIN", error.getCode());
        verify(member, never()).changeRole(OrganizationRole.TECHNICIAN.name());
    }

    @Test
    void deactivateMemberCannotDeactivateTheActingUser() {
        UUID organizationId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID memberId = UUID.randomUUID();
        OrganizationMemberEntity member = mock(OrganizationMemberEntity.class);
        UserEntity user = mock(UserEntity.class);
        when(memberRepository.findByIdAndOrganization_IdAndActiveTrue(memberId, organizationId))
                .thenReturn(Optional.of(member));
        when(member.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(actorId);

        ApiException error = assertThrows(
                ApiException.class, () -> service.deactivateMember(organizationId, memberId, actorId));

        assertEquals("CANNOT_DEACTIVATE_SELF", error.getCode());
        verify(member, never()).deactivate();
    }

    @Test
    void updateTrimsTheOrganizationNameAndAuditsTheChange() {
        UUID organizationId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        OrganizationEntity organization = new OrganizationEntity(organizationId, "Old name", "org");
        when(organizationRepository.findByIdAndActiveTrue(organizationId)).thenReturn(Optional.of(organization));

        OrganizationDtos.OrganizationResponse response =
                service.update(organizationId, actorId, new OrganizationDtos.UpdateOrganizationRequest("  New name  "));

        assertEquals("New name", organization.getName());
        assertEquals("New name", response.name());
        verify(auditService).record(organizationId, actorId, "ORGANIZATION_UPDATED", "organization", organizationId);
    }

    @Test
    void inviteNormalizesStoredAddressAndSendsAFragmentTokenLink() {
        UUID organizationId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        OrganizationEntity organization = new OrganizationEntity(organizationId, "Ops", "ops");
        UserEntity inviter = new UserEntity(UUID.randomUUID(), "admin@example.test", "hash", "Admin");
        OrganizationMemberEntity member =
                new OrganizationMemberEntity(UUID.randomUUID(), organization, inviter, OrganizationRole.ORG_ADMIN.name());
        when(organizationRepository.findByIdAndActiveTrue(organizationId)).thenReturn(Optional.of(organization));
        when(memberRepository.findByOrganization_IdAndUser_IdAndActiveTrue(organizationId, actorId))
                .thenReturn(Optional.of(member));

        OrganizationDtos.InvitationResponse response = service.invite(
                organizationId,
                actorId,
                new OrganizationDtos.CreateInvitationRequest("  Member@Example.test  ", " technician "));

        ArgumentCaptor<InvitationEntity> invitationCaptor = ArgumentCaptor.forClass(InvitationEntity.class);
        verify(invitationRepository).save(invitationCaptor.capture());
        assertEquals("member@example.test", invitationCaptor.getValue().getEmail());
        assertEquals(OrganizationRole.TECHNICIAN.name(), invitationCaptor.getValue().getRoleCode());
        assertEquals(OrganizationRole.TECHNICIAN.name(), response.roleCode());
        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq("Member@Example.test"), eq("Invitation to join Ops"), bodyCaptor.capture());
        org.junit.jupiter.api.Assertions.assertTrue(bodyCaptor.getValue().contains("/invitations/accept#token="));
    }
}
