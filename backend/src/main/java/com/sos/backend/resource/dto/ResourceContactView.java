package com.sos.backend.resource.dto;

import com.sos.backend.resource.entity.ContactType;
import com.sos.backend.resource.entity.VerificationStatus;
import java.time.Instant;

public record ResourceContactView(
    ContactType type,
    String value,
    String label,
    VerificationStatus verificationStatus,
    Instant verifiedAt,
    Instant validUntil
) {}
