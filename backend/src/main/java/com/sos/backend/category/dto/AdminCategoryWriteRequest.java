package com.sos.backend.category.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record AdminCategoryWriteRequest(
    @NotBlank @Size(max = 64) String code,
    UUID parentId,
    Short sortOrder,
    Boolean isActive,
    @Valid @Size(min = 1) List<CategoryTranslationDto> translations
) {}
