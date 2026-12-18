package com.sos.backend.report.dto;

import com.sos.backend.report.entity.ReportStatus;
import java.time.Instant;
import java.util.UUID;

public record ReportReceipt(UUID id, ReportStatus status, Instant createdAt) { }
