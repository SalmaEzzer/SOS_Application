package com.sos.backend.proposal.controller;

import com.sos.backend.common.ContributionPage;
import com.sos.backend.common.PageResponse;
import com.sos.backend.proposal.dto.ProposalResponse;
import com.sos.backend.proposal.dto.ProposalReviewRequest;
import com.sos.backend.proposal.entity.ProposalStatus;
import com.sos.backend.proposal.service.ProposalService;
import com.sos.backend.security.AuthPrincipal;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/v1/admin/proposals")
@SecurityRequirement(name = "bearerAuth")
public class AdminProposalController {
    private final ProposalService proposals;

    public AdminProposalController(ProposalService proposals) { this.proposals = proposals; }

    @GetMapping
    public PageResponse<ProposalResponse> listQueue(
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestParam(required = false) ProposalStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        var pageable = ContributionPage.parse(page, size, sort, "submittedAt");
        return proposals.getModerationQueue(principal, status, pageable);
    }

    @PostMapping("/{proposalId}/in-review")
    public ProposalResponse markInReview(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PathVariable UUID proposalId,
            @RequestParam String reason) {
        return proposals.markInReview(principal, proposalId, reason);
    }

    @PostMapping("/{proposalId}/review")
    public ProposalResponse review(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PathVariable UUID proposalId,
            @Valid @RequestBody ProposalReviewRequest request) {
        return proposals.reviewProposal(principal, proposalId, request);
    }
}
