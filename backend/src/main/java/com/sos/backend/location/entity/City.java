package com.sos.backend.location.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "cities", schema = "sos")
public class City {
    @Id
    private UUID id;
    @Column(name = "region_id")
    private UUID regionId;
    @Column(length = 64)
    private String code;
    @Column(name = "is_active")
    private boolean active;
}
