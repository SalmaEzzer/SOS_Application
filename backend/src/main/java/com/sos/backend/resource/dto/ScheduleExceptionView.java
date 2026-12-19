package com.sos.backend.resource.dto;

import java.time.LocalDate;
import java.util.List;

public record ScheduleExceptionView(
    LocalDate exceptionDate,
    boolean closedAllDay,
    String note,
    List<OpeningIntervalView> intervals
) {}
