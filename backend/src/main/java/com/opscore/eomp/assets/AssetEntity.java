package com.opscore.eomp.assets;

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
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(
        name = "assets",
        schema = "eomp",
        uniqueConstraints = @UniqueConstraint(columnNames = {"organization_id", "asset_tag"}))
public class AssetEntity extends AuditedEntity {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private OrganizationEntity organization;

    @Column(name = "asset_tag", nullable = false, length = 80)
    private String assetTag;

    @Column(nullable = false, length = 180)
    private String name;

    @Column(length = 100)
    private String category;

    @Column(length = 180)
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AssetStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AssetCondition condition;

    @Column(name = "purchase_date")
    private LocalDate purchaseDate;

    @Column(name = "warranty_expiration")
    private LocalDate warrantyExpiration;

    @Column(name = "archived_at")
    private Instant archivedAt;

    protected AssetEntity() {
    }

    public AssetEntity(
            UUID id,
            OrganizationEntity organization,
            String assetTag,
            String name,
            String category,
            String location,
            AssetStatus status,
            AssetCondition condition,
            LocalDate purchaseDate,
            LocalDate warrantyExpiration) {
        this.id = id;
        this.organization = organization;
        this.assetTag = assetTag;
        this.name = name;
        this.category = category;
        this.location = location;
        this.status = status;
        this.condition = condition;
        this.purchaseDate = purchaseDate;
        this.warrantyExpiration = warrantyExpiration;
    }

    public UUID getId() {
        return id;
    }

    public OrganizationEntity getOrganization() {
        return organization;
    }

    public String getAssetTag() {
        return assetTag;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public String getLocation() {
        return location;
    }

    public AssetStatus getStatus() {
        return status;
    }

    public AssetCondition getCondition() {
        return condition;
    }

    public LocalDate getPurchaseDate() {
        return purchaseDate;
    }

    public LocalDate getWarrantyExpiration() {
        return warrantyExpiration;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }

    public void update(
            String name,
            String category,
            String location,
            AssetStatus status,
            AssetCondition condition,
            LocalDate purchaseDate,
            LocalDate warrantyExpiration) {
        this.name = name;
        this.category = category;
        this.location = location;
        this.status = status;
        this.condition = condition;
        this.purchaseDate = purchaseDate;
        this.warrantyExpiration = warrantyExpiration;
    }

    public void archive(Instant now) {
        archivedAt = now;
    }
}
