package com.opscore.eomp.maintenance;

import com.opscore.eomp.shared.api.PageResponse;
import com.opscore.eomp.shared.api.PageableFactory;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/maintenance-requests")
public class MaintenanceController {
    private final MaintenanceService maintenanceService;

    public MaintenanceController(MaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @GetMapping
    PageResponse<MaintenanceDtos.RequestResponse> list(
            @PathVariable UUID organizationId,
            @AuthenticationPrincipal Jwt principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageableFactory.create(page, size, "submittedAt", Sort.Direction.DESC);
        return maintenanceService.list(organizationId, userId(principal), pageable);
    }

    @PostMapping
    MaintenanceDtos.RequestResponse create(
            @PathVariable UUID organizationId,
            @AuthenticationPrincipal Jwt principal,
            @Valid @RequestBody MaintenanceDtos.CreateRequest request) {
        return maintenanceService.create(organizationId, userId(principal), request);
    }

    @GetMapping("/{requestId}")
    MaintenanceDtos.RequestResponse get(
            @PathVariable UUID organizationId,
            @PathVariable UUID requestId,
            @AuthenticationPrincipal Jwt principal) {
        return maintenanceService.get(organizationId, requestId, userId(principal));
    }

    @PostMapping("/{requestId}/review")
    MaintenanceDtos.RequestResponse review(
            @PathVariable UUID organizationId,
            @PathVariable UUID requestId,
            @AuthenticationPrincipal Jwt principal,
            @Valid @RequestBody MaintenanceDtos.DecisionRequest decision) {
        return maintenanceService.review(organizationId, requestId, userId(principal), decision);
    }

    @PostMapping("/{requestId}/approve")
    MaintenanceDtos.RequestResponse approve(
            @PathVariable UUID organizationId,
            @PathVariable UUID requestId,
            @AuthenticationPrincipal Jwt principal,
            @Valid @RequestBody MaintenanceDtos.DecisionRequest decision) {
        return maintenanceService.approve(organizationId, requestId, userId(principal), decision);
    }

    @PostMapping("/{requestId}/reject")
    MaintenanceDtos.RequestResponse reject(
            @PathVariable UUID organizationId,
            @PathVariable UUID requestId,
            @AuthenticationPrincipal Jwt principal,
            @Valid @RequestBody MaintenanceDtos.DecisionRequest decision) {
        return maintenanceService.reject(organizationId, requestId, userId(principal), decision);
    }

    @PostMapping("/{requestId}/comments")
    void comment(
            @PathVariable UUID organizationId,
            @PathVariable UUID requestId,
            @AuthenticationPrincipal Jwt principal,
            @Valid @RequestBody MaintenanceDtos.AddCommentRequest request) {
        maintenanceService.addComment(organizationId, requestId, userId(principal), request);
    }

    private static UUID userId(Jwt principal) {
        return UUID.fromString(principal.getSubject());
    }
}
