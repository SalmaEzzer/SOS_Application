package com.sos.backend.emergency.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(schema = "sos", name = "emergency_contact_status_history")
public class EmergencyContactStatusHistory {
    @Id
    private UUID id;
    private UUID emergencyContactId;
    private String toPublicationStatus;
    private String toModerationStatus;
    private String toVerificationStatus;
    private Instant changedAt;
}
