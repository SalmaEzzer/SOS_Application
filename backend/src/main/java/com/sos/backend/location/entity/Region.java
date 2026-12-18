package com.sos.backend.location.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "regions", schema = "sos")
public class Region {
    @Id
    private UUID id;
    @Column(length = 32)
    private String code;
    @Column(name = "is_active")
    private boolean active;
}
