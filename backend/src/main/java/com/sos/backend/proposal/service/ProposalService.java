package com.sos.backend.proposal.service;

import com.sos.backend.common.PageResponse;
import com.sos.backend.exception.ApiException;
import com.sos.backend.proposal.dto.ProposalCreateRequest;
import com.sos.backend.proposal.dto.ProposalDecision;
import com.sos.backend.proposal.dto.ProposalResponse;
import com.sos.backend.proposal.dto.ProposalReviewRequest;
import com.sos.backend.proposal.entity.ProposalOperation;
import com.sos.backend.proposal.entity.ProposalStatus;
import com.sos.backend.proposal.entity.ResourceProposal;
import com.sos.backend.proposal.entity.ResourceProposalStatusHistory;
import com.sos.backend.proposal.mapper.ProposalMapper;
import com.sos.backend.proposal.repository.ResourceProposalRepository;
import com.sos.backend.proposal.repository.ResourceProposalStatusHistoryRepository;
import com.sos.backend.security.AuthPrincipal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProposalService {
    private static final List<ProposalStatus> OPEN_STATUSES =
            List.of(ProposalStatus.SUBMITTED, ProposalStatus.IN_REVIEW);
    private static final int MAX_PAGE_SIZE = 50;
    private static final List<String> SORT_FIELDS = List.of("submittedAt", "updatedAt");

    private final ResourceProposalRepository proposals;
    private final ResourceProposalStatusHistoryRepository history;
    private final ProposalMapper mapper;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public ProposalService(ResourceProposalRepository proposals,
            ResourceProposalStatusHistoryRepository history, ProposalMapper mapper,
            JdbcTemplate jdbc, Clock clock) {
        this.proposals = proposals;
        this.history = history;
        this.mapper = mapper;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional
    public ProposalResponse submitProposal(AuthPrincipal principal, ProposalCreateRequest request) {
        requirePrincipal(principal);
        if (request == null || request.operation() == null || request.proposedData() == null) {
            throw badRequest("L'opération et les données de proposition sont obligatoires.");
        }
        ProposalOperation operation = request.operation();
        UUID targetResourceId = request.targetResourceId();
        Integer baseResourceVersion = request.baseResourceVersion();
        Short schemaVersion = request.schemaVersion();
        Map<String, Object> proposedData = request.proposedData();
        if (schemaVersion == null || schemaVersion != 1) {
            throw badRequest("La version de schéma acceptée est 1.");
        }
        if (operation == ProposalOperation.CREATE && (targetResourceId != null || baseResourceVersion != null)) {
            throw badRequest("Une proposition CREATE ne doit pas avoir de cible ni de version de base.");
        }
        if (operation == ProposalOperation.UPDATE
                && (targetResourceId == null || baseResourceVersion == null || baseResourceVersion <= 0)) {
            throw badRequest("Une proposition UPDATE exige une cible et une version positive.");
        }

        Instant now = clock.instant();
        ResourceProposal proposal = new ResourceProposal(principal.userId(), operation, targetResourceId,
                baseResourceVersion, proposedData, schemaVersion);
        proposals.save(proposal);
        history.save(new ResourceProposalStatusHistory(proposal.getId(), null,
                ProposalStatus.SUBMITTED, principal.userId(), now, null));
        return mapper.toResponse(proposal);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProposalResponse> getMyProposals(AuthPrincipal principal, ProposalStatus status,
            Pageable requestedPage) {
        requirePrincipal(principal);
        Pageable page = safePageable(requestedPage);
        Page<ResourceProposal> result = status == null
                ? proposals.findAllBySubmittedByUserId(principal.userId(), page)
                : proposals.findAllBySubmittedByUserIdAndModerationStatus(principal.userId(), status, page);
        return mapper.toPageResponse(result);
    }

    @Transactional(readOnly = true)
    public ProposalResponse getProposal(AuthPrincipal principal, UUID proposalId) {
        requirePrincipal(principal);
        ResourceProposal proposal = proposals.findById(proposalId).orElseThrow(ProposalService::notFound);
        if (!isAdmin(principal) && !proposal.getSubmittedByUserId().equals(principal.userId())) {
            throw notFound();
        }
        return mapper.toResponse(proposal);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProposalResponse> getModerationQueue(AuthPrincipal principal,
            ProposalStatus status, Pageable requestedPage) {
        requireAdmin(principal);
        Pageable page = safePageable(requestedPage);
        Page<ResourceProposal> result = status == null
                ? proposals.findAllByModerationStatusIn(OPEN_STATUSES, page)
                : proposals.findAllByModerationStatus(status, page);
        return mapper.toPageResponse(result);
    }

    @Transactional
    public ProposalResponse markInReview(AuthPrincipal principal, UUID proposalId, String reason) {
        requireAdmin(principal);
        requireReason(reason, "Un motif est requis pour commencer la revue.");
        ResourceProposal proposal = lockProposal(proposalId);
        requireStatus(proposal, ProposalStatus.SUBMITTED);
        return mapper.toResponse(transition(proposal, principal.userId(), ProposalStatus.IN_REVIEW, reason));
    }

    @Transactional
    public ProposalResponse reviewProposal(AuthPrincipal principal, UUID proposalId,
            ProposalReviewRequest request) {
        requireAdmin(principal);
        if (request == null || request.decision() == null) throw badRequest("La décision est obligatoire.");
        String reason = request.reason();
        requireReason(reason, "Un motif est requis pour la décision.");
        ResourceProposal proposal = lockProposal(proposalId);
        requireStatus(proposal, ProposalStatus.IN_REVIEW);
        if (request.decision() == ProposalDecision.ACCEPTED) {
            validateExpectedResourceVersion(proposal, request.expectedResourceVersion());
            return mapper.toResponse(transition(proposal, principal.userId(), ProposalStatus.ACCEPTED, reason));
        }
        if (request.decision() == ProposalDecision.REJECTED) {
            return mapper.toResponse(transition(proposal, principal.userId(), ProposalStatus.REJECTED, reason));
        }
        throw badRequest("La décision doit être ACCEPTED ou REJECTED.");
    }

    private void validateExpectedResourceVersion(ResourceProposal proposal, Integer expectedResourceVersion) {
        if (proposal.getOperation() == ProposalOperation.UPDATE) {
            if (expectedResourceVersion == null || expectedResourceVersion <= 0
                    || !expectedResourceVersion.equals(proposal.getBaseResourceVersion())) {
                throw ApiException.conflict("La version attendue ne correspond pas à la proposition.");
            }
            Integer currentVersion = currentResourceVersion(proposal.getTargetResourceId());
            if (!expectedResourceVersion.equals(currentVersion)) {
                throw ApiException.conflict("La ressource a changé depuis la création de la proposition.");
            }
        }
    }

    @Transactional
    public ProposalResponse withdrawProposal(AuthPrincipal principal, UUID proposalId, String reason) {
        requirePrincipal(principal);
        boolean admin = isAdmin(principal);
        if (admin) requireReason(reason, "Un motif est obligatoire pour le retrait par ADMIN.");

        ResourceProposal proposal = lockProposal(proposalId);
        if (!admin && !proposal.getSubmittedByUserId().equals(principal.userId())) {
            throw notFound();
        }
        if (!OPEN_STATUSES.contains(proposal.getModerationStatus())) {
            throw ApiException.conflict("Seules les propositions SUBMITTED ou IN_REVIEW peuvent être retirées.");
        }
        return mapper.toResponse(transition(proposal, principal.userId(), ProposalStatus.WITHDRAWN, reason));
    }

    private ResourceProposal transition(ResourceProposal proposal, UUID actorId,
            ProposalStatus newStatus, String reason) {
        Instant now = clock.instant();
        ProposalStatus previousStatus = proposal.getModerationStatus();
        try {
            proposal.transitionTo(newStatus,
                    newStatus == ProposalStatus.ACCEPTED || newStatus == ProposalStatus.REJECTED ? actorId : null,
                    now, reason);
        } catch (IllegalStateException | IllegalArgumentException exception) {
            throw ApiException.conflict("Cette transition de statut n'est pas autorisée.");
        }
        history.save(new ResourceProposalStatusHistory(proposal.getId(), previousStatus,
                newStatus, actorId, now, reason));
        return proposal;
    }

    private ResourceProposal lockProposal(UUID proposalId) {
        return proposals.findByIdForUpdate(proposalId).orElseThrow(ProposalService::notFound);
    }

    private Integer currentResourceVersion(UUID resourceId) {
        try {
            return jdbc.queryForObject(
                    "select max(version_number) from sos.resource_versions where resource_id = ?",
                    Integer.class, resourceId);
        } catch (EmptyResultDataAccessException exception) {
            return null;
        }
    }

    private static void requireStatus(ResourceProposal proposal, ProposalStatus required) {
        if (proposal.getModerationStatus() != required) {
            throw ApiException.conflict("La proposition doit être au statut " + required + ".");
        }
    }

    private static void requirePrincipal(AuthPrincipal principal) {
        if (principal == null || principal.userId() == null) throw ApiException.unauthorized();
    }

    private static void requireAdmin(AuthPrincipal principal) {
        requirePrincipal(principal);
        if (!isAdmin(principal)) throw ApiException.forbidden();
    }

    private static boolean isAdmin(AuthPrincipal principal) {
        return principal.roles() != null && principal.roles().contains("ADMIN");
    }

    private static void requireReason(String reason, String message) {
        if (reason == null || reason.isBlank()) throw badRequest(message);
        if (reason.length() > 2000) throw badRequest("Le motif ne peut pas dépasser 2000 caractères.");
    }

    private static Pageable safePageable(Pageable requested) {
        int page = requested == null || requested.isUnpaged() ? 0 : Math.max(0, requested.getPageNumber());
        int size = requested == null || requested.isUnpaged() ? 20
                : Math.min(MAX_PAGE_SIZE, Math.max(1, requested.getPageSize()));
        Sort sort = requested == null ? Sort.unsorted() : requested.getSort();
        List<Sort.Order> orders = sort.stream()
                .filter(order -> SORT_FIELDS.contains(order.getProperty())).toList();
        return PageRequest.of(page, size, orders.isEmpty()
                ? Sort.by(Sort.Order.desc("submittedAt")) : Sort.by(orders));
    }

    private static ApiException badRequest(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "La proposition demandée n'existe pas.");
    }
}
