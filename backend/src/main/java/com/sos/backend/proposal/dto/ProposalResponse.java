package com.sos.backend.proposal.dto;

import com.sos.backend.proposal.entity.ProposalOperation;
import com.sos.backend.proposal.entity.ProposalStatus;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Public proposal view; deliberately excludes submitter and reviewer user IDs. */
public record ProposalResponse(
        UUID id,
        ProposalOperation operation,
        UUID targetResourceId,
        Integer baseResourceVersion,
        Map<String, Object> proposedData,
        Short schemaVersion,
        ProposalStatus moderationStatus,
        Instant submittedAt,
        Instant reviewedAt,
        String reviewNote) { }
