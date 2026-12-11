package com.opscore.eomp.organizations;

import com.opscore.eomp.identity.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;

@Entity
@Table(
        name = "organization_members",
        schema = "eomp",
        uniqueConstraints = @UniqueConstraint(columnNames = {"organization_id", "user_id"}))
public class OrganizationMemberEntity {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private OrganizationEntity organization;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "role_code", nullable = false, length = 40)
    private String roleCode;

    @Column(nullable = false)
    private boolean active = true;

    protected OrganizationMemberEntity() {
    }

    public OrganizationMemberEntity(UUID id, OrganizationEntity organization, UserEntity user, String roleCode) {
        this.id = id;
        this.organization = organization;
        this.user = user;
        this.roleCode = roleCode;
    }

    public UUID getId() {
        return id;
    }

    public OrganizationEntity getOrganization() {
        return organization;
    }

    public UserEntity getUser() {
        return user;
    }

    public String getRoleCode() {
        return roleCode;
    }

    public boolean isActive() {
        return active;
    }

    public void changeRole(String roleCode) {
        this.roleCode = roleCode;
    }

    public void deactivate() {
        active = false;
    }

    public void activate() {
        active = true;
    }
}
