package com.sos.backend.resource.controller;

import com.sos.backend.common.PageResponse;
import com.sos.backend.common.SupportedLocale;
import com.sos.backend.resource.dto.AdminResourceCreateRequest;
import com.sos.backend.resource.dto.AdminResourceUpdateRequest;
import com.sos.backend.resource.dto.ResourceContactVerificationRequest;
import com.sos.backend.resource.dto.ResourceDetail;
import com.sos.backend.resource.dto.ResourceStatusChangeRequest;
import com.sos.backend.resource.dto.ResourceSummary;
import com.sos.backend.resource.dto.ResourceVerificationRequest;
import com.sos.backend.resource.entity.PublicationStatus;
import com.sos.backend.resource.service.AdminResourceService;
import com.sos.backend.security.AuthPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/resources")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Admin Resources", description = "Endpoints d'administration et de gestion des ressources (Rôle ADMIN requis)")
public class AdminResourceController {

    private final AdminResourceService adminResourceService;

    public AdminResourceController(AdminResourceService adminResourceService) {
        this.adminResourceService = adminResourceService;
    }

    @GetMapping
    @Operation(summary = "Lister toutes les ressources (administrateur, incluant brouillons et suspendues)")
    public ResponseEntity<PageResponse<ResourceSummary>> listAdminResources(
            @RequestParam(required = false) PublicationStatus publicationStatus,
            @RequestParam(required = false) UUID cityId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String locale,
            @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage,
            @PageableDefault(size = 20, sort = "updatedAt") Pageable pageable
    ) {
        SupportedLocale resolvedLocale = resolveLocale(locale, acceptLanguage);
        PageResponse<ResourceSummary> response = adminResourceService.findAdminResources(
                publicationStatus, cityId, categoryId, pageable, resolvedLocale
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{resourceId}")
    @Operation(summary = "Consulter le détail d'une ressource (administrateur, tous statuts)")
    public ResponseEntity<ResourceDetail> getAdminResource(
            @PathVariable UUID resourceId,
            @RequestParam(required = false) String locale,
            @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        SupportedLocale resolvedLocale = resolveLocale(locale, acceptLanguage);
        ResourceDetail detail = adminResourceService.findAdminResourceById(resourceId, resolvedLocale);
        return ResponseEntity.ok(detail);
    }

    @PostMapping
    @Operation(summary = "Créer une nouvelle ressource (administrateur)")
    public ResponseEntity<ResourceDetail> createResource(
            @Valid @RequestBody AdminResourceCreateRequest request,
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestParam(required = false) String locale,
            @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        SupportedLocale resolvedLocale = resolveLocale(locale, acceptLanguage);
        ResourceDetail detail = adminResourceService.createResource(request, principal != null ? principal.userId() : null, resolvedLocale);
        return ResponseEntity.status(201).body(detail);
    }

    @PatchMapping("/{resourceId}")
    @Operation(summary = "Mettre à jour une ressource existante (administrateur)")
    public ResponseEntity<ResourceDetail> updateResource(
            @PathVariable UUID resourceId,
            @Valid @RequestBody AdminResourceUpdateRequest request,
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestParam(required = false) String locale,
            @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        SupportedLocale resolvedLocale = resolveLocale(locale, acceptLanguage);
        ResourceDetail detail = adminResourceService.updateResource(resourceId, request, principal != null ? principal.userId() : null, resolvedLocale);
        return ResponseEntity.ok(detail);
    }

    @PutMapping("/{resourceId}/status")
    @Operation(summary = "Modifier les statuts de publication, modération et vérification d'une ressource")
    public ResponseEntity<ResourceDetail> updateResourceStatus(
            @PathVariable UUID resourceId,
            @Valid @RequestBody ResourceStatusChangeRequest request,
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestParam(required = false) String locale,
            @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        SupportedLocale resolvedLocale = resolveLocale(locale, acceptLanguage);
        ResourceDetail detail = adminResourceService.updateResourceStatus(resourceId, request, principal != null ? principal.userId() : null, resolvedLocale);
        return ResponseEntity.ok(detail);
    }

    @PostMapping("/{resourceId}/verifications")
    @Operation(summary = "Ajouter un événement de vérification pour une ressource")
    public ResponseEntity<ResourceDetail> addResourceVerification(
            @PathVariable UUID resourceId,
            @Valid @RequestBody ResourceVerificationRequest request,
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestParam(required = false) String locale,
            @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        SupportedLocale resolvedLocale = resolveLocale(locale, acceptLanguage);
        ResourceDetail detail = adminResourceService.addResourceVerification(resourceId, request, principal != null ? principal.userId() : null, resolvedLocale);
        return ResponseEntity.status(201).body(detail);
    }

    @PostMapping("/{resourceId}/contacts/{contactId}/verifications")
    @Operation(summary = "Ajouter un événement de vérification pour un contact d'une ressource")
    public ResponseEntity<ResourceDetail> addContactVerification(
            @PathVariable UUID resourceId,
            @PathVariable UUID contactId,
            @Valid @RequestBody ResourceContactVerificationRequest request,
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestParam(required = false) String locale,
            @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        SupportedLocale resolvedLocale = resolveLocale(locale, acceptLanguage);
        ResourceDetail detail = adminResourceService.addContactVerification(resourceId, contactId, request, principal != null ? principal.userId() : null, resolvedLocale);
        return ResponseEntity.status(201).body(detail);
    }

    private SupportedLocale resolveLocale(String localeParam, String acceptLanguageHeader) {
        if (localeParam != null && !localeParam.isBlank()) {
            try {
                return SupportedLocale.fromLanguageTag(localeParam);
            } catch (Exception ignored) {}
        }
        if (acceptLanguageHeader != null && acceptLanguageHeader.toLowerCase().contains("ar-ma")) {
            return SupportedLocale.AR_MA;
        }
        return SupportedLocale.FR_MA;
    }
}
