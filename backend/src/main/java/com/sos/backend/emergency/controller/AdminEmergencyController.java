package com.sos.backend.emergency.controller;

import com.sos.backend.common.PageResponse;
import com.sos.backend.emergency.dto.EmergencyAdmin.*;
import com.sos.backend.emergency.repository.AdminEmergencyQueries;
import com.sos.backend.emergency.service.AdminEmergencyService;
import com.sos.backend.security.AuthPrincipal;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(AdminEmergencyController.ROOT)
public class AdminEmergencyController {
    static final String ROOT = "/api/v1/admin/emergency";
    private final AdminEmergencyService service;
    private final AdminEmergencyQueries queries;

    public AdminEmergencyController(AdminEmergencyService service, AdminEmergencyQueries queries) {
        this.service = service;
        this.queries = queries;
    }

    @GetMapping("/contacts")
    public PageResponse<Contact> contacts(@RequestParam(required = false) UUID regionId,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) Publication publicationStatus,
            @RequestParam(required = false) Moderation moderationStatus,
            @RequestParam(required = false) Verification verificationStatus,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {
        return queries.contacts(regionId, serviceId, publicationStatus, moderationStatus, verificationStatus,
                page, size, sort);
    }

    @PostMapping("/contacts")
    public ResponseEntity<Contact> createContact(@AuthenticationPrincipal AuthPrincipal actor,
            @Valid @RequestBody ContactWrite request) {
        var result = service.contact(actor.userId(), null, request);
        return ResponseEntity.created(URI.create(ROOT + "/contacts/" + result.id())).body(result);
    }

    @PatchMapping("/contacts/{contactId}")
    public Contact updateContact(@AuthenticationPrincipal AuthPrincipal actor, @PathVariable UUID contactId,
            @Valid @RequestBody ContactWrite request) {
        return service.contact(actor.userId(), contactId, request);
    }

    @PostMapping("/contacts/{contactId}/verifications")
    public ResponseEntity<Contact> verify(@AuthenticationPrincipal AuthPrincipal actor, @PathVariable UUID contactId,
            @Valid @RequestBody Check check) {
        var result = service.verify(actor.userId(), contactId, check);
        return ResponseEntity.created(URI.create(ROOT + "/contacts/" + contactId + "/verifications/" + result.eventId()))
                .body(result.contact());
    }

    @PutMapping("/contacts/{contactId}/status")
    public Contact status(@AuthenticationPrincipal AuthPrincipal actor, @PathVariable UUID contactId,
            @Valid @RequestBody Status request) {
        return service.status(actor.userId(), contactId, request);
    }

    @GetMapping("/sources")
    public PageResponse<Source> sources(@RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "sourceName,asc") String sort) {
        return service.sources(active, page, size, sort);
    }

    @PostMapping("/sources")
    public ResponseEntity<Source> createSource(@AuthenticationPrincipal AuthPrincipal actor,
            @Valid @RequestBody SourceWrite request) {
        var source = service.source(actor.userId(), null, request);
        return ResponseEntity.created(URI.create(ROOT + "/sources/" + source.id())).body(source);
    }

    @PatchMapping("/sources/{sourceId}")
    public Source updateSource(@AuthenticationPrincipal AuthPrincipal actor, @PathVariable UUID sourceId,
            @Valid @RequestBody SourceWrite request) {
        return service.source(actor.userId(), sourceId, request);
    }
}
