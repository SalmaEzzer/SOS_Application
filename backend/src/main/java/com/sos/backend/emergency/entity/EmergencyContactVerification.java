package com.sos.backend.emergency.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(schema = "sos", name = "emergency_contact_verifications")
public class EmergencyContactVerification {
    @Id
    private UUID id;
    private UUID emergencyContactId;
    private UUID officialSourceId;
    private String outcome;
    private Instant checkedAt;
    private Instant validUntil;
    private Instant createdAt;
}
