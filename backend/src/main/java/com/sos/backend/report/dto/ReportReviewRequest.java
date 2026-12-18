package com.sos.backend.report.dto;

import com.sos.backend.report.entity.ReportStatus;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReportReviewRequest(
        @NotNull ReportStatus status,
        @Size(max = 2000) String resolutionNote) {

    @AssertTrue(message = "IN_REVIEW interdit resolutionNote; RESOLVED/DISMISSED exigent une note non blanche.")
    public boolean isResolutionNoteConsistentWithStatus() {
        if (status == null) return true;
        return switch (status) {
            case IN_REVIEW -> resolutionNote == null;
            case RESOLVED, DISMISSED -> resolutionNote != null && !resolutionNote.isBlank();
            case OPEN -> false;
        };
    }
}
