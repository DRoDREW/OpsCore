package com.opscore.eomp.organizations;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class OrganizationDtos {
    private OrganizationDtos() {
    }

    public record OrganizationResponse(UUID id, String name, String slug) {
        static OrganizationResponse from(OrganizationEntity organization) {
            return new OrganizationResponse(organization.getId(), organization.getName(), organization.getSlug());
        }
    }

    public record UpdateOrganizationRequest(@NotBlank @Size(max = 160) String name) {
    }

    public record MemberResponse(UUID id, UUID userId, String email, String fullName, String roleCode) {
        static MemberResponse from(OrganizationMemberEntity member) {
            return new MemberResponse(
                    member.getId(),
                    member.getUser().getId(),
                    member.getUser().getEmail(),
                    member.getUser().getFullName(),
                    member.getRoleCode());
        }
    }

    public record UpdateRoleRequest(@NotBlank String roleCode) {
    }

    public record CreateInvitationRequest(@Email @NotBlank @Size(max = 320) String email, @NotBlank String roleCode) {
    }

    public record InvitationResponse(String email, String roleCode, Instant expiresAt) {
    }
}
