package com.sos.backend.resource.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

@Entity
@Table(name = "resource_translations", schema = "sos")
@IdClass(ResourceTranslationId.class)
public class ResourceTranslation {
    @Id
    @Column(name = "resource_id", nullable = false)
    private java.util.UUID resourceId;

    @Id
    @Column(name = "locale", length = 5, nullable = false)
    private String locale;

    @Column(name = "name", length = 200, nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "address_text")
    private String addressText;

    @Column(name = "accessibility_notes")
    private String accessibilityNotes;

    public ResourceTranslation() {}

    public ResourceTranslation(java.util.UUID resourceId, String locale, String name, String description, String addressText, String accessibilityNotes) {
        this.resourceId = resourceId;
        this.locale = locale;
        this.name = name;
        this.description = description;
        this.addressText = addressText;
        this.accessibilityNotes = accessibilityNotes;
    }

    public java.util.UUID getResourceId() { return resourceId; }
    public void setResourceId(java.util.UUID resourceId) { this.resourceId = resourceId; }

    public String getLocale() { return locale; }
    public void setLocale(String locale) { this.locale = locale; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getAddressText() { return addressText; }
    public void setAddressText(String addressText) { this.addressText = addressText; }

    public String getAccessibilityNotes() { return accessibilityNotes; }
    public void setAccessibilityNotes(String accessibilityNotes) { this.accessibilityNotes = accessibilityNotes; }
}
