package com.sos.backend.resource.dto;

import com.sos.backend.common.SupportedLocale;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ResourceTranslationDto(
    @NotNull SupportedLocale locale,
    @NotBlank @Size(max = 200) String name,
    String description,
    String addressText,
    String accessibilityNotes
) {}
