package com.sos.backend.category.controller;

import com.sos.backend.category.dto.AdminCategoryWriteRequest;
import com.sos.backend.category.dto.CategoryView;
import com.sos.backend.category.service.CategoryService;
import com.sos.backend.common.PageResponse;
import com.sos.backend.common.SupportedLocale;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/categories")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Admin Categories", description = "Endpoints d'administration des catégories (Rôle ADMIN requis)")
public class AdminCategoryController {

    private final CategoryService categoryService;

    public AdminCategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    @Operation(summary = "Lister toutes les catégories (administrateur)")
    public ResponseEntity<PageResponse<CategoryView>> listAdminCategories(
            @RequestParam(required = false) String locale,
            @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage,
            @PageableDefault(size = 20, sort = "sortOrder") Pageable pageable
    ) {
        SupportedLocale resolvedLocale = resolveLocale(locale, acceptLanguage);
        PageResponse<CategoryView> response = categoryService.findAllAdminCategories(pageable, resolvedLocale);
        return ResponseEntity.ok(response);
    }

    @PostMapping
    @Operation(summary = "Créer une nouvelle catégorie (administrateur)")
    public ResponseEntity<CategoryView> createCategory(
            @Valid @RequestBody AdminCategoryWriteRequest request,
            @RequestParam(required = false) String locale,
            @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        SupportedLocale resolvedLocale = resolveLocale(locale, acceptLanguage);
        CategoryView view = categoryService.createCategory(request, resolvedLocale);
        return ResponseEntity.status(201).body(view);
    }

    @PatchMapping("/{categoryId}")
    @Operation(summary = "Mettre à jour une catégorie (administrateur)")
    public ResponseEntity<CategoryView> updateCategory(
            @PathVariable UUID categoryId,
            @Valid @RequestBody AdminCategoryWriteRequest request,
            @RequestParam(required = false) String locale,
            @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        SupportedLocale resolvedLocale = resolveLocale(locale, acceptLanguage);
        CategoryView view = categoryService.updateCategory(categoryId, request, resolvedLocale);
        return ResponseEntity.ok(view);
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
