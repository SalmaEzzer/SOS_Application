package com.sos.backend.proposal.controller;

import com.sos.backend.common.PageResponse;
import com.sos.backend.proposal.dto.ProposalCreateRequest;
import com.sos.backend.proposal.dto.ProposalResponse;
import com.sos.backend.proposal.entity.ProposalStatus;
import com.sos.backend.proposal.service.ProposalService;
import com.sos.backend.security.AuthPrincipal;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/v1/proposals")
@SecurityRequirement(name = "bearerAuth")
public class ProposalController {
    private final ProposalService proposals;

    public ProposalController(ProposalService proposals) { this.proposals = proposals; }

    @PostMapping
    public ResponseEntity<ProposalResponse> submit(
            @AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody ProposalCreateRequest request) {
        ProposalResponse response = proposals.submitProposal(principal, request);
        return ResponseEntity.created(URI.create("/api/v1/proposals/" + response.id())).body(response);
    }

    @GetMapping
    public PageResponse<ProposalResponse> listMine(
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestParam(required = false) ProposalStatus status,
            @PageableDefault(size = 20, sort = "submittedAt", direction = Sort.Direction.DESC)
                    Pageable pageable) {
        return proposals.getMyProposals(principal, status, pageable);
    }

    @GetMapping("/{proposalId}")
    public ProposalResponse get(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PathVariable UUID proposalId) {
        return proposals.getProposal(principal, proposalId);
    }

    @DeleteMapping("/{proposalId}")
    public ResponseEntity<Void> withdraw(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PathVariable UUID proposalId,
            @RequestParam(required = false) String reason) {
        proposals.withdrawProposal(principal, proposalId, reason);
        return ResponseEntity.noContent().build();
    }
}
