package com.sos.backend.location.dto;

import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;
public record AdminLocationView(UUID id, String code, boolean isActive, List<LocationTranslation> translations,
        @JsonInclude(JsonInclude.Include.NON_NULL) UUID regionId) {
    public AdminLocationView(UUID id, String code, boolean isActive, List<LocationTranslation> translations) {
        this(id, code, isActive, translations, null);
    }
}
