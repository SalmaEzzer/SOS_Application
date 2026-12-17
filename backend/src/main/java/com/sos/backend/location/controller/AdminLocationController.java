package com.sos.backend.location.controller;

import com.sos.backend.common.PageResponse;
import com.sos.backend.location.dto.AdminCityWriteRequest;
import com.sos.backend.location.dto.AdminLocationView;
import com.sos.backend.location.dto.AdminRegionWriteRequest;
import com.sos.backend.location.service.AdminLocationService;
import com.sos.backend.security.AuthPrincipal;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(AdminLocationController.ROOT)
public class AdminLocationController {
    static final String ROOT = "/api/v1/admin/locations";
    private final AdminLocationService service;

    public AdminLocationController(AdminLocationService service) {
        this.service = service;
    }

    @GetMapping("/regions")
    public PageResponse<AdminLocationView> regions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "name,asc") String sort) {
        return service.regions(page, size, sort);
    }

    @PostMapping("/regions")
    public ResponseEntity<AdminLocationView> createRegion(@AuthenticationPrincipal AuthPrincipal actor,
            @Valid @RequestBody AdminRegionWriteRequest request) {
        var result = service.region(actor.userId(), null, request);
        return ResponseEntity.created(URI.create(ROOT + "/regions/" + result.id())).body(result);
    }

    @PatchMapping("/regions/{regionId}")
    public AdminLocationView updateRegion(@AuthenticationPrincipal AuthPrincipal actor,
            @PathVariable UUID regionId, @Valid @RequestBody AdminRegionWriteRequest request) {
        return service.region(actor.userId(), regionId, request);
    }

    @GetMapping("/cities")
    public PageResponse<AdminLocationView> cities(
            @RequestParam(required = false) UUID regionId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "name,asc") String sort) {
        return service.cities(regionId, active, page, size, sort);
    }

    @PostMapping("/cities")
    public ResponseEntity<AdminLocationView> createCity(@AuthenticationPrincipal AuthPrincipal actor,
            @Valid @RequestBody AdminCityWriteRequest request) {
        var result = service.city(actor.userId(), null, request);
        return ResponseEntity.created(URI.create(ROOT + "/cities/" + result.id())).body(result);
    }

    @PatchMapping("/cities/{cityId}")
    public AdminLocationView updateCity(@AuthenticationPrincipal AuthPrincipal actor,
            @PathVariable UUID cityId, @Valid @RequestBody AdminCityWriteRequest request) {
        return service.city(actor.userId(), cityId, request);
    }
}
