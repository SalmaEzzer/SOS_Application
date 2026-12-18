package com.sos.backend.location.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public final class AdminCityWriteRequest {
    @JsonSetter(nulls = Nulls.FAIL)
    private UUID regionId;

    public UUID regionId() { return regionId; }

    @JsonSetter(nulls = Nulls.FAIL)
    @Size(min = 1, max = 64)
    private String code;

    @JsonSetter(nulls = Nulls.FAIL)
    private Boolean isActive;

    @JsonSetter(nulls = Nulls.FAIL)
    @Size(min = 1, max = 2)
    private List<@NotNull @Valid LocationTranslation> translations;

    public String code() { return code; }
    public Boolean isActive() { return isActive; }
    public List<LocationTranslation> translations() { return translations; }
}
