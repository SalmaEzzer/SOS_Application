package com.sos.backend.location.controller;

import com.sos.backend.common.PageResponse;
import com.sos.backend.common.SupportedLocale;
import com.sos.backend.exception.ApiException;
import com.sos.backend.location.dto.CityView;
import com.sos.backend.location.dto.RegionView;
import com.sos.backend.location.service.LocationService;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/locations")
public class LocationController {
    private final LocationService service;

    public LocationController(LocationService service) {
        this.service = service;
    }

    @GetMapping("/regions")
    public ResponseEntity<List<RegionView>> regions(@RequestParam(required = false) String locale,
            @RequestHeader(value = "Accept-Language", required = false) String language) {
        return response(service.regions(resolve(locale, language)));
    }

    @GetMapping("/regions/{regionId}/cities")
    public ResponseEntity<PageResponse<CityView>> cities(@PathVariable UUID regionId,
            @RequestParam(required = false) String locale,
            @RequestHeader(value = "Accept-Language", required = false) String language,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "name,asc") String sort) {
        return response(service.cities(regionId, resolve(locale, language), page, size, sort));
    }

    @GetMapping("/cities/{cityId}")
    public ResponseEntity<CityView> city(@PathVariable UUID cityId,
            @RequestParam(required = false) String locale,
            @RequestHeader(value = "Accept-Language", required = false) String language) {
        return response(service.city(cityId, resolve(locale, language)));
    }

    private String resolve(String locale, String language) {
        String tag = locale != null ? locale : language;
        try {
            return (tag == null ? SupportedLocale.FR_MA : SupportedLocale.fromLanguageTag(tag)).languageTag();
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Locale non prise en charge.");
        }
    }

    private <T> ResponseEntity<T> response(LocationService.Localized<T> result) {
        return ResponseEntity.ok().varyBy(HttpHeaders.ACCEPT_LANGUAGE)
                .header(HttpHeaders.CONTENT_LANGUAGE, result.language()).body(result.body());
    }
}
