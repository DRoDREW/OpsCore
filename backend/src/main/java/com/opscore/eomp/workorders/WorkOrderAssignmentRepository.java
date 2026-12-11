package com.opscore.eomp.workorders;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkOrderAssignmentRepository extends JpaRepository<WorkOrderAssignmentEntity, UUID> {
    List<WorkOrderAssignmentEntity> findAllByWorkOrder_IdAndOrganization_IdAndActiveTrue(
            UUID workOrderId, UUID organizationId);

    Optional<WorkOrderAssignmentEntity> findByWorkOrder_IdAndOrganization_IdAndMember_User_IdAndActiveTrue(
            UUID workOrderId, UUID organizationId, UUID userId);

    boolean existsByWorkOrder_IdAndOrganization_IdAndMember_User_IdAndActiveTrue(
            UUID workOrderId, UUID organizationId, UUID userId);

    Page<WorkOrderAssignmentEntity> findAllByWorkOrder_IdAndOrganization_IdAndActiveTrue(
            UUID workOrderId, UUID organizationId, Pageable pageable);
}
