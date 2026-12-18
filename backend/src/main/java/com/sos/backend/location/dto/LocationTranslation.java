package com.sos.backend.location.dto;

import com.sos.backend.common.SupportedLocale;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LocationTranslation(@NotNull SupportedLocale locale, @NotBlank @Size(max = 160) String name) {}
