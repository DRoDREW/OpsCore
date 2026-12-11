package com.opscore.eomp.maintenance;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class MaintenanceDtos {
    private MaintenanceDtos() {
    }

    public record CreateRequest(
            @NotBlank @Size(max = 180) String title,
            @NotBlank @Size(max = 5000) String description,
            @NotBlank @Size(max = 100) String category,
            @NotNull MaintenancePriority priority,
            UUID assetId) {
    }

    public record DecisionRequest(@NotNull Long expectedVersion, @Size(max = 2000) String reason) {
    }

    public record AddCommentRequest(@NotBlank @Size(max = 4000) String body) {
    }

    public record RequestResponse(
            UUID id,
            UUID reporterId,
            UUID assetId,
            String title,
            String description,
            String category,
            MaintenancePriority priority,
            MaintenanceStatus status,
            String rejectionReason,
            String resolutionNotes,
            long version,
            Instant submittedAt,
            Instant updatedAt) {
        static RequestResponse from(MaintenanceRequestEntity request) {
            return new RequestResponse(
                    request.getId(),
                    request.getReporter().getId(),
                    request.getAsset() == null ? null : request.getAsset().getId(),
                    request.getTitle(),
                    request.getDescription(),
                    request.getCategory(),
                    request.getPriority(),
                    request.getStatus(),
                    request.getRejectionReason(),
                    request.getResolutionNotes(),
                    request.getVersion(),
                    request.getSubmittedAt(),
                    request.getUpdatedAt());
        }
    }
}
