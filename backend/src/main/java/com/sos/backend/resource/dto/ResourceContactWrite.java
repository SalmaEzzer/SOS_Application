package com.sos.backend.resource.dto;

import com.sos.backend.resource.entity.ContactType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ResourceContactWrite(
    @NotNull ContactType type,
    @NotBlank @Size(max = 500) String value,
    @Size(max = 120) String label,
    Boolean isPublic
) {}
