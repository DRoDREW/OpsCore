package com.opscore.eomp.maintenance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.opscore.eomp.assets.AssetRepository;
import com.opscore.eomp.identity.UserEntity;
import com.opscore.eomp.identity.UserRepository;
import com.opscore.eomp.organizations.OrganizationMemberEntity;
import com.opscore.eomp.organizations.OrganizationEntity;
import com.opscore.eomp.organizations.OrganizationRepository;
import com.opscore.eomp.organizations.TenantAuthorizationService;
import com.opscore.eomp.shared.api.ApiException;
import com.opscore.eomp.shared.audit.AuditService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class MaintenanceServiceTests {
    private final MaintenanceRequestRepository requestRepository = mock(MaintenanceRequestRepository.class);
    private final OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final AssetRepository assetRepository = mock(AssetRepository.class);
    private final TenantAuthorizationService authorizationService = mock(TenantAuthorizationService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final MaintenanceService service = new MaintenanceService(
            requestRepository,
            organizationRepository,
            userRepository,
            assetRepository,
            authorizationService,
            auditService,
            jdbcTemplate);

    @Test
    void reviewRejectsAnOutdatedRequestVersion() {
        UUID organizationId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        MaintenanceRequestEntity request = mock(MaintenanceRequestEntity.class);
        when(requestRepository.findByIdAndOrganization_Id(requestId, organizationId))
                .thenReturn(Optional.of(request));
        when(request.getVersion()).thenReturn(4L);

        ApiException error = assertThrows(
                ApiException.class,
                () -> service.review(
                        organizationId,
                        requestId,
                        UUID.randomUUID(),
                        new MaintenanceDtos.DecisionRequest(3L, null)));

        assertEquals("REQUEST_VERSION_CONFLICT", error.getCode());
        verify(requestRepository, never()).saveAndFlush(request);
    }

    @Test
    void rejectRequiresAReasonBeforeLoadingTheRequest() {
        ApiException error = assertThrows(
                ApiException.class,
                () -> service.reject(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        new MaintenanceDtos.DecisionRequest(0L, "  ")));

        assertEquals("REJECTION_REASON_REQUIRED", error.getCode());
        verify(requestRepository, never()).findByIdAndOrganization_Id(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void listRejectsMembersWithoutRequestReadPermission() {
        UUID organizationId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        OrganizationMemberEntity member = mock(OrganizationMemberEntity.class);
        when(authorizationService.requireMember(organizationId, actorId)).thenReturn(member);
        when(member.getRoleCode()).thenReturn("LIMITED");
        when(authorizationService.hasPermission("LIMITED", "REQUEST_READ_ALL")).thenReturn(false);
        when(authorizationService.hasPermission("LIMITED", "REQUEST_READ_OWN")).thenReturn(false);

        ApiException error = assertThrows(
                ApiException.class, () -> service.list(organizationId, actorId, org.springframework.data.domain.PageRequest.of(0, 10)));

        assertEquals("ACCESS_DENIED", error.getCode());
        verify(requestRepository, never()).findAllByOrganization_Id(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        verify(requestRepository, never()).findAllByOrganization_IdAndReporter_Id(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void reviewMovesSubmittedRequestToUnderReviewAndRecordsHistory() {
        UUID organizationId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        MaintenanceRequestEntity request = new MaintenanceRequestEntity(
                requestId,
                new OrganizationEntity(organizationId, "Org", "org"),
                new UserEntity(UUID.randomUUID(), "reporter@example.test", "hash", "Reporter"),
                null,
                "Broken equipment",
                "It stopped working.",
                "EQUIPMENT",
                MaintenancePriority.MEDIUM);
        when(requestRepository.findByIdAndOrganization_Id(requestId, organizationId))
                .thenReturn(Optional.of(request));
        when(requestRepository.saveAndFlush(request)).thenReturn(request);

        MaintenanceDtos.RequestResponse response = service.review(
                organizationId, requestId, actorId, new MaintenanceDtos.DecisionRequest(0L, "  initial review  "));

        assertEquals(MaintenanceStatus.UNDER_REVIEW, request.getStatus());
        assertEquals(MaintenanceStatus.UNDER_REVIEW, response.status());
        verify(requestRepository).saveAndFlush(request);
        verify(jdbcTemplate).update(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq(organizationId),
                org.mockito.ArgumentMatchers.eq(requestId),
                org.mockito.ArgumentMatchers.eq(actorId),
                org.mockito.ArgumentMatchers.eq(MaintenanceStatus.SUBMITTED.name()),
                org.mockito.ArgumentMatchers.eq(MaintenanceStatus.UNDER_REVIEW.name()),
                org.mockito.ArgumentMatchers.isNull());
    }
}
