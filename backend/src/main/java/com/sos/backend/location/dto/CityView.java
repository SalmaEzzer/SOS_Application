package com.sos.backend.location.dto;

import java.util.UUID;

public record CityView(
    UUID id,
    String code,
    String name,
    RegionView region
) {}
