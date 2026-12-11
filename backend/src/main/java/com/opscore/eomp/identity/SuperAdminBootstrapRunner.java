package com.opscore.eomp.identity;

import com.opscore.eomp.shared.audit.AuditService;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class SuperAdminBootstrapRunner implements ApplicationRunner {
    private final boolean enabled;
    private final String email;
    private final String password;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;
    private final AuditService auditService;
    private final TransactionTemplate transactionTemplate;

    public SuperAdminBootstrapRunner(
            @Value("${app.bootstrap-super-admin.enabled:false}") boolean enabled,
            @Value("${app.bootstrap-super-admin.email:}") String email,
            @Value("${app.bootstrap-super-admin.password:}") String password,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JdbcTemplate jdbcTemplate,
            AuditService auditService,
            TransactionTemplate transactionTemplate) {
        this.enabled = enabled;
        this.email = email;
        this.password = password;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
        this.auditService = auditService;
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (!enabled) {
            return;
        }
        validateConfiguration();
        transactionTemplate.executeWithoutResult(status -> bootstrap());
    }

    private void bootstrap() {
        Boolean alreadyBootstrapped = jdbcTemplate.queryForObject(
                "select exists (select 1 from eomp.platform_role_assignments where role_code = 'SUPER_ADMIN')",
                Boolean.class);
        if (Boolean.TRUE.equals(alreadyBootstrapped)) {
            throw new IllegalStateException(
                    "Super Admin bootstrap is one-time; disable APP_BOOTSTRAP_SUPER_ADMIN_ENABLED.");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (userRepository.findByEmail(normalizedEmail).isPresent()) {
            throw new IllegalStateException("Bootstrap email already belongs to an account; refusing role escalation.");
        }
        UUID userId = UUID.randomUUID();
        userRepository.saveAndFlush(new UserEntity(
                userId,
                normalizedEmail,
                passwordEncoder.encode(password),
                "Platform Administrator"));
        jdbcTemplate.update(
                "insert into eomp.platform_role_assignments (user_id, role_code) values (?, 'SUPER_ADMIN')",
                userId);
        auditService.record(null, userId, "SUPER_ADMIN_BOOTSTRAPPED", "user", userId);
    }

    private void validateConfiguration() {
        if (email.isBlank() || !email.contains("@")) {
            throw new IllegalStateException("APP_BOOTSTRAP_SUPER_ADMIN_EMAIL must be a valid email address.");
        }
        int passwordBytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (password.length() < 20 || passwordBytes > 72) {
            throw new IllegalStateException(
                    "APP_BOOTSTRAP_SUPER_ADMIN_PASSWORD must be at least 20 characters and at most 72 UTF-8 bytes.");
        }
    }
}
