package com.sos.backend.proposal.dto;

import com.sos.backend.proposal.entity.ProposalOperation;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;

/** Request body for a new resource proposal. proposedData must be a JSON object. */
public record ProposalCreateRequest(
        @NotNull ProposalOperation operation,
        UUID targetResourceId,
        @Min(1) Integer baseResourceVersion,
        @NotNull @Min(1) Short schemaVersion,
        @NotNull Map<String, Object> proposedData) {

    @AssertTrue(message = "CREATE interdit cible/version; UPDATE exige une cible et une version positive.")
    public boolean isOperationTargetAndVersionConsistent() {
        if (operation == null) return true; // @NotNull reports the more specific error.
        if (operation == ProposalOperation.CREATE) {
            return targetResourceId == null && baseResourceVersion == null;
        }
        return targetResourceId != null && baseResourceVersion != null && baseResourceVersion > 0;
    }
}
