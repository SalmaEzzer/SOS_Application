package com.sos.backend.resource.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record ResourceVerificationRequest(
    @NotNull UUID sourceId,
    @NotBlank String outcome, // CONFIRMED, NOT_CONFIRMED, UNREACHABLE
    @NotNull Instant checkedAt,
    Instant validUntil,
    @Size(max = 2000) String notes
) {}
