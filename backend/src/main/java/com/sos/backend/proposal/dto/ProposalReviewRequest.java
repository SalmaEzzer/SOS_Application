package com.sos.backend.proposal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ProposalReviewRequest(
        @NotNull ProposalDecision decision,
        @NotBlank @Size(max = 2000) String reason,
        @Positive Integer expectedResourceVersion) { }
