package com.sos.backend.resource.dto;

import com.sos.backend.location.dto.Coordinates;
import com.sos.backend.resource.entity.FeeStatus;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;

public record AdminResourceUpdateRequest(
    UUID cityId,
    Coordinates coordinates,
    String timeZone,
    FeeStatus feeStatus,
    @Valid List<ResourceTranslationDto> translations,
    List<UUID> categoryIds,
    @Valid List<ResourceContactWrite> contacts,
    @Valid List<OpeningHoursView> openingHours,
    Integer expectedVersion
) {}
