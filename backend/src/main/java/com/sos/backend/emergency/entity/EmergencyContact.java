package com.sos.backend.emergency.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(schema = "sos", name = "emergency_contacts")
public class EmergencyContact {
    @Id
    private UUID id;
    private UUID emergencyServiceId;
    private UUID regionId;
    private UUID cityId;
    private String phoneNumber;
    private String publicationStatus;
    private String moderationStatus;
    private String verificationStatus;
    private Instant verifiedAt;
    private Instant validUntil;
    private Instant publishedAt;
    private Instant archivedAt;
    private Instant createdAt;
}
