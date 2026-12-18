package com.sos.backend.resource.dto;

import java.time.LocalTime;

public record OpeningHoursView(
    int dayOfWeek,
    LocalTime opensAt,
    LocalTime closesAt
) {}
