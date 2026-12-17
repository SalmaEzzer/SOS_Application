package com.sos.backend.location.dto;

import com.sos.backend.exception.ApiException;
import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;

/** Request-scoped only. Language negotiation belongs to the HTTP layer. */
public record NearbySearchQuery(BigDecimal latitude, BigDecimal longitude, BigDecimal radiusKm,
                                UUID categoryId, int page, int size, String sort) {
    private static final Set<String> SORTS = Set.of(
            "distanceKm,asc", "distanceKm,desc", "name,asc", "name,desc", "updatedAt,asc", "updatedAt,desc");

    public NearbySearchQuery {
        checkRange(latitude, BigDecimal.valueOf(-90), BigDecimal.valueOf(90), "latitude");
        checkRange(longitude, BigDecimal.valueOf(-180), BigDecimal.valueOf(180), "longitude");
        checkRange(radiusKm, BigDecimal.valueOf(1, 1), BigDecimal.valueOf(100), "radiusKm");
        if (page < 0) throw invalid("page");
        if (size < 1 || size > 50) throw invalid("size");
        if (sort == null || !SORTS.contains(sort)) throw invalid("sort");
    }

    public static NearbySearchQuery parse(String latitude, String longitude, String radiusKm,
                                          String categoryId, String page, String size, String sort) {
        return new NearbySearchQuery(decimal(latitude, "latitude"), decimal(longitude, "longitude"),
                decimal(radiusKm, "radiusKm"), category(categoryId), integer(page, "page", 0),
                integer(size, "size", 20), sort == null ? "distanceKm,asc" : sort);
    }

    private static void checkRange(BigDecimal value, BigDecimal min, BigDecimal max, String field) {
        if (value == null || value.compareTo(min) < 0 || value.compareTo(max) > 0) throw invalid(field);
    }

    private static BigDecimal decimal(String raw, String field) {
        if (raw == null) throw invalid(field);
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException ignored) {
            throw invalid(field);
        }
    }

    private static int integer(String raw, String field, int fallback) {
        if (raw == null) return fallback;
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ignored) {
            throw invalid(field);
        }
    }

    private static UUID category(String raw) {
        if (raw == null) return null;
        try {
            UUID id = UUID.fromString(raw);
            if (id.toString().equalsIgnoreCase(raw)) return id;
        } catch (IllegalArgumentException ignored) {
            // Do not propagate the raw input in error messages.
        }
        throw invalid("categoryId");
    }

    private static ApiException invalid(String field) {
        return new ApiException(HttpStatus.BAD_REQUEST, "Paramètre invalide ou absent (" + field + ").");
    }

    @Override
    public String toString() {
        return "NearbySearchQuery[redacted]";
    }
}
