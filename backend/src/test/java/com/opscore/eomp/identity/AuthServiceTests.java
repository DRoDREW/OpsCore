package com.opscore.eomp.identity;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.opscore.eomp.organizations.InvitationRepository;
import com.opscore.eomp.organizations.OrganizationEntity;
import com.opscore.eomp.organizations.OrganizationMemberRepository;
import com.opscore.eomp.organizations.OrganizationRepository;
import com.opscore.eomp.shared.audit.AuditService;
import com.opscore.eomp.shared.email.EmailSender;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTests {
    @Test
    void registrationCreatesOrganizationSlugWithoutLeadingOrTrailingSeparators() {
        UserRepository userRepository = mock(UserRepository.class);
        OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
        OrganizationMemberRepository memberRepository = mock(OrganizationMemberRepository.class);
        InvitationRepository invitationRepository = mock(InvitationRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordResetTokenRepository passwordResetTokenRepository = mock(PasswordResetTokenRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        AccessTokenService accessTokenService = mock(AccessTokenService.class);
        AuditService auditService = mock(AuditService.class);
        EmailSender emailSender = mock(EmailSender.class);

        when(userRepository.findByEmail("person@example.test")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("Long-password-123")).thenReturn("encoded-password");
        when(accessTokenService.issue(any(UserEntity.class), any(Instant.class)))
                .thenReturn(new AccessTokenService.Token("access-token", Duration.ofMinutes(15)));

        AuthService authService = new AuthService(
                userRepository,
                organizationRepository,
                memberRepository,
                invitationRepository,
                refreshTokenRepository,
                passwordResetTokenRepository,
                passwordEncoder,
                accessTokenService,
                auditService,
                emailSender,
                true,
                30,
                30,
                "http://localhost:3000");

        authService.register(new AuthenticationDtos.RegisterRequest(
                "Test User", "Person@Example.test", "Long-password-123", "  --A---Company--  "));

        ArgumentCaptor<OrganizationEntity> organizationCaptor = ArgumentCaptor.forClass(OrganizationEntity.class);
        verify(organizationRepository).save(organizationCaptor.capture());
        assertTrue(organizationCaptor.getValue().getSlug().matches("a-company-[a-f0-9]{8}"));
    }
}
