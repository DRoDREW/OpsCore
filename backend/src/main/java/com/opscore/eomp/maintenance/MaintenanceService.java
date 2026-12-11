package com.opscore.eomp.maintenance;

import com.opscore.eomp.assets.AssetEntity;
import com.opscore.eomp.assets.AssetRepository;
import com.opscore.eomp.identity.UserEntity;
import com.opscore.eomp.identity.UserRepository;
import com.opscore.eomp.organizations.OrganizationMemberEntity;
import com.opscore.eomp.organizations.OrganizationRepository;
import com.opscore.eomp.organizations.TenantAuthorizationService;
import com.opscore.eomp.shared.api.ApiException;
import com.opscore.eomp.shared.api.PageResponse;
import com.opscore.eomp.shared.audit.AuditService;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MaintenanceService {
    private final MaintenanceRequestRepository requestRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final AssetRepository assetRepository;
    private final TenantAuthorizationService authorizationService;
    private final AuditService auditService;
    private final JdbcTemplate jdbcTemplate;

    public MaintenanceService(
            MaintenanceRequestRepository requestRepository,
            OrganizationRepository organizationRepository,
            UserRepository userRepository,
            AssetRepository assetRepository,
            TenantAuthorizationService authorizationService,
            AuditService auditService,
            JdbcTemplate jdbcTemplate) {
        this.requestRepository = requestRepository;
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.assetRepository = assetRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public MaintenanceDtos.RequestResponse create(
            UUID organizationId, UUID actorId, MaintenanceDtos.CreateRequest request) {
        authorizationService.requirePermission(organizationId, actorId, "REQUEST_CREATE");
        UserEntity reporter = userRepository.findById(actorId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "User is unavailable."));
        AssetEntity asset = request.assetId() == null
                ? null
                : assetRepository.findByIdAndOrganization_IdAndArchivedAtIsNull(request.assetId(), organizationId)
                        .orElseThrow(() -> new ApiException(
                                HttpStatus.NOT_FOUND, "ASSET_NOT_FOUND", "Asset is not available."));
        MaintenanceRequestEntity entity = new MaintenanceRequestEntity(
                UUID.randomUUID(),
                organizationRepository.findByIdAndActiveTrue(organizationId)
                        .orElseThrow(() -> new ApiException(
                                HttpStatus.NOT_FOUND, "ORGANIZATION_NOT_FOUND", "Organization is not available.")),
                reporter,
                asset,
                request.title().trim(),
                request.description().trim(),
                request.category().trim(),
                request.priority());
        requestRepository.saveAndFlush(entity);
        writeHistory(organizationId, entity.getId(), actorId, null, entity.getStatus(), null);
        auditService.record(organizationId, actorId, "MAINTENANCE_REQUEST_SUBMITTED", "maintenance_request", entity.getId());
        return MaintenanceDtos.RequestResponse.from(entity);
    }

    @Transactional(readOnly = true)
    public PageResponse<MaintenanceDtos.RequestResponse> list(UUID organizationId, UUID actorId, Pageable pageable) {
        OrganizationMemberEntity member = authorizationService.requireMember(organizationId, actorId);
        Page<MaintenanceRequestEntity> page;
        if (authorizationService.hasPermission(member.getRoleCode(), "REQUEST_READ_ALL")) {
            page = requestRepository.findAllByOrganization_Id(organizationId, pageable);
        } else if (authorizationService.hasPermission(member.getRoleCode(), "REQUEST_READ_OWN")) {
            page = requestRepository.findAllByOrganization_IdAndReporter_Id(organizationId, actorId, pageable);
        } else {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "The requested action is not permitted.");
        }
        return PageResponse.from(page.map(MaintenanceDtos.RequestResponse::from));
    }

    @Transactional(readOnly = true)
    public MaintenanceDtos.RequestResponse get(UUID organizationId, UUID requestId, UUID actorId) {
        OrganizationMemberEntity member = authorizationService.requireMember(organizationId, actorId);
        MaintenanceRequestEntity request = findRequest(organizationId, requestId);
        boolean canReadAll = authorizationService.hasPermission(member.getRoleCode(), "REQUEST_READ_ALL");
        boolean canReadOwn = authorizationService.hasPermission(member.getRoleCode(), "REQUEST_READ_OWN")
                && request.getReporter().getId().equals(actorId);
        if (!canReadAll && !canReadOwn) {
            throw new ApiException(HttpStatus.NOT_FOUND, "REQUEST_NOT_FOUND", "Request is not available.");
        }
        return MaintenanceDtos.RequestResponse.from(request);
    }

    @Transactional
    public MaintenanceDtos.RequestResponse review(
            UUID organizationId,
            UUID requestId,
            UUID actorId,
            MaintenanceDtos.DecisionRequest decision) {
        authorizationService.requirePermission(organizationId, actorId, "REQUEST_REVIEW");
        return transition(organizationId, requestId, actorId, decision, MaintenanceStatus.UNDER_REVIEW, null);
    }

    @Transactional
    public MaintenanceDtos.RequestResponse approve(
            UUID organizationId,
            UUID requestId,
            UUID actorId,
            MaintenanceDtos.DecisionRequest decision) {
        authorizationService.requirePermission(organizationId, actorId, "REQUEST_REVIEW");
        return transition(organizationId, requestId, actorId, decision, MaintenanceStatus.APPROVED, null);
    }

    @Transactional
    public MaintenanceDtos.RequestResponse reject(
            UUID organizationId,
            UUID requestId,
            UUID actorId,
            MaintenanceDtos.DecisionRequest decision) {
        authorizationService.requirePermission(organizationId, actorId, "REQUEST_REVIEW");
        if (decision.reason() == null || decision.reason().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "REJECTION_REASON_REQUIRED", "A rejection reason is required.");
        }
        return transition(
                organizationId,
                requestId,
                actorId,
                decision,
                MaintenanceStatus.REJECTED,
                decision.reason().trim());
    }

    @Transactional
    public void addComment(
            UUID organizationId,
            UUID requestId,
            UUID actorId,
            MaintenanceDtos.AddCommentRequest request) {
        authorizationService.requirePermission(organizationId, actorId, "REQUEST_COMMENT");
        get(organizationId, requestId, actorId);
        jdbcTemplate.update(
                """
                insert into eomp.maintenance_comments (id, organization_id, request_id, author_user_id, body)
                values (?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                organizationId,
                requestId,
                actorId,
                request.body().trim());
        auditService.record(organizationId, actorId, "MAINTENANCE_COMMENT_ADDED", "maintenance_request", requestId);
    }

    private MaintenanceDtos.RequestResponse transition(
            UUID organizationId,
            UUID requestId,
            UUID actorId,
            MaintenanceDtos.DecisionRequest decision,
            MaintenanceStatus target,
            String reason) {
        MaintenanceRequestEntity request = findRequest(organizationId, requestId);
        if (decision.expectedVersion() != request.getVersion()) {
            throw new ApiException(HttpStatus.CONFLICT, "REQUEST_VERSION_CONFLICT", "Request changed; reload and retry.");
        }
        MaintenanceStatus current = request.getStatus();
        boolean allowed = switch (target) {
            case UNDER_REVIEW -> current == MaintenanceStatus.SUBMITTED;
            case APPROVED, REJECTED -> current == MaintenanceStatus.UNDER_REVIEW;
            default -> false;
        };
        if (!allowed) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_REQUEST_TRANSITION", "Request status transition is invalid.");
        }
        request.transition(target, reason);
        requestRepository.saveAndFlush(request);
        writeHistory(organizationId, requestId, actorId, current, target, reason);
        auditService.record(organizationId, actorId, "MAINTENANCE_REQUEST_" + target.name(), "maintenance_request", requestId);
        return MaintenanceDtos.RequestResponse.from(request);
    }

    private MaintenanceRequestEntity findRequest(UUID organizationId, UUID requestId) {
        return requestRepository
                .findByIdAndOrganization_Id(requestId, organizationId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "REQUEST_NOT_FOUND", "Request is not available."));
    }

    private void writeHistory(
            UUID organizationId,
            UUID requestId,
            UUID actorId,
            MaintenanceStatus from,
            MaintenanceStatus to,
            String reason) {
        jdbcTemplate.update(
                """
                insert into eomp.maintenance_request_history
                    (id, organization_id, request_id, actor_user_id, from_status, to_status, reason)
                values (?, ?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                organizationId,
                requestId,
                actorId,
                from == null ? null : from.name(),
                to.name(),
                reason);
    }
}
