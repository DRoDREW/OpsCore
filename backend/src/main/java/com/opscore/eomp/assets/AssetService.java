package com.opscore.eomp.assets;

import com.opscore.eomp.organizations.OrganizationRepository;
import com.opscore.eomp.organizations.TenantAuthorizationService;
import com.opscore.eomp.shared.api.ApiException;
import com.opscore.eomp.shared.api.PageResponse;
import com.opscore.eomp.shared.audit.AuditService;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssetService {
    private final AssetRepository assetRepository;
    private final OrganizationRepository organizationRepository;
    private final TenantAuthorizationService authorizationService;
    private final AuditService auditService;

    public AssetService(
            AssetRepository assetRepository,
            OrganizationRepository organizationRepository,
            TenantAuthorizationService authorizationService,
            AuditService auditService) {
        this.assetRepository = assetRepository;
        this.organizationRepository = organizationRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<AssetDtos.AssetResponse> list(
            UUID organizationId, UUID actorId, AssetStatus status, String query, Pageable pageable) {
        authorizationService.requirePermission(organizationId, actorId, "ASSET_READ");
        Page<AssetDtos.AssetResponse> result = assetRepository
                .search(organizationId, status, normalizeQuery(query), pageable)
                .map(AssetDtos.AssetResponse::from);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public AssetDtos.AssetResponse get(UUID organizationId, UUID assetId, UUID actorId) {
        authorizationService.requirePermission(organizationId, actorId, "ASSET_READ");
        return AssetDtos.AssetResponse.from(findAsset(organizationId, assetId));
    }

    @Transactional
    public AssetDtos.AssetResponse create(
            UUID organizationId, UUID actorId, AssetDtos.CreateAssetRequest request) {
        authorizationService.requirePermission(organizationId, actorId, "ASSET_WRITE");
        validateDates(request.purchaseDate(), request.warrantyExpiration());
        AssetEntity asset = new AssetEntity(
                UUID.randomUUID(),
                organizationRepository.findByIdAndActiveTrue(organizationId)
                        .orElseThrow(() -> new ApiException(
                                HttpStatus.NOT_FOUND, "ORGANIZATION_NOT_FOUND", "Organization is not available.")),
                request.assetTag().trim(),
                request.name().trim(),
                clean(request.category()),
                clean(request.location()),
                request.status() == null ? AssetStatus.ACTIVE : request.status(),
                request.condition() == null ? AssetCondition.GOOD : request.condition(),
                request.purchaseDate(),
                request.warrantyExpiration());
        assetRepository.save(asset);
        auditService.record(organizationId, actorId, "ASSET_CREATED", "asset", asset.getId());
        return AssetDtos.AssetResponse.from(asset);
    }

    @Transactional
    public AssetDtos.AssetResponse update(
            UUID organizationId, UUID assetId, UUID actorId, AssetDtos.UpdateAssetRequest request) {
        authorizationService.requirePermission(organizationId, actorId, "ASSET_WRITE");
        validateDates(request.purchaseDate(), request.warrantyExpiration());
        AssetEntity asset = findAsset(organizationId, assetId);
        asset.update(
                request.name().trim(),
                clean(request.category()),
                clean(request.location()),
                request.status() == null ? asset.getStatus() : request.status(),
                request.condition() == null ? asset.getCondition() : request.condition(),
                request.purchaseDate(),
                request.warrantyExpiration());
        auditService.record(organizationId, actorId, "ASSET_UPDATED", "asset", assetId);
        return AssetDtos.AssetResponse.from(asset);
    }

    @Transactional
    public void archive(UUID organizationId, UUID assetId, UUID actorId) {
        authorizationService.requirePermission(organizationId, actorId, "ASSET_ARCHIVE");
        AssetEntity asset = findAsset(organizationId, assetId);
        asset.archive(Instant.now());
        auditService.record(organizationId, actorId, "ASSET_ARCHIVED", "asset", assetId);
    }

    private AssetEntity findAsset(UUID organizationId, UUID assetId) {
        return assetRepository
                .findByIdAndOrganization_IdAndArchivedAtIsNull(assetId, organizationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ASSET_NOT_FOUND", "Asset is not available."));
    }

    private static void validateDates(java.time.LocalDate purchaseDate, java.time.LocalDate warrantyExpiration) {
        if (purchaseDate != null && warrantyExpiration != null && warrantyExpiration.isBefore(purchaseDate)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "INVALID_WARRANTY_DATE", "Warranty expiration cannot precede purchase date.");
        }
    }

    private static String normalizeQuery(String query) {
        return query == null || query.isBlank() ? "" : query.trim();
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
