package com.opscore.eomp.workorders;

import com.opscore.eomp.maintenance.MaintenancePriority;
import com.opscore.eomp.maintenance.MaintenanceRequestEntity;
import com.opscore.eomp.maintenance.MaintenanceStatus;
import com.opscore.eomp.organizations.OrganizationEntity;
import com.opscore.eomp.shared.persistence.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "work_orders", schema = "eomp")
public class WorkOrderEntity extends AuditedEntity {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private OrganizationEntity organization;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id", nullable = false)
    private MaintenanceRequestEntity request;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MaintenancePriority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private WorkOrderStatus status;

    @Column(name = "due_at")
    private Instant dueAt;

    @Column(name = "completion_notes", columnDefinition = "text")
    private String completionNotes;

    @Version
    @Column(nullable = false)
    private long version;

    protected WorkOrderEntity() {
    }

    public WorkOrderEntity(
            UUID id,
            OrganizationEntity organization,
            MaintenanceRequestEntity request,
            String description,
            MaintenancePriority priority,
            Instant dueAt) {
        this.id = id;
        this.organization = organization;
        this.request = request;
        this.description = description;
        this.priority = priority;
        this.dueAt = dueAt;
        this.status = WorkOrderStatus.OPEN;
    }

    public UUID getId() {
        return id;
    }

    public OrganizationEntity getOrganization() {
        return organization;
    }

    public MaintenanceRequestEntity getRequest() {
        return request;
    }

    public String getDescription() {
        return description;
    }

    public MaintenancePriority getPriority() {
        return priority;
    }

    public WorkOrderStatus getStatus() {
        return status;
    }

    public Instant getDueAt() {
        return dueAt;
    }

    public String getCompletionNotes() {
        return completionNotes;
    }

    public long getVersion() {
        return version;
    }

    public void transition(WorkOrderStatus target, String notes) {
        status = target;
        if (target == WorkOrderStatus.COMPLETED) {
            completionNotes = notes;
            request.transition(MaintenanceStatus.RESOLVED, notes);
        }
        if (target == WorkOrderStatus.CANCELLED) {
            request.transition(MaintenanceStatus.CLOSED, notes);
        }
        if (target == WorkOrderStatus.IN_PROGRESS && request.getStatus() == MaintenanceStatus.APPROVED) {
            request.transition(MaintenanceStatus.IN_PROGRESS, null);
        }
    }
}
