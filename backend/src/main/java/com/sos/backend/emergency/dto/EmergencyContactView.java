package com.sos.backend.emergency.dto;

import com.sos.backend.location.dto.CityView;
import com.sos.backend.location.dto.RegionView;
import java.time.Instant;
import java.util.UUID;

public record EmergencyContactView(UUID id, EmergencyServiceView service, RegionView region, CityView city,
        String phoneNumber, String publicationStatus, String verificationStatus, Instant verifiedAt,
        Instant validUntil, Source source) {
    public record Source(String name, String authority, String url) {}
}
