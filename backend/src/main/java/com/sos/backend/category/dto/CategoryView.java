package com.sos.backend.category.dto;

import java.util.UUID;

public record CategoryView(
    UUID id,
    String code,
    UUID parentId,
    String name,
    String description,
    int sortOrder
) {}
