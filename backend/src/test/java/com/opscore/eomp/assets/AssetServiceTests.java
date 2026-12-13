package com.opscore.eomp.assets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.opscore.eomp.organizations.OrganizationEntity;
import com.opscore.eomp.organizations.OrganizationRepository;
import com.opscore.eomp.organizations.TenantAuthorizationService;
import com.opscore.eomp.shared.api.ApiException;
import com.opscore.eomp.shared.audit.AuditService;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AssetServiceTests {
    private final AssetRepository assetRepository = mock(AssetRepository.class);
    private final OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
    private final TenantAuthorizationService authorizationService = mock(TenantAuthorizationService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final AssetService service =
            new AssetService(assetRepository, organizationRepository, authorizationService, auditService);

    @Test
    void createTrimsTextAndAppliesDefaultStatusAndCondition() {
        UUID organizationId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        OrganizationEntity organization = new OrganizationEntity(organizationId, "Org", "org");
        when(organizationRepository.findByIdAndActiveTrue(organizationId)).thenReturn(Optional.of(organization));

        AssetDtos.AssetResponse response = service.create(
                organizationId,
                actorId,
                new AssetDtos.CreateAssetRequest(
                        "  ASSET-1  ",
                        "  Laptop  ",
                        "  Equipment  ",
                        "  Floor 2  ",
                        null,
                        null,
                        LocalDate.of(2025, 1, 1),
                        LocalDate.of(2026, 1, 1)));

        ArgumentCaptor<AssetEntity> assetCaptor = ArgumentCaptor.forClass(AssetEntity.class);
        verify(assetRepository).save(assetCaptor.capture());
        AssetEntity saved = assetCaptor.getValue();
        assertEquals("ASSET-1", saved.getAssetTag());
        assertEquals("Laptop", saved.getName());
        assertEquals("Equipment", saved.getCategory());
        assertEquals("Floor 2", saved.getLocation());
        assertEquals(AssetStatus.ACTIVE, saved.getStatus());
        assertEquals(AssetCondition.GOOD, saved.getCondition());
        assertEquals(saved.getId(), response.id());
    }

    @Test
    void createRejectsWarrantyDateBeforePurchaseDate() {
        UUID organizationId = UUID.randomUUID();
        ApiException error = assertThrows(
                ApiException.class,
                () -> service.create(
                        organizationId,
                        UUID.randomUUID(),
                        new AssetDtos.CreateAssetRequest(
                                "ASSET-1",
                                "Laptop",
                                null,
                                null,
                                null,
                                null,
                                LocalDate.of(2025, 2, 1),
                                LocalDate.of(2025, 1, 1))));

        assertEquals("INVALID_WARRANTY_DATE", error.getCode());
        verifyNoInteractions(organizationRepository, assetRepository, auditService);
    }

    @Test
    void getDoesNotReturnAnAssetOutsideTheRequestedOrganization() {
        UUID organizationId = UUID.randomUUID();
        UUID assetId = UUID.randomUUID();
        when(assetRepository.findByIdAndOrganization_IdAndArchivedAtIsNull(assetId, organizationId))
                .thenReturn(Optional.empty());

        ApiException error = assertThrows(
                ApiException.class, () -> service.get(organizationId, assetId, UUID.randomUUID()));

        assertEquals("ASSET_NOT_FOUND", error.getCode());
        verify(assetRepository).findByIdAndOrganization_IdAndArchivedAtIsNull(assetId, organizationId);
        verify(organizationRepository, org.mockito.Mockito.never()).findByIdAndActiveTrue(any());
    }

    @Test
    void updateTrimsOptionalFieldsAndKeepsUnspecifiedEnums() {
        UUID organizationId = UUID.randomUUID();
        UUID assetId = UUID.randomUUID();
        AssetEntity asset = new AssetEntity(
                assetId,
                new OrganizationEntity(organizationId, "Org", "org"),
                "ASSET-1",
                "Old name",
                "Old category",
                "Old location",
                AssetStatus.ACTIVE,
                AssetCondition.GOOD,
                null,
                null);
        when(assetRepository.findByIdAndOrganization_IdAndArchivedAtIsNull(assetId, organizationId))
                .thenReturn(Optional.of(asset));

        AssetDtos.AssetResponse response = service.update(
                organizationId,
                assetId,
                UUID.randomUUID(),
                new AssetDtos.UpdateAssetRequest("  Updated name  ", "  Updated category  ", "  ", null, null, null, null));

        assertEquals("Updated name", response.name());
        assertEquals("Updated category", response.category());
        assertNull(response.location());
        assertEquals(AssetStatus.ACTIVE, response.status());
        assertEquals(AssetCondition.GOOD, response.condition());
    }
}
