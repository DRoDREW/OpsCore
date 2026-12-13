package com.opscore.eomp.workorders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.opscore.eomp.maintenance.MaintenanceRequestEntity;
import com.opscore.eomp.maintenance.MaintenanceRequestRepository;
import com.opscore.eomp.maintenance.MaintenancePriority;
import com.opscore.eomp.maintenance.MaintenanceStatus;
import com.opscore.eomp.organizations.OrganizationMemberEntity;
import com.opscore.eomp.organizations.OrganizationMemberRepository;
import com.opscore.eomp.organizations.OrganizationEntity;
import com.opscore.eomp.organizations.OrganizationRepository;
import com.opscore.eomp.organizations.TenantAuthorizationService;
import com.opscore.eomp.shared.api.ApiException;
import com.opscore.eomp.shared.audit.AuditService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class WorkOrderServiceTests {
    private final WorkOrderRepository workOrderRepository = mock(WorkOrderRepository.class);
    private final WorkOrderAssignmentRepository assignmentRepository = mock(WorkOrderAssignmentRepository.class);
    private final MaintenanceRequestRepository requestRepository = mock(MaintenanceRequestRepository.class);
    private final OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
    private final OrganizationMemberRepository memberRepository = mock(OrganizationMemberRepository.class);
    private final TenantAuthorizationService authorizationService = mock(TenantAuthorizationService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final WorkOrderService service = new WorkOrderService(
            workOrderRepository,
            assignmentRepository,
            requestRepository,
            organizationRepository,
            memberRepository,
            authorizationService,
            auditService,
            jdbcTemplate);

    @Test
    void createRejectsMaintenanceRequestsThatAreNotApproved() {
        UUID organizationId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        MaintenanceRequestEntity request = mock(MaintenanceRequestEntity.class);
        when(requestRepository.findByIdAndOrganization_IdForUpdate(requestId, organizationId))
                .thenReturn(Optional.of(request));
        when(request.getStatus()).thenReturn(MaintenanceStatus.SUBMITTED);

        ApiException error = assertThrows(
                ApiException.class,
                () -> service.create(
                        organizationId,
                        UUID.randomUUID(),
                        new WorkOrderDtos.CreateRequest(requestId, "Repair equipment", null)));

        assertEquals("REQUEST_NOT_APPROVED", error.getCode());
        verify(workOrderRepository, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void transitionRejectsAnOutdatedWorkOrderVersion() {
        UUID organizationId = UUID.randomUUID();
        UUID workOrderId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        OrganizationMemberEntity member = mock(OrganizationMemberEntity.class);
        WorkOrderEntity workOrder = mock(WorkOrderEntity.class);
        when(authorizationService.requireMember(organizationId, actorId)).thenReturn(member);
        when(workOrderRepository.findByIdAndOrganization_Id(workOrderId, organizationId))
                .thenReturn(Optional.of(workOrder));
        when(workOrder.getVersion()).thenReturn(5L);

        ApiException error = assertThrows(
                ApiException.class,
                () -> service.transition(
                        organizationId,
                        workOrderId,
                        actorId,
                        new WorkOrderDtos.TransitionRequest(WorkOrderStatus.IN_PROGRESS, 4L, null)));

        assertEquals("WORK_ORDER_VERSION_CONFLICT", error.getCode());
        verify(workOrderRepository, never()).saveAndFlush(workOrder);
    }

    @Test
    void transitionRequiresTechniciansToBeAssignedBeforeExecution() {
        UUID organizationId = UUID.randomUUID();
        UUID workOrderId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        OrganizationMemberEntity member = mock(OrganizationMemberEntity.class);
        WorkOrderEntity workOrder = mock(WorkOrderEntity.class);
        when(authorizationService.requireMember(organizationId, actorId)).thenReturn(member);
        when(member.getRoleCode()).thenReturn("TECHNICIAN");
        when(workOrderRepository.findByIdAndOrganization_Id(workOrderId, organizationId))
                .thenReturn(Optional.of(workOrder));
        when(workOrder.getVersion()).thenReturn(0L);
        when(workOrder.getStatus()).thenReturn(WorkOrderStatus.ASSIGNED);
        when(authorizationService.hasPermission("TECHNICIAN", "WORK_ORDER_MANAGE")).thenReturn(false);
        when(authorizationService.hasPermission("TECHNICIAN", "WORK_ORDER_EXECUTE")).thenReturn(true);
        when(assignmentRepository.existsByWorkOrder_IdAndOrganization_IdAndMember_User_IdAndActiveTrue(
                        workOrderId, organizationId, actorId))
                .thenReturn(false);

        ApiException error = assertThrows(
                ApiException.class,
                () -> service.transition(
                        organizationId,
                        workOrderId,
                        actorId,
                        new WorkOrderDtos.TransitionRequest(WorkOrderStatus.IN_PROGRESS, 0L, null)));

        assertEquals("ACCESS_DENIED", error.getCode());
        verify(workOrderRepository, never()).saveAndFlush(workOrder);
    }

    @Test
    void assignedTechnicianCanStartWorkAndUpdateTheRequestStatus() {
        UUID organizationId = UUID.randomUUID();
        UUID workOrderId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        OrganizationEntity organization = new OrganizationEntity(organizationId, "Org", "org");
        MaintenanceRequestEntity request = new MaintenanceRequestEntity(
                requestId,
                organization,
                new com.opscore.eomp.identity.UserEntity(UUID.randomUUID(), "reporter@example.test", "hash", "Reporter"),
                null,
                "Broken equipment",
                "It stopped working.",
                "EQUIPMENT",
                MaintenancePriority.MEDIUM);
        request.transition(MaintenanceStatus.APPROVED, null);
        WorkOrderEntity workOrder =
                new WorkOrderEntity(workOrderId, organization, request, "Repair equipment", MaintenancePriority.MEDIUM, null);
        workOrder.transition(WorkOrderStatus.ASSIGNED, null);
        OrganizationMemberEntity member = mock(OrganizationMemberEntity.class);
        when(authorizationService.requireMember(organizationId, actorId)).thenReturn(member);
        when(member.getRoleCode()).thenReturn("TECHNICIAN");
        when(workOrderRepository.findByIdAndOrganization_Id(workOrderId, organizationId))
                .thenReturn(Optional.of(workOrder));
        when(authorizationService.hasPermission("TECHNICIAN", "WORK_ORDER_MANAGE")).thenReturn(false);
        when(authorizationService.hasPermission("TECHNICIAN", "WORK_ORDER_EXECUTE")).thenReturn(true);
        when(assignmentRepository.existsByWorkOrder_IdAndOrganization_IdAndMember_User_IdAndActiveTrue(
                        workOrderId, organizationId, actorId))
                .thenReturn(true);
        when(assignmentRepository.findAllByWorkOrder_IdAndOrganization_IdAndActiveTrue(workOrderId, organizationId))
                .thenReturn(java.util.List.of());

        WorkOrderDtos.WorkOrderResponse response = service.transition(
                organizationId,
                workOrderId,
                actorId,
                new WorkOrderDtos.TransitionRequest(WorkOrderStatus.IN_PROGRESS, 0L, null));

        assertEquals(WorkOrderStatus.IN_PROGRESS, response.status());
        assertEquals(MaintenanceStatus.IN_PROGRESS, request.getStatus());
        verify(workOrderRepository).saveAndFlush(workOrder);
        verify(jdbcTemplate).update(
                org.mockito.ArgumentMatchers.contains("maintenance_request_history"),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq(organizationId),
                org.mockito.ArgumentMatchers.eq(requestId),
                org.mockito.ArgumentMatchers.eq(actorId),
                org.mockito.ArgumentMatchers.eq(MaintenanceStatus.APPROVED.name()),
                org.mockito.ArgumentMatchers.eq(MaintenanceStatus.IN_PROGRESS.name()),
                org.mockito.ArgumentMatchers.isNull());
    }
}
