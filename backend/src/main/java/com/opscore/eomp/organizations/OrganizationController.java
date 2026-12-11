package com.opscore.eomp.organizations;

import com.opscore.eomp.shared.api.PageResponse;
import com.opscore.eomp.shared.api.PageableFactory;
import com.opscore.eomp.shared.security.RedisRateLimiter;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import java.time.Duration;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OrganizationController {
    private final OrganizationService organizationService;
    private final RedisRateLimiter rateLimiter;

    public OrganizationController(OrganizationService organizationService, RedisRateLimiter rateLimiter) {
        this.organizationService = organizationService;
        this.rateLimiter = rateLimiter;
    }

    @GetMapping("/api/v1/me/organizations")
    List<OrganizationDtos.OrganizationResponse> listForUser(@AuthenticationPrincipal Jwt principal) {
        return organizationService.listForUser(userId(principal));
    }

    @GetMapping("/api/v1/organizations/{organizationId}")
    OrganizationDtos.OrganizationResponse get(
            @PathVariable UUID organizationId, @AuthenticationPrincipal Jwt principal) {
        return organizationService.get(organizationId, userId(principal));
    }

    @PatchMapping("/api/v1/organizations/{organizationId}")
    OrganizationDtos.OrganizationResponse update(
            @PathVariable UUID organizationId,
            @AuthenticationPrincipal Jwt principal,
            @Valid @RequestBody OrganizationDtos.UpdateOrganizationRequest request) {
        return organizationService.update(organizationId, userId(principal), request);
    }

    @GetMapping("/api/v1/organizations/{organizationId}/members")
    PageResponse<OrganizationDtos.MemberResponse> listMembers(
            @PathVariable UUID organizationId,
            @AuthenticationPrincipal Jwt principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageableFactory.create(page, size, "createdAt", Sort.Direction.DESC);
        return organizationService.listMembers(organizationId, userId(principal), pageable);
    }

    @PostMapping("/api/v1/organizations/{organizationId}/invitations")
    OrganizationDtos.InvitationResponse invite(
            @PathVariable UUID organizationId,
            @AuthenticationPrincipal Jwt principal,
            HttpServletRequest servletRequest,
            @Valid @RequestBody OrganizationDtos.CreateInvitationRequest invitation) {
        rateLimiter.enforce(
                "invitation",
                organizationId + ":" + userId(principal) + ":" + servletRequest.getRemoteAddr(),
                20,
                Duration.ofHours(1));
        return organizationService.invite(organizationId, userId(principal), invitation);
    }

    @PatchMapping("/api/v1/organizations/{organizationId}/members/{memberId}/role")
    OrganizationDtos.MemberResponse changeRole(
            @PathVariable UUID organizationId,
            @PathVariable UUID memberId,
            @AuthenticationPrincipal Jwt principal,
            @Valid @RequestBody OrganizationDtos.UpdateRoleRequest request) {
        return organizationService.changeRole(organizationId, memberId, userId(principal), request);
    }

    @PostMapping("/api/v1/organizations/{organizationId}/members/{memberId}/deactivate")
    void deactivate(
            @PathVariable UUID organizationId,
            @PathVariable UUID memberId,
            @AuthenticationPrincipal Jwt principal) {
        organizationService.deactivateMember(organizationId, memberId, userId(principal));
    }

    private static UUID userId(Jwt principal) {
        return UUID.fromString(principal.getSubject());
    }
}
