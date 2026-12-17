package com.sos.backend.resource.controller;

import com.sos.backend.common.PageResponse;
import com.sos.backend.common.SupportedLocale;
import com.sos.backend.exception.ApiException;
import com.sos.backend.resource.dto.ResourceDetail;
import com.sos.backend.resource.dto.ResourceSearchQuery;
import com.sos.backend.resource.dto.ResourceSummary;
import com.sos.backend.resource.entity.FeeStatus;
import com.sos.backend.resource.service.PublicResourceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/resources")
@Tag(name = "Resources", description = "Endpoints publics de consultation et recherche des ressources")
public class ResourceController {

    private final PublicResourceService publicResourceService;

    public ResourceController(PublicResourceService publicResourceService) {
        this.publicResourceService = publicResourceService;
    }

    @GetMapping
    @Operation(summary = "Rechercher et lister les ressources publiques publiées")
    public ResponseEntity<PageResponse<ResourceSummary>> searchResources(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID cityId,
            @RequestParam(required = false) UUID regionId,
            @RequestParam(required = false) Boolean openNow,
            @RequestParam(required = false) FeeStatus feeStatus,
            @RequestParam(required = false) Boolean verified,
            @RequestParam(required = false) Double nearLatitude,
            @RequestParam(required = false) Double nearLongitude,
            @RequestParam(required = false) Double radiusKm,
            @RequestParam(required = false) String locale,
            @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage,
            @PageableDefault(size = 20, sort = "updatedAt") Pageable pageable
    ) {
        SupportedLocale resolvedLocale = resolveLocale(locale, acceptLanguage);
        ResourceSearchQuery query = new ResourceSearchQuery(
                q, categoryId, cityId, regionId, openNow, feeStatus, verified, nearLatitude, nearLongitude, radiusKm
        );
        PageResponse<ResourceSummary> response = publicResourceService.findPublicResources(query, pageable, resolvedLocale);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{resourceId}")
    @Operation(summary = "Consulter le détail d'une ressource publique par UUID")
    public ResponseEntity<ResourceDetail> getResource(
            @PathVariable UUID resourceId,
            @RequestParam(required = false) String locale,
            @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        SupportedLocale resolvedLocale = resolveLocale(locale, acceptLanguage);
        ResourceDetail detail = publicResourceService.findPublicResourceById(resourceId, resolvedLocale)
                .orElseThrow(() -> new ApiException(org.springframework.http.HttpStatus.NOT_FOUND, "Ressource introuvable ou non publiée"));
        return ResponseEntity.ok(detail);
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
