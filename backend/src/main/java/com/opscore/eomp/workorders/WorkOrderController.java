package com.opscore.eomp.workorders;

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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/work-orders")
public class WorkOrderController {
    private final WorkOrderService workOrderService;

    public WorkOrderController(WorkOrderService workOrderService) {
        this.workOrderService = workOrderService;
    }

    @GetMapping
    PageResponse<WorkOrderDtos.WorkOrderResponse> list(
            @PathVariable UUID organizationId,
            @AuthenticationPrincipal Jwt principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageableFactory.create(page, size, "updatedAt", Sort.Direction.DESC);
        return workOrderService.list(organizationId, userId(principal), pageable);
    }

    @PostMapping
    WorkOrderDtos.WorkOrderResponse create(
            @PathVariable UUID organizationId,
            @AuthenticationPrincipal Jwt principal,
            @Valid @RequestBody WorkOrderDtos.CreateRequest request) {
        return workOrderService.create(organizationId, userId(principal), request);
    }

    @GetMapping("/{workOrderId}")
    WorkOrderDtos.WorkOrderResponse get(
            @PathVariable UUID organizationId,
            @PathVariable UUID workOrderId,
            @AuthenticationPrincipal Jwt principal) {
        return workOrderService.get(organizationId, workOrderId, userId(principal));
    }

    @PutMapping("/{workOrderId}/assignments")
    WorkOrderDtos.WorkOrderResponse assign(
            @PathVariable UUID organizationId,
            @PathVariable UUID workOrderId,
            @AuthenticationPrincipal Jwt principal,
            @Valid @RequestBody WorkOrderDtos.AssignRequest request) {
        return workOrderService.assign(organizationId, workOrderId, userId(principal), request);
    }

    @PostMapping("/{workOrderId}/transitions")
    WorkOrderDtos.WorkOrderResponse transition(
            @PathVariable UUID organizationId,
            @PathVariable UUID workOrderId,
            @AuthenticationPrincipal Jwt principal,
            @Valid @RequestBody WorkOrderDtos.TransitionRequest request) {
        return workOrderService.transition(organizationId, workOrderId, userId(principal), request);
    }

    private static UUID userId(Jwt principal) {
        return UUID.fromString(principal.getSubject());
    }
}
