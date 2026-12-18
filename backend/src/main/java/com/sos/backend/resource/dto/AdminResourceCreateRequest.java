package com.sos.backend.resource.dto;

import com.sos.backend.location.dto.Coordinates;
import com.sos.backend.resource.entity.FeeStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record AdminResourceCreateRequest(
    @NotNull UUID cityId,
    Coordinates coordinates,
    @Size(max = 64) String timeZone,
    FeeStatus feeStatus,
    @Valid @Size(min = 1, max = 2) List<ResourceTranslationDto> translations,
    List<UUID> categoryIds,
    @Valid List<ResourceContactWrite> contacts,
    @Valid List<OpeningHoursView> openingHours
) {}
