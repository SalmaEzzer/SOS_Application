package com.sos.backend.resource.service;

import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.common.SupportedLocale;
import com.sos.backend.resource.dto.ResourceDetail;
import com.sos.backend.resource.dto.ResourceSearchQuery;
import com.sos.backend.resource.dto.ResourceSummary;
import com.sos.backend.resource.entity.ModerationStatus;
import com.sos.backend.resource.entity.PublicationStatus;
import com.sos.backend.resource.entity.Resource;
import com.sos.backend.resource.mapper.ResourceMapper;
import com.sos.backend.resource.repository.ResourceRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class PublicResourceService {

    private final ResourceRepository resourceRepository;
    private final ResourceMapper resourceMapper;

    public PublicResourceService(ResourceRepository resourceRepository, ResourceMapper resourceMapper) {
        this.resourceRepository = resourceRepository;
        this.resourceMapper = resourceMapper;
    }

    /**
     * Consult a single public resource by UUID.
     * Returns Optional.empty() if non-existent, DRAFT, SUSPENDED, or ARCHIVED.
     */
    public Optional<ResourceDetail> findPublicResourceById(UUID id, SupportedLocale locale) {
        if (id == null) return Optional.empty();
        return resourceRepository.findPublicById(id, PublicationStatus.PUBLISHED, ModerationStatus.APPROVED)
                .map(r -> resourceMapper.toDetail(r, null, locale));
    }

    /**
     * Select public resources by a list of UUIDs (used by Favorites module - Member 1).
     * Automatically filters out any non-public, draft, suspended, or archived resources.
     */
    public List<ResourceSummary> findPublicResourcesByIds(Collection<UUID> ids, SupportedLocale locale) {
        if (ids == null || ids.isEmpty()) return Collections.emptyList();
        List<Resource> publicResources = resourceRepository.findPublicByIdIn(
                ids, PublicationStatus.PUBLISHED, ModerationStatus.APPROVED
        );
        return publicResources.stream()
                .map(r -> resourceMapper.toSummary(r, null, locale))
                .toList();
    }

    /**
     * Paginated search for public resources.
     */
    public PageResponse<ResourceSummary> findPublicResources(ResourceSearchQuery query, Pageable pageable, SupportedLocale locale) {
        Specification<Resource> spec = createPublicResourceSpecification(query, locale);
        Page<Resource> page = resourceRepository.findAll(spec, pageable);

        List<ResourceSummary> content = page.getContent().stream()
                .map(r -> resourceMapper.toSummary(r, null, locale))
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

    /**
     * Helper for Nearby/Map module (Member 3 - Soufiane) to map entities with calculated distances.
     */
    public List<ResourceSummary> mapToResourceSummaries(List<Resource> resources, Map<UUID, Double> distances, SupportedLocale locale) {
        if (resources == null || resources.isEmpty()) return Collections.emptyList();
        return resources.stream()
                .filter(r -> r.getPublicationStatus() == PublicationStatus.PUBLISHED
                        && r.getModerationStatus() == ModerationStatus.APPROVED
                        && r.getArchivedAt() == null)
                .map(r -> {
                    Double dist = distances != null ? distances.get(r.getId()) : null;
                    return resourceMapper.toSummary(r, dist, locale);
                })
                .toList();
    }

    private Specification<Resource> createPublicResourceSpecification(ResourceSearchQuery query, SupportedLocale locale) {
        return (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Mandatory Public Visibility Rules
            predicates.add(cb.equal(root.get("publicationStatus"), PublicationStatus.PUBLISHED));
            predicates.add(cb.equal(root.get("moderationStatus"), ModerationStatus.APPROVED));
            predicates.add(cb.isNull(root.get("archivedAt")));

            if (query == null) {
                return cb.and(predicates.toArray(new Predicate[0]));
            }

            // 2. FeeStatus Filter (Exact match)
            if (query.feeStatus() != null) {
                predicates.add(cb.equal(root.get("feeStatus"), query.feeStatus()));
            }

            // 3. Category Filter
            if (query.categoryId() != null) {
                Join<Object, Object> categoriesJoin = root.join("categories", JoinType.INNER);
                predicates.add(cb.equal(categoriesJoin.get("id"), query.categoryId()));
            }

            // 4. City Filter
            if (query.cityId() != null) {
                predicates.add(cb.equal(root.get("city").get("id"), query.cityId()));
            }

            // 5. Region Filter
            if (query.regionId() != null) {
                predicates.add(cb.equal(root.get("city").get("region").get("id"), query.regionId()));
            }

            // 6. Text Search (q)
            if (query.q() != null && !query.q().isBlank()) {
                String searchPattern = "%" + query.q().trim().toLowerCase() + "%";
                Join<Object, Object> translationsJoin = root.join("translations", JoinType.LEFT);
                Predicate nameLike = cb.like(cb.lower(translationsJoin.get("name")), searchPattern);
                Predicate descLike = cb.like(cb.lower(translationsJoin.get("description")), searchPattern);
                predicates.add(cb.or(nameLike, descLike));
                criteriaQuery.distinct(true);
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
