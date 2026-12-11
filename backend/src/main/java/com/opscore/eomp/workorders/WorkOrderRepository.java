package com.opscore.eomp.workorders;

import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkOrderRepository extends JpaRepository<WorkOrderEntity, UUID> {
    Optional<WorkOrderEntity> findByIdAndOrganization_Id(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select workOrder from WorkOrderEntity workOrder
            where workOrder.id = :workOrderId and workOrder.organization.id = :organizationId
            """)
    Optional<WorkOrderEntity> findByIdAndOrganization_IdForUpdate(
            @Param("workOrderId") UUID workOrderId,
            @Param("organizationId") UUID organizationId);

    boolean existsByOrganization_IdAndRequest_Id(UUID organizationId, UUID requestId);

    Page<WorkOrderEntity> findAllByOrganization_Id(UUID organizationId, Pageable pageable);

    @Query("""
            select distinct workOrder from WorkOrderEntity workOrder, WorkOrderAssignmentEntity assignment
            where workOrder.organization.id = :organizationId
              and assignment.workOrder = workOrder
              and assignment.organization.id = :organizationId
              and assignment.member.user.id = :userId
              and assignment.active = true
            """)
    Page<WorkOrderEntity> findAssignedTo(
            @Param("organizationId") UUID organizationId,
            @Param("userId") UUID userId,
            Pageable pageable);
}
