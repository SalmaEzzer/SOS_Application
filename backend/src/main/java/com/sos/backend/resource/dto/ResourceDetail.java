package com.sos.backend.resource.dto;

import com.sos.backend.category.dto.CategoryView;
import com.sos.backend.location.dto.CityView;
import com.sos.backend.location.dto.Coordinates;
import com.sos.backend.location.dto.RegionView;
import com.sos.backend.resource.entity.FeeStatus;
import com.sos.backend.resource.entity.PublicationStatus;
import com.sos.backend.resource.entity.VerificationStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ResourceDetail(
    UUID id,
    String name,
    String description,
    String addressText,
    String accessibilityNotes,
    String timeZone,
    List<CategoryView> categories,
    CityView city,
    RegionView region,
    Coordinates coordinates,
    Double distanceKm,
    PublicationStatus publicationStatus,
    VerificationStatus verificationStatus,
    FeeStatus feeStatus,
    List<ResourceContactView> contacts,
    List<OpeningHoursView> openingHours,
    List<ScheduleExceptionView> scheduleExceptions,
    Instant updatedAt
) {}
