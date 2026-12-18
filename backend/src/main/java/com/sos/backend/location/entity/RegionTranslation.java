package com.sos.backend.location.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "region_translations", schema = "sos")
public class RegionTranslation {
    @Embeddable
    public record Key(@Column(name = "region_id") UUID regionId, @Column(length = 5) String locale) {}

    @EmbeddedId
    private Key id;
    @Column(length = 160)
    private String name;
}
