package com.sos.backend.emergency.entity;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(schema = "sos", name = "emergency_service_translations")
public class EmergencyServiceTranslation {
    @Embeddable
    public record Key(UUID emergencyServiceId, String locale) {}

    @EmbeddedId
    private Key id;
    private String name;
    private String description;
}
