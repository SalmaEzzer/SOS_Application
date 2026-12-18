package com.sos.backend.report.dto;

import com.sos.backend.report.entity.ReportStatus;
import com.sos.backend.report.entity.ReportType;
import java.time.Instant;
import java.util.UUID;

/** Public report view; the reporter and assigned reviewer IDs are not exposed. */
public record ReportView(
        UUID id,
        ReportStatus status,
        Instant createdAt,
        UUID resourceId,
        UUID emergencyContactId,
        ReportType reportType,
        String description,
        String resolutionNote) { }
