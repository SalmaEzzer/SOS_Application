package com.sos.backend.location.dto;

import java.util.List;
import java.util.UUID;

/** AdminRegion and AdminCity share the same OpenAPI response fields. */
public record AdminLocationView(UUID id, String code, boolean isActive, List<LocationTranslation> translations) {}
