package com.opscore.eomp.maintenance;

import com.opscore.eomp.assets.AssetEntity;
import com.opscore.eomp.identity.UserEntity;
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
@Table(name = "maintenance_requests", schema = "eomp")
public class MaintenanceRequestEntity extends AuditedEntity {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private OrganizationEntity organization;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_user_id", nullable = false)
    private UserEntity reporter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "asset_id")
    private AssetEntity asset;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(nullable = false, length = 100)
    private String category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MaintenancePriority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private MaintenanceStatus status;

    @Column(name = "rejection_reason", columnDefinition = "text")
    private String rejectionReason;

    @Column(name = "resolution_notes", columnDefinition = "text")
    private String resolutionNotes;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    protected MaintenanceRequestEntity() {
    }

    public MaintenanceRequestEntity(
            UUID id,
            OrganizationEntity organization,
            UserEntity reporter,
            AssetEntity asset,
            String title,
            String description,
            String category,
            MaintenancePriority priority) {
        this.id = id;
        this.organization = organization;
        this.reporter = reporter;
        this.asset = asset;
        this.title = title;
        this.description = description;
        this.category = category;
        this.priority = priority;
        this.status = MaintenanceStatus.SUBMITTED;
        this.submittedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public OrganizationEntity getOrganization() {
        return organization;
    }

    public UserEntity getReporter() {
        return reporter;
    }

    public AssetEntity getAsset() {
        return asset;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getCategory() {
        return category;
    }

    public MaintenancePriority getPriority() {
        return priority;
    }

    public MaintenanceStatus getStatus() {
        return status;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public String getResolutionNotes() {
        return resolutionNotes;
    }

    public long getVersion() {
        return version;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public void transition(MaintenanceStatus target, String reason) {
        status = target;
        if (target == MaintenanceStatus.REJECTED) {
            rejectionReason = reason;
        }
        if (target == MaintenanceStatus.RESOLVED || target == MaintenanceStatus.CLOSED) {
            resolutionNotes = reason;
        }
    }
}
