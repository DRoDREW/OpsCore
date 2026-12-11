package com.opscore.eomp.organizations;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationRepository extends JpaRepository<OrganizationEntity, UUID> {
    Optional<OrganizationEntity> findByIdAndActiveTrue(UUID id);

    boolean existsBySlug(String slug);
}
