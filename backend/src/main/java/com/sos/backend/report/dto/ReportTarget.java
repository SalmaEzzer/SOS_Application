package com.sos.backend.report.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ReportTarget(@NotNull ReportTargetType targetType, @NotNull UUID id) { }
