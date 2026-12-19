package com.sos.backend.category.entity;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class CategoryTranslationId implements Serializable {
    private UUID categoryId;
    private String locale;

    public CategoryTranslationId() {}

    public CategoryTranslationId(UUID categoryId, String locale) {
        this.categoryId = categoryId;
        this.locale = locale;
    }

    public UUID getCategoryId() { return categoryId; }
    public void setCategoryId(UUID categoryId) { this.categoryId = categoryId; }

    public String getLocale() { return locale; }
    public void setLocale(String locale) { this.locale = locale; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CategoryTranslationId that = (CategoryTranslationId) o;
        return Objects.equals(categoryId, that.categoryId) && Objects.equals(locale, that.locale);
    }

    @Override
    public int hashCode() {
        return Objects.hash(categoryId, locale);
    }
}
