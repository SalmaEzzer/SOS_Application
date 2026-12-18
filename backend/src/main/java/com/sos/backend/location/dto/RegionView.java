package com.sos.backend.location.dto;

import java.util.UUID;

public record RegionView(
    UUID id,
    String code,
    String name
) {}
