package com.sos.backend.common;

/** Pagination metadata shared by list responses. The page index is zero-based. */
public record PageMetadata(
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext) {
}
