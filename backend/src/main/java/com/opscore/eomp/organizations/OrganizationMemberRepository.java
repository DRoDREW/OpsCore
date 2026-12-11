package com.opscore.eomp.organizations;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationMemberRepository extends JpaRepository<OrganizationMemberEntity, UUID> {
    Optional<OrganizationMemberEntity> findByOrganization_IdAndUser_IdAndActiveTrue(
            UUID organizationId, UUID userId);

    Optional<OrganizationMemberEntity> findByOrganization_IdAndUser_Id(UUID organizationId, UUID userId);

    Optional<OrganizationMemberEntity> findByIdAndOrganization_IdAndActiveTrue(UUID id, UUID organizationId);

    Page<OrganizationMemberEntity> findAllByOrganization_IdAndActiveTrue(UUID organizationId, Pageable pageable);

    List<OrganizationMemberEntity> findAllByUser_IdAndActiveTrue(UUID userId);

    boolean existsByOrganization_IdAndUser_IdAndActiveTrue(UUID organizationId, UUID userId);

    long countByOrganization_IdAndRoleCodeAndActiveTrue(UUID organizationId, String roleCode);
}
