package com.opscore.eomp.organizations;

import com.opscore.eomp.shared.api.ApiException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TenantAuthorizationService {
    private final OrganizationMemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    public TenantAuthorizationService(
            OrganizationMemberRepository memberRepository, JdbcTemplate jdbcTemplate) {
        this.memberRepository = memberRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public OrganizationMemberEntity requirePermission(UUID organizationId, UUID userId, String permissionCode) {
        OrganizationMemberEntity member = requireMember(organizationId, userId);

        if (!hasPermission(member.getRoleCode(), permissionCode)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "The requested action is not permitted.");
        }
        return member;
    }

    @Transactional(readOnly = true)
    public OrganizationMemberEntity requireMember(UUID organizationId, UUID userId) {
        OrganizationMemberEntity member = memberRepository
                .findByOrganization_IdAndUser_IdAndActiveTrue(organizationId, userId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "ORGANIZATION_NOT_FOUND", "Organization is not available."));

        if (!member.getOrganization().isActive() || !member.getUser().isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "The requested action is not permitted.");
        }
        return member;
    }

    @Transactional(readOnly = true)
    public boolean hasPermission(String roleCode, String permissionCode) {
        Boolean allowed = jdbcTemplate.queryForObject(
                """
                select exists (
                    select 1
                    from eomp.role_permissions
                    where role_code = ? and permission_code = ?
                )
                """,
                Boolean.class,
                roleCode,
                permissionCode);
        return Boolean.TRUE.equals(allowed);
    }
}
