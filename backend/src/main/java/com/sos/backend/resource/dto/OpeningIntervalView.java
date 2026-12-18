package com.sos.backend.resource.dto;

import java.time.LocalTime;

public record OpeningIntervalView(
    LocalTime opensAt,
    LocalTime closesAt
) {}
