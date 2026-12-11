package com.opscore.eomp.assets;

import com.opscore.eomp.shared.api.PageResponse;
import com.opscore.eomp.shared.api.PageableFactory;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AssetController {
    private final AssetService assetService;

    public AssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @GetMapping("/api/v1/organizations/{organizationId}/assets")
    PageResponse<AssetDtos.AssetResponse> list(
            @PathVariable UUID organizationId,
            @AuthenticationPrincipal Jwt principal,
            @RequestParam(required = false) AssetStatus status,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "updatedAt") String sort,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction) {
        Pageable pageable = PageableFactory.create(page, size, sort, direction);
        return assetService.list(organizationId, userId(principal), status, query, pageable);
    }

    @PostMapping("/api/v1/organizations/{organizationId}/assets")
    AssetDtos.AssetResponse create(
            @PathVariable UUID organizationId,
            @AuthenticationPrincipal Jwt principal,
            @Valid @RequestBody AssetDtos.CreateAssetRequest request) {
        return assetService.create(organizationId, userId(principal), request);
    }

    @GetMapping("/api/v1/organizations/{organizationId}/assets/{assetId}")
    AssetDtos.AssetResponse get(
            @PathVariable UUID organizationId,
            @PathVariable UUID assetId,
            @AuthenticationPrincipal Jwt principal) {
        return assetService.get(organizationId, assetId, userId(principal));
    }

    @PatchMapping("/api/v1/organizations/{organizationId}/assets/{assetId}")
    AssetDtos.AssetResponse update(
            @PathVariable UUID organizationId,
            @PathVariable UUID assetId,
            @AuthenticationPrincipal Jwt principal,
            @Valid @RequestBody AssetDtos.UpdateAssetRequest request) {
        return assetService.update(organizationId, assetId, userId(principal), request);
    }

    @PostMapping("/api/v1/organizations/{organizationId}/assets/{assetId}/archive")
    void archive(
            @PathVariable UUID organizationId,
            @PathVariable UUID assetId,
            @AuthenticationPrincipal Jwt principal) {
        assetService.archive(organizationId, assetId, userId(principal));
    }

    private static UUID userId(Jwt principal) {
        return UUID.fromString(principal.getSubject());
    }
}
