package com.opscore.eomp.workorders;

import com.opscore.eomp.maintenance.MaintenancePriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class WorkOrderDtos {
    private WorkOrderDtos() {
    }

    public record CreateRequest(
            @NotNull UUID maintenanceRequestId,
            @NotBlank @Size(max = 5000) String description,
            Instant dueAt) {
    }

    public record AssignRequest(@NotNull List<UUID> technicianMemberIds) {
    }

    public record TransitionRequest(
            @NotNull WorkOrderStatus targetStatus,
            @NotNull Long expectedVersion,
            @Size(max = 2000) String reason) {
    }

    public record AssignmentResponse(UUID memberId, UUID userId, String fullName) {
    }

    public record WorkOrderResponse(
            UUID id,
            UUID maintenanceRequestId,
            String description,
            MaintenancePriority priority,
            WorkOrderStatus status,
            Instant dueAt,
            String completionNotes,
            long version,
            List<AssignmentResponse> assignments,
            Instant createdAt,
            Instant updatedAt) {
    }
}
