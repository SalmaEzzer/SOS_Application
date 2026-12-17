package com.sos.backend.report.dto;

import com.sos.backend.report.entity.ReportType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReportCreateRequest(
        @NotNull @Valid ReportTarget target,
        @NotNull ReportType reportType,
        @Size(max = 4000) String description) { }
