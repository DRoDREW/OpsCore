package com.opscore.eomp.workorders;

import com.opscore.eomp.organizations.OrganizationEntity;
import com.opscore.eomp.organizations.OrganizationMemberEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "work_order_assignments", schema = "eomp")
public class WorkOrderAssignmentEntity {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private OrganizationEntity organization;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_order_id", nullable = false)
    private WorkOrderEntity workOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private OrganizationMemberEntity member;

    @Column(name = "assigned_by_user_id", nullable = false)
    private UUID assignedByUserId;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private Instant assignedAt;

    @Column(name = "unassigned_at")
    private Instant unassignedAt;

    protected WorkOrderAssignmentEntity() {
    }

    public WorkOrderAssignmentEntity(
            UUID id,
            OrganizationEntity organization,
            WorkOrderEntity workOrder,
            OrganizationMemberEntity member,
            UUID assignedByUserId) {
        this.id = id;
        this.organization = organization;
        this.workOrder = workOrder;
        this.member = member;
        this.assignedByUserId = assignedByUserId;
        this.assignedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public OrganizationMemberEntity getMember() {
        return member;
    }

    public boolean isActive() {
        return active;
    }

    public void unassign(Instant now) {
        active = false;
        unassignedAt = now;
    }
}
