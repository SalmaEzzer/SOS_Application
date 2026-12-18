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

    public City() {}

    public City(UUID id, UUID regionId, String code, boolean active) {
        this.id = id;
        this.regionId = regionId;
        this.code = code;
        this.active = active;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getRegionId() { return regionId; }
    public void setRegionId(UUID regionId) { this.regionId = regionId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
