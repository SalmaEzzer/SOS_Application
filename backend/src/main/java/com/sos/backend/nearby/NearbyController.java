package com.sos.backend.nearby;

import com.sos.backend.common.PageResponse;
import com.sos.backend.common.SupportedLocale;
import com.sos.backend.exception.ApiException;
import com.sos.backend.location.dto.NearbySearchQuery;
import com.sos.backend.resource.dto.ResourceSummary;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class NearbyController {
    private final NearbyService service;

    public NearbyController(NearbyService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/locations/nearby")
    public ResponseEntity<PageResponse<ResourceSummary>> nearby(
            @RequestParam(required = false) String latitude,
            @RequestParam(required = false) String longitude,
            @RequestParam(required = false) String radiusKm,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String sort,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String language) {
        var query = NearbySearchQuery.parse(latitude, longitude, radiusKm, categoryId, page, size, sort);
        SupportedLocale locale;
        try {
            locale = language == null ? SupportedLocale.FR_MA : SupportedLocale.fromLanguageTag(language);
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Locale non prise en charge.");
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).varyBy(HttpHeaders.ACCEPT_LANGUAGE)
                .body(service.search(query, locale));
    }
}
