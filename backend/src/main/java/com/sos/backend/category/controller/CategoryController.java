package com.sos.backend.category.controller;

import com.sos.backend.category.dto.CategoryView;
import com.sos.backend.category.service.CategoryService;
import com.sos.backend.common.PageResponse;
import com.sos.backend.common.SupportedLocale;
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
@RequestMapping("/api/v1/categories")
@Tag(name = "Categories", description = "Endpoints publics de consultation des catégories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    @Operation(summary = "Lister les catégories actives")
    public ResponseEntity<PageResponse<CategoryView>> listCategories(
            @RequestParam(required = false) UUID parentId,
            @RequestParam(required = false) String locale,
            @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage,
            @PageableDefault(size = 20, sort = "sortOrder") Pageable pageable
    ) {
        SupportedLocale resolvedLocale = resolveLocale(locale, acceptLanguage);
        PageResponse<CategoryView> response = categoryService.findCategories(parentId, pageable, resolvedLocale);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{categoryId}")
    @Operation(summary = "Consulter le détail d'une catégorie par UUID")
    public ResponseEntity<CategoryView> getCategory(
            @PathVariable UUID categoryId,
            @RequestParam(required = false) String locale,
            @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        SupportedLocale resolvedLocale = resolveLocale(locale, acceptLanguage);
        CategoryView view = categoryService.findCategoryById(categoryId, resolvedLocale);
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
