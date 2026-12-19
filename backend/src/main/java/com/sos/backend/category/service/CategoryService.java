package com.sos.backend.category.service;

import com.sos.backend.category.dto.AdminCategoryWriteRequest;
import com.sos.backend.category.dto.CategoryTranslationDto;
import com.sos.backend.category.dto.CategoryView;
import com.sos.backend.category.entity.Category;
import com.sos.backend.category.entity.CategoryTranslation;
import com.sos.backend.category.repository.CategoryRepository;
import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.common.SupportedLocale;
import com.sos.backend.exception.ApiException;
import com.sos.backend.resource.mapper.ResourceMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ResourceMapper resourceMapper;

    public CategoryService(CategoryRepository categoryRepository, ResourceMapper resourceMapper) {
        this.categoryRepository = categoryRepository;
        this.resourceMapper = resourceMapper;
    }

    public PageResponse<CategoryView> findCategories(UUID parentId, Pageable pageable, SupportedLocale locale) {
        String langTag = locale != null ? locale.languageTag() : SupportedLocale.FR_MA.languageTag();
        Page<Category> page;
        if (parentId != null) {
            page = categoryRepository.findByParentIdAndIsActiveTrue(parentId, pageable);
        } else {
            page = categoryRepository.findByIsActiveTrue(pageable);
        }

        List<CategoryView> content = resourceMapper.mapCategories(Set.copyOf(page.getContent()), langTag);

        PageMetadata metadata = new PageMetadata(
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.hasNext()
        );

        return new PageResponse<>(content, metadata);
    }

    public PageResponse<CategoryView> findAllAdminCategories(Pageable pageable, SupportedLocale locale) {
        String langTag = locale != null ? locale.languageTag() : SupportedLocale.FR_MA.languageTag();
        Page<Category> page = categoryRepository.findAll(pageable);

        List<CategoryView> content = page.getContent().stream()
                .map(cat -> {
                    List<CategoryView> views = resourceMapper.mapCategories(Set.of(cat), langTag);
                    return views.isEmpty() ? new CategoryView(cat.getId(), cat.getCode(), cat.getParentId(), cat.getCode(), null, cat.getSortOrder()) : views.get(0);
                })
                .toList();

        PageMetadata metadata = new PageMetadata(
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.hasNext()
        );

        return new PageResponse<>(content, metadata);
    }

    public CategoryView findCategoryById(UUID id, SupportedLocale locale) {
        if (id == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Catégorie introuvable");
        }
        Category category = categoryRepository.findById(id)
                .filter(Category::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Catégorie introuvable ou inactive"));

        String langTag = locale != null ? locale.languageTag() : SupportedLocale.FR_MA.languageTag();
        List<CategoryView> views = resourceMapper.mapCategories(Set.of(category), langTag);
        if (views.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Catégorie introuvable");
        }
        return views.get(0);
    }

    @Transactional
    public CategoryView createCategory(AdminCategoryWriteRequest request, SupportedLocale locale) {
        if (categoryRepository.findByCode(request.code()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Une catégorie avec ce code existe déjà");
        }

        Category category = new Category();
        category.setCode(request.code());
        category.setParentId(request.parentId());
        category.setSortOrder(request.sortOrder() != null ? request.sortOrder() : 0);
        category.setActive(request.isActive() != null ? request.isActive() : true);
        category.setCreatedAt(Instant.now());
        category.setUpdatedAt(Instant.now());

        if (request.translations() == null || request.translations().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Traduction obligatoire.");
        }
        category = categoryRepository.save(category);
        Set<CategoryTranslation> translations = category.getTranslations();
        for (CategoryTranslationDto dto : request.translations()) {
            translations.add(new CategoryTranslation(category.getId(), dto.locale().languageTag(), dto.name(), dto.description()));
        }


        category = categoryRepository.save(category);
        String langTag = locale != null ? locale.languageTag() : SupportedLocale.FR_MA.languageTag();
        List<CategoryView> views = resourceMapper.mapCategories(Set.of(category), langTag);
        return views.isEmpty() ? new CategoryView(category.getId(), category.getCode(), category.getParentId(), category.getCode(), null, category.getSortOrder()) : views.get(0);
    }

    @Transactional
    public CategoryView updateCategory(UUID categoryId, AdminCategoryWriteRequest request, SupportedLocale locale) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Catégorie introuvable"));

        if (request.code() != null && !request.code().isBlank()) {
            categoryRepository.findByCode(request.code())
                    .filter(c -> !c.getId().equals(categoryId))
                    .ifPresent(c -> {
                        throw new ApiException(HttpStatus.CONFLICT, "Une catégorie avec ce code existe déjà");
                    });
            category.setCode(request.code());
        }

        if (request.parentId() != null) {
            if (request.parentId().equals(categoryId)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Une catégorie ne peut pas être sa propre parente");
            }
            category.setParentId(request.parentId());
        }

        if (request.sortOrder() != null) {
            category.setSortOrder(request.sortOrder());
        }

        if (request.isActive() != null) {
            category.setActive(request.isActive());
        }

        if (request.translations() != null && !request.translations().isEmpty()) {
            category.getTranslations().clear();
            for (CategoryTranslationDto dto : request.translations()) {
                category.getTranslations().add(new CategoryTranslation(category.getId(), dto.locale().languageTag(), dto.name(), dto.description()));
            }
        }

        category.setUpdatedAt(Instant.now());
        category = categoryRepository.save(category);

        String langTag = locale != null ? locale.languageTag() : SupportedLocale.FR_MA.languageTag();
        List<CategoryView> views = resourceMapper.mapCategories(Set.of(category), langTag);
        return views.isEmpty() ? new CategoryView(category.getId(), category.getCode(), category.getParentId(), category.getCode(), null, category.getSortOrder()) : views.get(0);
    }
}
