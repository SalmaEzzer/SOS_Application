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

    public Region() {}

    public Region(UUID id, String code, boolean active) {
        this.id = id;
        this.code = code;
        this.active = active;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
