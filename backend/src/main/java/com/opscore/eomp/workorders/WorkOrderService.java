package com.opscore.eomp.workorders;

import com.opscore.eomp.maintenance.MaintenanceRequestEntity;
import com.opscore.eomp.maintenance.MaintenanceRequestRepository;
import com.opscore.eomp.maintenance.MaintenanceStatus;
import com.opscore.eomp.organizations.OrganizationMemberEntity;
import com.opscore.eomp.organizations.OrganizationMemberRepository;
import com.opscore.eomp.organizations.OrganizationRepository;
import com.opscore.eomp.organizations.TenantAuthorizationService;
import com.opscore.eomp.shared.api.ApiException;
import com.opscore.eomp.shared.api.PageResponse;
import com.opscore.eomp.shared.audit.AuditService;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkOrderService {
    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderAssignmentRepository assignmentRepository;
    private final MaintenanceRequestRepository requestRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository memberRepository;
    private final TenantAuthorizationService authorizationService;
    private final AuditService auditService;
    private final JdbcTemplate jdbcTemplate;

    public WorkOrderService(
            WorkOrderRepository workOrderRepository,
            WorkOrderAssignmentRepository assignmentRepository,
            MaintenanceRequestRepository requestRepository,
            OrganizationRepository organizationRepository,
            OrganizationMemberRepository memberRepository,
            TenantAuthorizationService authorizationService,
            AuditService auditService,
            JdbcTemplate jdbcTemplate) {
        this.workOrderRepository = workOrderRepository;
        this.assignmentRepository = assignmentRepository;
        this.requestRepository = requestRepository;
        this.organizationRepository = organizationRepository;
        this.memberRepository = memberRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public WorkOrderDtos.WorkOrderResponse create(
            UUID organizationId, UUID actorId, WorkOrderDtos.CreateRequest request) {
        authorizationService.requirePermission(organizationId, actorId, "WORK_ORDER_MANAGE");
        MaintenanceRequestEntity maintenanceRequest = requestRepository
                .findByIdAndOrganization_IdForUpdate(request.maintenanceRequestId(), organizationId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "REQUEST_NOT_FOUND", "Maintenance request is not available."));
        if (maintenanceRequest.getStatus() != MaintenanceStatus.APPROVED) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "REQUEST_NOT_APPROVED", "Only approved requests can become work orders.");
        }
        if (workOrderRepository.existsByOrganization_IdAndRequest_Id(organizationId, maintenanceRequest.getId())) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "WORK_ORDER_ALREADY_EXISTS", "A work order already exists for this request.");
        }
        WorkOrderEntity workOrder = new WorkOrderEntity(
                UUID.randomUUID(),
                organizationRepository.findByIdAndActiveTrue(organizationId)
                        .orElseThrow(() -> new ApiException(
                                HttpStatus.NOT_FOUND, "ORGANIZATION_NOT_FOUND", "Organization is not available.")),
                maintenanceRequest,
                request.description().trim(),
                maintenanceRequest.getPriority(),
                request.dueAt());
        workOrderRepository.saveAndFlush(workOrder);
        writeHistory(organizationId, workOrder.getId(), actorId, null, WorkOrderStatus.OPEN, null);
        auditService.record(organizationId, actorId, "WORK_ORDER_CREATED", "work_order", workOrder.getId());
        return response(workOrder);
    }

    @Transactional(readOnly = true)
    public PageResponse<WorkOrderDtos.WorkOrderResponse> list(UUID organizationId, UUID actorId, Pageable pageable) {
        OrganizationMemberEntity member = authorizationService.requireMember(organizationId, actorId);
        Page<WorkOrderEntity> page;
        if (authorizationService.hasPermission(member.getRoleCode(), "WORK_ORDER_READ_ALL")) {
            page = workOrderRepository.findAllByOrganization_Id(organizationId, pageable);
        } else if (authorizationService.hasPermission(member.getRoleCode(), "WORK_ORDER_READ_ASSIGNED")) {
            page = workOrderRepository.findAssignedTo(organizationId, actorId, pageable);
        } else {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "The requested action is not permitted.");
        }
        return PageResponse.from(page.map(this::response));
    }

    @Transactional(readOnly = true)
    public WorkOrderDtos.WorkOrderResponse get(UUID organizationId, UUID workOrderId, UUID actorId) {
        OrganizationMemberEntity member = authorizationService.requireMember(organizationId, actorId);
        WorkOrderEntity workOrder = findWorkOrder(organizationId, workOrderId);
        boolean canReadAll = authorizationService.hasPermission(member.getRoleCode(), "WORK_ORDER_READ_ALL");
        boolean assigned = authorizationService.hasPermission(member.getRoleCode(), "WORK_ORDER_READ_ASSIGNED")
                && assignmentRepository.existsByWorkOrder_IdAndOrganization_IdAndMember_User_IdAndActiveTrue(
                        workOrderId, organizationId, actorId);
        if (!canReadAll && !assigned) {
            throw new ApiException(HttpStatus.NOT_FOUND, "WORK_ORDER_NOT_FOUND", "Work order is not available.");
        }
        return response(workOrder);
    }

    @Transactional
    public WorkOrderDtos.WorkOrderResponse assign(
            UUID organizationId,
            UUID workOrderId,
            UUID actorId,
            WorkOrderDtos.AssignRequest request) {
        authorizationService.requirePermission(organizationId, actorId, "WORK_ORDER_MANAGE");
            WorkOrderEntity workOrder = workOrderRepository
                    .findByIdAndOrganization_IdForUpdate(workOrderId, organizationId)
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.NOT_FOUND, "WORK_ORDER_NOT_FOUND", "Work order is not available."));
        if (workOrder.getStatus() != WorkOrderStatus.OPEN && workOrder.getStatus() != WorkOrderStatus.ASSIGNED) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "ASSIGNMENT_LOCKED", "Assignments cannot change after work has started.");
        }
        Set<UUID> requestedIds = new HashSet<>(request.technicianMemberIds());
        if (requestedIds.size() != request.technicianMemberIds().size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "DUPLICATE_ASSIGNMENT", "Technician IDs must be unique.");
        }

        List<WorkOrderAssignmentEntity> activeAssignments =
                assignmentRepository.findAllByWorkOrder_IdAndOrganization_IdAndActiveTrue(workOrderId, organizationId);
        for (WorkOrderAssignmentEntity assignment : activeAssignments) {
            if (!requestedIds.contains(assignment.getMember().getId())) {
                assignment.unassign(Instant.now());
            }
        }
        Set<UUID> existingIds = activeAssignments.stream()
                .filter(WorkOrderAssignmentEntity::isActive)
                .map(assignment -> assignment.getMember().getId())
                .collect(java.util.stream.Collectors.toSet());
        for (UUID memberId : requestedIds) {
            OrganizationMemberEntity member = memberRepository
                    .findByIdAndOrganization_IdAndActiveTrue(memberId, organizationId)
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.BAD_REQUEST, "INVALID_TECHNICIAN", "A technician is not an active organization member."));
            if (!member.getRoleCode().equals("TECHNICIAN")) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST, "INVALID_TECHNICIAN", "Assignments can only be made to technicians.");
            }
            if (existingIds.contains(memberId)) {
                continue;
            }
            assignmentRepository.save(new WorkOrderAssignmentEntity(
                    UUID.randomUUID(),
                    workOrder.getOrganization(),
                    workOrder,
                    member,
                    actorId));
        }

        WorkOrderStatus previousStatus = workOrder.getStatus();
        if (requestedIds.isEmpty() && previousStatus == WorkOrderStatus.ASSIGNED) {
            workOrder.transition(WorkOrderStatus.OPEN, null);
        } else if (!requestedIds.isEmpty() && previousStatus == WorkOrderStatus.OPEN) {
            workOrder.transition(WorkOrderStatus.ASSIGNED, null);
        }
        if (previousStatus != workOrder.getStatus()) {
            workOrderRepository.saveAndFlush(workOrder);
            writeHistory(organizationId, workOrderId, actorId, previousStatus, workOrder.getStatus(), null);
        }
        auditService.record(organizationId, actorId, "WORK_ORDER_ASSIGNMENTS_CHANGED", "work_order", workOrderId);
        return response(workOrder);
    }

    @Transactional
    public WorkOrderDtos.WorkOrderResponse transition(
            UUID organizationId,
            UUID workOrderId,
            UUID actorId,
            WorkOrderDtos.TransitionRequest request) {
        OrganizationMemberEntity member = authorizationService.requireMember(organizationId, actorId);
        WorkOrderEntity workOrder = findWorkOrder(organizationId, workOrderId);
        if (request.expectedVersion() != workOrder.getVersion()) {
            throw new ApiException(HttpStatus.CONFLICT, "WORK_ORDER_VERSION_CONFLICT", "Work order changed; reload and retry.");
        }
        WorkOrderStatus current = workOrder.getStatus();
        WorkOrderStatus target = request.targetStatus();
        if (!WorkOrderStateMachine.allows(current, target)) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_WORK_ORDER_TRANSITION", "Work order status transition is invalid.");
        }

        boolean manager = authorizationService.hasPermission(member.getRoleCode(), "WORK_ORDER_MANAGE");
        boolean canExecute = authorizationService.hasPermission(member.getRoleCode(), "WORK_ORDER_EXECUTE");
        boolean assigned = assignmentRepository.existsByWorkOrder_IdAndOrganization_IdAndMember_User_IdAndActiveTrue(
                workOrderId, organizationId, actorId);
        if (target == WorkOrderStatus.CANCELLED && !manager) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Only a supervisor or manager can cancel work.");
        }
        if ((target == WorkOrderStatus.IN_PROGRESS || target == WorkOrderStatus.PENDING_VERIFICATION)
                && (!canExecute || (!manager && !assigned))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Only assigned technicians can update this work.");
        }
        if (target == WorkOrderStatus.COMPLETED && !manager) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Only a supervisor or manager can verify work.");
        }
        if ((target == WorkOrderStatus.PENDING_VERIFICATION || target == WorkOrderStatus.COMPLETED
                        || target == WorkOrderStatus.CANCELLED || current == WorkOrderStatus.PENDING_VERIFICATION)
                && (request.reason() == null || request.reason().isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "REASON_REQUIRED", "A reason or completion note is required.");
        }

        MaintenanceStatus priorRequestStatus = workOrder.getRequest().getStatus();
        if (target == WorkOrderStatus.CANCELLED) {
            assignmentRepository
                    .findAllByWorkOrder_IdAndOrganization_IdAndActiveTrue(workOrderId, organizationId)
                    .forEach(assignment -> assignment.unassign(Instant.now()));
        }
        workOrder.transition(target, request.reason() == null ? null : request.reason().trim());
        workOrderRepository.saveAndFlush(workOrder);
        if (priorRequestStatus != workOrder.getRequest().getStatus()) {
            writeRequestHistory(
                    organizationId,
                    workOrder.getRequest().getId(),
                    actorId,
                    priorRequestStatus,
                    workOrder.getRequest().getStatus(),
                    request.reason());
        }
        writeHistory(organizationId, workOrderId, actorId, current, target, request.reason());
        auditService.record(organizationId, actorId, "WORK_ORDER_" + target.name(), "work_order", workOrderId);
        return response(workOrder);
    }

    private WorkOrderEntity findWorkOrder(UUID organizationId, UUID workOrderId) {
        return workOrderRepository
                .findByIdAndOrganization_Id(workOrderId, organizationId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "WORK_ORDER_NOT_FOUND", "Work order is not available."));
    }

    private WorkOrderDtos.WorkOrderResponse response(WorkOrderEntity workOrder) {
        List<WorkOrderDtos.AssignmentResponse> assignments = assignmentRepository
                .findAllByWorkOrder_IdAndOrganization_IdAndActiveTrue(
                        workOrder.getId(), workOrder.getOrganization().getId())
                .stream()
                .map(assignment -> new WorkOrderDtos.AssignmentResponse(
                        assignment.getMember().getId(),
                        assignment.getMember().getUser().getId(),
                        assignment.getMember().getUser().getFullName()))
                .toList();
        return new WorkOrderDtos.WorkOrderResponse(
                workOrder.getId(),
                workOrder.getRequest().getId(),
                workOrder.getDescription(),
                workOrder.getPriority(),
                workOrder.getStatus(),
                workOrder.getDueAt(),
                workOrder.getCompletionNotes(),
                workOrder.getVersion(),
                assignments,
                workOrder.getCreatedAt(),
                workOrder.getUpdatedAt());
    }

    private void writeHistory(
            UUID organizationId,
            UUID workOrderId,
            UUID actorId,
            WorkOrderStatus from,
            WorkOrderStatus to,
            String reason) {
        jdbcTemplate.update(
                """
                insert into eomp.work_order_history
                    (id, organization_id, work_order_id, actor_user_id, from_status, to_status, reason)
                values (?, ?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                organizationId,
                workOrderId,
                actorId,
                from == null ? null : from.name(),
                to.name(),
                reason);
    }

    private void writeRequestHistory(
            UUID organizationId,
            UUID requestId,
            UUID actorId,
            MaintenanceStatus from,
            MaintenanceStatus to,
            String reason) {
        jdbcTemplate.update(
                """
                insert into eomp.maintenance_request_history
                    (id, organization_id, request_id, actor_user_id, from_status, to_status, reason)
                values (?, ?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                organizationId,
                requestId,
                actorId,
                from.name(),
                to.name(),
                reason);
    }
}
