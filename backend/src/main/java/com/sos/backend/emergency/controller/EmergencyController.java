package com.sos.backend.emergency.controller;

import com.sos.backend.common.PageResponse;
import com.sos.backend.emergency.dto.EmergencyContactView;
import com.sos.backend.emergency.dto.EmergencyServiceView;
import com.sos.backend.emergency.service.PublicEmergencyService;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/emergency")
public class EmergencyController {
    private final PublicEmergencyService service;

    public EmergencyController(PublicEmergencyService service) {
        this.service = service;
    }

    @GetMapping("/services")
    public ResponseEntity<List<EmergencyServiceView>> services(@RequestParam(required = false) String locale,
            @RequestHeader(value = "Accept-Language", required = false) String language) {
        return response(service.services(service.locale(locale, language)));
    }

    @GetMapping("/contacts")
    public ResponseEntity<PageResponse<EmergencyContactView>> contacts(
            @io.swagger.v3.oas.annotations.Parameter(required = true) @RequestParam(required = false) UUID regionId,
            @RequestParam(required = false) UUID cityId,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) String locale,
            @RequestHeader(value = "Accept-Language", required = false) String language,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "validUntil,asc") String sort) {
        return response(service.contacts(regionId, cityId, serviceId, service.locale(locale, language), page, size, sort));
    }

    @GetMapping("/contacts/{contactId}")
    public ResponseEntity<EmergencyContactView> contact(@PathVariable UUID contactId,
            @RequestParam(required = false) String locale,
            @RequestHeader(value = "Accept-Language", required = false) String language) {
        return response(service.contact(contactId, service.locale(locale, language)));
    }

    private <T> ResponseEntity<T> response(PublicEmergencyService.Localized<T> result) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).varyBy(HttpHeaders.ACCEPT_LANGUAGE)
                .header(HttpHeaders.CONTENT_LANGUAGE, result.languages()).body(result.body());
    }
}
