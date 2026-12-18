package com.sos.backend.proposal.dto;

import com.sos.backend.proposal.entity.ProposalStatus;
import java.time.Instant;

/** History view. Actor identity is omitted because the API has no history actor field. */
public record ProposalStatusHistoryResponse(
        ProposalStatus fromStatus,
        ProposalStatus toStatus,
        Instant changedAt,
        String reason) { }
