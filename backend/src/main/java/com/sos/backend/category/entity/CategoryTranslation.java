package com.sos.backend.category.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

@Entity
@Table(name = "category_translations", schema = "sos")
@IdClass(CategoryTranslationId.class)
public class CategoryTranslation {
    @Id
    @Column(name = "category_id", nullable = false)
    private java.util.UUID categoryId;

    @Id
    @Column(name = "locale", length = 5, nullable = false)
    private String locale;

    @Column(name = "name", length = 120, nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    public CategoryTranslation() {}

    public CategoryTranslation(java.util.UUID categoryId, String locale, String name, String description) {
        this.categoryId = categoryId;
        this.locale = locale;
        this.name = name;
        this.description = description;
    }

    public java.util.UUID getCategoryId() { return categoryId; }
    public void setCategoryId(java.util.UUID categoryId) { this.categoryId = categoryId; }

    public String getLocale() { return locale; }
    public void setLocale(String locale) { this.locale = locale; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
