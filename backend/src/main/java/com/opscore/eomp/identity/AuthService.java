package com.opscore.eomp.identity;

import com.opscore.eomp.organizations.InvitationEntity;
import com.opscore.eomp.organizations.InvitationRepository;
import com.opscore.eomp.organizations.OrganizationEntity;
import com.opscore.eomp.organizations.OrganizationMemberEntity;
import com.opscore.eomp.organizations.OrganizationMemberRepository;
import com.opscore.eomp.organizations.OrganizationRepository;
import com.opscore.eomp.organizations.OrganizationRole;
import com.opscore.eomp.shared.api.ApiException;
import com.opscore.eomp.shared.audit.AuditService;
import com.opscore.eomp.shared.email.EmailSender;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private static final String INVALID_CREDENTIALS = "Email or password is incorrect.";
    private static final Logger LOGGER = LoggerFactory.getLogger(AuthService.class);
    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository memberRepository;
    private final InvitationRepository invitationRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenService accessTokenService;
    private final AuditService auditService;
    private final EmailSender emailSender;
    private final SecureRandom secureRandom = new SecureRandom();
    private final boolean registrationEnabled;
    private final long refreshTokenTtlDays;
    private final long passwordResetTokenTtlMinutes;
    private final String frontendUrl;

    public AuthService(
            UserRepository userRepository,
            OrganizationRepository organizationRepository,
            OrganizationMemberRepository memberRepository,
            InvitationRepository invitationRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            PasswordEncoder passwordEncoder,
            AccessTokenService accessTokenService,
            AuditService auditService,
            EmailSender emailSender,
            @Value("${app.registration-enabled}") boolean registrationEnabled,
            @Value("${spring.security.jwt.refresh-token-ttl-days}") long refreshTokenTtlDays,
            @Value("${app.password-reset-token-ttl-minutes}") long passwordResetTokenTtlMinutes,
            @Value("${app.frontend-url}") String frontendUrl) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.memberRepository = memberRepository;
        this.invitationRepository = invitationRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.accessTokenService = accessTokenService;
        this.auditService = auditService;
        this.emailSender = emailSender;
        this.registrationEnabled = registrationEnabled;
        this.refreshTokenTtlDays = refreshTokenTtlDays;
        this.passwordResetTokenTtlMinutes = passwordResetTokenTtlMinutes;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    @Transactional
    public Session register(AuthenticationDtos.RegisterRequest request) {
        if (!registrationEnabled) {
            throw new ApiException(HttpStatus.FORBIDDEN, "REGISTRATION_DISABLED", "Registration is disabled.");
        }
        String email = normalizeEmail(request.email());
        if (userRepository.findByEmail(email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_IN_USE", "An account with this email already exists.");
        }

        UserEntity user = new UserEntity(
                UUID.randomUUID(),
                email,
                passwordEncoder.encode(request.password()),
                request.fullName().trim());
        String slug = slugify(request.organizationName()) + "-" + UUID.randomUUID().toString().substring(0, 8);
        OrganizationEntity organization =
                new OrganizationEntity(UUID.randomUUID(), request.organizationName().trim(), slug);
        userRepository.save(user);
        organizationRepository.save(organization);
        memberRepository.saveAndFlush(new OrganizationMemberEntity(
                UUID.randomUUID(), organization, user, OrganizationRole.ORG_ADMIN.name()));
        auditService.record(organization.getId(), user.getId(), "ORGANIZATION_CREATED", "organization", organization.getId());
        return createSession(user, UUID.randomUUID());
    }

    @Transactional
    public Session login(AuthenticationDtos.LoginRequest request) {
        String email = normalizeEmail(request.email());
        UserEntity user = userRepository.findByEmail(email)
                .filter(UserEntity::isActive)
                .filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", INVALID_CREDENTIALS));
        return createSession(user, UUID.randomUUID());
    }

    @Transactional
    public void requestPasswordReset(String requestedEmail) {
        UserEntity user = userRepository.findByEmail(normalizeEmail(requestedEmail))
                .filter(UserEntity::isActive)
                .orElse(null);
        if (user == null) {
            return;
        }

        Instant now = Instant.now();
        passwordResetTokenRepository.invalidateUnusedForUser(user.getId(), now);
        String rawToken = generateToken();
        PasswordResetTokenEntity resetToken = passwordResetTokenRepository.save(new PasswordResetTokenEntity(
                UUID.randomUUID(),
                user,
                TokenHasher.sha256(rawToken),
                now.plus(passwordResetTokenTtlMinutes, ChronoUnit.MINUTES)));
        String resetLink = frontendUrl + "/reset-password#token=" + rawToken;
        try {
            emailSender.send(
                    user.getEmail(),
                    "Reset your EOMP password",
                    "Use this one-time link to reset your password. It expires in "
                            + passwordResetTokenTtlMinutes + " minutes:\n\n" + resetLink);
        } catch (MailException exception) {
            resetToken.markUsed(now);
            passwordResetTokenRepository.save(resetToken);
            LOGGER.error("Password reset email delivery failed ({}).", exception.getClass().getSimpleName());
        }
    }

    @Transactional
    public void resetPassword(AuthenticationDtos.PasswordResetConfirmRequest request) {
        Instant now = Instant.now();
        PasswordResetTokenEntity resetToken = passwordResetTokenRepository
                .findByTokenHashForUpdate(TokenHasher.sha256(request.token()))
                .filter(token -> token.isUsableAt(now))
                .orElseThrow(() -> new ApiException(
                        HttpStatus.BAD_REQUEST, "PASSWORD_RESET_TOKEN_INVALID", "Reset token is invalid or expired."));
        UserEntity user = resetToken.getUser();
        user.changePasswordHash(passwordEncoder.encode(request.password()));
        resetToken.markUsed(now);
        refreshTokenRepository.revokeAllForUser(user.getId(), now);
        auditService.record(null, user.getId(), "PASSWORD_RESET_COMPLETED", "user", user.getId());
    }

    @Transactional
    public Session acceptInvitation(AuthenticationDtos.InvitationAcceptRequest request) {
        Instant now = Instant.now();
        InvitationEntity invitation = invitationRepository
                .findByTokenHashForUpdate(TokenHasher.sha256(request.token()))
                .filter(candidate -> candidate.getAcceptedAt() == null)
                .filter(candidate -> candidate.getRevokedAt() == null)
                .filter(candidate -> candidate.getExpiresAt().isAfter(now))
                .orElseThrow(() -> new ApiException(
                        HttpStatus.BAD_REQUEST, "INVITATION_INVALID", "Invitation is invalid or expired."));

        String email = normalizeEmail(invitation.getEmail());
        UserEntity user = userRepository.findByEmail(email).orElse(null);
        if (user != null
                && (!user.isActive() || !passwordEncoder.matches(request.password(), user.getPasswordHash()))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", INVALID_CREDENTIALS);
        }
        if (user == null) {
            if (request.fullName() == null || request.fullName().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "NAME_REQUIRED", "Full name is required for a new account.");
            }
            user = userRepository.save(new UserEntity(
                    UUID.randomUUID(),
                    email,
                    passwordEncoder.encode(request.password()),
                    request.fullName().trim()));
        }

        OrganizationMemberEntity member = memberRepository
                .findByOrganization_IdAndUser_Id(invitation.getOrganization().getId(), user.getId())
                .orElse(null);
        if (member == null) {
            member = new OrganizationMemberEntity(
                    UUID.randomUUID(), invitation.getOrganization(), user, invitation.getRoleCode());
        } else if (member.isActive()) {
            throw new ApiException(HttpStatus.CONFLICT, "MEMBERSHIP_EXISTS", "The account is already a member.");
        } else {
            member.activate();
            member.changeRole(invitation.getRoleCode());
        }

        memberRepository.saveAndFlush(member);
        invitation.accept();
        invitationRepository.save(invitation);
        auditService.record(
                invitation.getOrganization().getId(), user.getId(), "INVITATION_ACCEPTED", "organization_member", user.getId());
        return createSession(user, UUID.randomUUID());
    }

    @Transactional
    public RefreshResult refresh(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return RefreshResult.failure();
        }
        Instant now = Instant.now();
        RefreshTokenEntity stored = refreshTokenRepository
                .findByTokenHashForUpdate(TokenHasher.sha256(rawToken))
                .orElse(null);
        if (stored == null) {
            return RefreshResult.failure();
        }
        if (stored.hasBeenRotated()) {
            refreshTokenRepository.revokeFamily(stored.getFamilyId(), now);
            return RefreshResult.failure();
        }
        if (!stored.isUsableAt(now)) {
            return RefreshResult.failure();
        }
        UserEntity user = userRepository.findById(stored.getUserId())
                .filter(UserEntity::isActive)
                .orElse(null);
        if (user == null) {
            refreshTokenRepository.revokeFamily(stored.getFamilyId(), now);
            return RefreshResult.failure();
        }

        stored.rotate(now);
        refreshTokenRepository.save(stored);
        return RefreshResult.success(createSession(user, stored.getFamilyId()));
    }

    @Transactional
    public void logout(String rawToken, UUID authenticatedUserId) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokenRepository
                .findByTokenHashForUpdate(TokenHasher.sha256(rawToken))
                .filter(token -> token.getUserId().equals(authenticatedUserId))
                .ifPresent(token -> refreshTokenRepository.revokeFamily(token.getFamilyId(), Instant.now()));
    }

    private Session createSession(UserEntity user, UUID familyId) {
        Instant now = Instant.now();
        AccessTokenService.Token accessToken = accessTokenService.issue(user, now);
        String refreshToken = generateToken();
        Instant refreshExpiresAt = now.plus(refreshTokenTtlDays, ChronoUnit.DAYS);
        refreshTokenRepository.save(new RefreshTokenEntity(
                UUID.randomUUID(),
                user.getId(),
                TokenHasher.sha256(refreshToken),
                familyId,
                refreshExpiresAt));
        AuthenticationDtos.AuthenticationResponse response = new AuthenticationDtos.AuthenticationResponse(
                accessToken.value(),
                "Bearer",
                accessToken.expiresIn().toSeconds(),
                user.getId(),
                user.getEmail());
        return new Session(response, refreshToken, refreshExpiresAt);
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String slugify(String value) {
        String slug = value.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-)|(-$)", "");
        return slug.isBlank() ? "organization" : slug;
    }

    public record Session(
            AuthenticationDtos.AuthenticationResponse response, String refreshToken, Instant refreshExpiresAt) {
    }

    public record RefreshResult(boolean successful, Session session) {
        static RefreshResult success(Session session) {
            return new RefreshResult(true, session);
        }

        static RefreshResult failure() {
            return new RefreshResult(false, null);
        }
    }
}
