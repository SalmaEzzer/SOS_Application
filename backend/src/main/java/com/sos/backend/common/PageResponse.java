package com.sos.backend.common;

import java.util.List;

/** Stable JSON envelope for paginated API results. */
public record PageResponse<T>(List<T> content, PageMetadata page) {
    public PageResponse {
        content = List.copyOf(content);
    }
}
