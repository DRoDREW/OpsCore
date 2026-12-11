package com.opscore.eomp.shared.audit;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {
    private final JdbcTemplate jdbcTemplate;

    public AuditService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void record(UUID organizationId, UUID actorUserId, String action, String entityType, UUID entityId) {
        jdbcTemplate.update(
                """
                insert into eomp.audit_logs
                    (id, organization_id, actor_user_id, action, entity_type, entity_id, metadata)
                values (?, ?, ?, ?, ?, ?, cast(? as jsonb))
                """,
                UUID.randomUUID(),
                organizationId,
                actorUserId,
                action,
                entityType,
                entityId,
                "{}");
    }
}
