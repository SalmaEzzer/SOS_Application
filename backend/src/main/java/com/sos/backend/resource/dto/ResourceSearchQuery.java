package com.sos.backend.resource.dto;

import com.sos.backend.resource.entity.FeeStatus;
import java.util.UUID;

public record ResourceSearchQuery(
    String q,
    UUID categoryId,
    UUID cityId,
    UUID regionId,
    Boolean openNow,
    FeeStatus feeStatus,
    Boolean verified,
    Double nearLatitude,
    Double nearLongitude,
    Double radiusKm
) {}
