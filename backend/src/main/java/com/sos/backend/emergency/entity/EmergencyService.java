package com.sos.backend.emergency.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(schema = "sos", name = "emergency_services")
public class EmergencyService {
    @Id
    private UUID id;
    private String code;
    private boolean isActive;
}
