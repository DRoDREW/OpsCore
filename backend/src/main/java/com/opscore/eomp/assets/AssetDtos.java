package com.opscore.eomp.assets;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class AssetDtos {
    private AssetDtos() {
    }

    public record CreateAssetRequest(
            @NotBlank @Size(max = 80) String assetTag,
            @NotBlank @Size(max = 180) String name,
            @Size(max = 100) String category,
            @Size(max = 180) String location,
            AssetStatus status,
            AssetCondition condition,
            LocalDate purchaseDate,
            LocalDate warrantyExpiration) {
    }

    public record UpdateAssetRequest(
            @NotBlank @Size(max = 180) String name,
            @Size(max = 100) String category,
            @Size(max = 180) String location,
            AssetStatus status,
            AssetCondition condition,
            LocalDate purchaseDate,
            LocalDate warrantyExpiration) {
    }

    public record AssetResponse(
            UUID id,
            String assetTag,
            String name,
            String category,
            String location,
            AssetStatus status,
            AssetCondition condition,
            LocalDate purchaseDate,
            LocalDate warrantyExpiration,
            Instant createdAt,
            Instant updatedAt) {
        static AssetResponse from(AssetEntity asset) {
            return new AssetResponse(
                    asset.getId(),
                    asset.getAssetTag(),
                    asset.getName(),
                    asset.getCategory(),
                    asset.getLocation(),
                    asset.getStatus(),
                    asset.getCondition(),
                    asset.getPurchaseDate(),
                    asset.getWarrantyExpiration(),
                    asset.getCreatedAt(),
                    asset.getUpdatedAt());
        }
    }
}
