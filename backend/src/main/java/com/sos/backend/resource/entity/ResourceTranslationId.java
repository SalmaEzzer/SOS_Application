package com.sos.backend.resource.entity;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class ResourceTranslationId implements Serializable {
    private UUID resourceId;
    private String locale;

    public ResourceTranslationId() {}

    public ResourceTranslationId(UUID resourceId, String locale) {
        this.resourceId = resourceId;
        this.locale = locale;
    }

    public UUID getResourceId() { return resourceId; }
    public void setResourceId(UUID resourceId) { this.resourceId = resourceId; }

    public String getLocale() { return locale; }
    public void setLocale(String locale) { this.locale = locale; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ResourceTranslationId that = (ResourceTranslationId) o;
        return Objects.equals(resourceId, that.resourceId) && Objects.equals(locale, that.locale);
    }

    @Override
    public int hashCode() {
        return Objects.hash(resourceId, locale);
    }
}
