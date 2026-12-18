package com.sos.backend.location.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "city_translations", schema = "sos")
public class CityTranslation {
    @Embeddable
    public record Key(@Column(name = "city_id") UUID cityId, @Column(length = 5) String locale) {}

    @EmbeddedId
    private Key id;
    @Column(length = 160)
    private String name;
}
