package com.opscore.eomp.maintenance;

import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MaintenanceRequestRepository extends JpaRepository<MaintenanceRequestEntity, UUID> {
    Optional<MaintenanceRequestEntity> findByIdAndOrganization_Id(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select request from MaintenanceRequestEntity request
            where request.id = :requestId and request.organization.id = :organizationId
            """)
    Optional<MaintenanceRequestEntity> findByIdAndOrganization_IdForUpdate(
            @Param("requestId") UUID requestId,
            @Param("organizationId") UUID organizationId);

    Page<MaintenanceRequestEntity> findAllByOrganization_Id(UUID organizationId, Pageable pageable);

    Page<MaintenanceRequestEntity> findAllByOrganization_IdAndReporter_Id(
            UUID organizationId, UUID reporterId, Pageable pageable);
}
