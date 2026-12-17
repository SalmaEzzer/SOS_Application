package com.sos.backend.emergency.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(schema = "sos", name = "official_emergency_sources")
public class OfficialEmergencySource {
    @Id
    private UUID id;
    private String sourceName;
    private String authority;
    private String sourceUrl;
    private boolean isActive;
}
