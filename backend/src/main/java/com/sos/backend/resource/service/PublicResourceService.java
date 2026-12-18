package com.sos.backend.resource.service;

import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.common.SupportedLocale;
import com.sos.backend.location.dto.CityView;
import com.sos.backend.location.entity.City;
import com.sos.backend.location.entity.Region;
import com.sos.backend.location.service.LocationService;
import com.sos.backend.resource.dto.ResourceDetail;
import com.sos.backend.resource.dto.ResourceSearchQuery;
import com.sos.backend.resource.dto.ResourceSummary;
import com.sos.backend.resource.entity.ModerationStatus;
import com.sos.backend.resource.entity.PublicationStatus;
import com.sos.backend.resource.entity.Resource;
import com.sos.backend.resource.mapper.ResourceMapper;
import com.sos.backend.resource.repository.ResourceRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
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
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class PublicResourceService {

    private final ResourceRepository resourceRepository;
    private final LocationService locationService;
    private final ResourceMapper resourceMapper;
    private final EntityManager entityManager;

    public PublicResourceService(ResourceRepository resourceRepository,
                                 LocationService locationService,
                                 ResourceMapper resourceMapper,
                                 EntityManager entityManager) {
        this.resourceRepository = resourceRepository;
        this.locationService = locationService;
        this.resourceMapper = resourceMapper;
        this.entityManager = entityManager;
    }

    private UUID getCityId(City city) {
        if (city == null) return null;
        Object id = entityManager.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(city);
        return id instanceof UUID ? (UUID) id : null;
    }

    /**
     * Reusable public visibility and geographic active state specification for JPA queries.
     * Excludes unpublished, unapproved, archived resources, as well as those in inactive cities or regions.
     */
    public static Specification<Resource> publicVisibilitySpec() {
        return (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("publicationStatus"), PublicationStatus.PUBLISHED));
            predicates.add(cb.equal(root.get("moderationStatus"), ModerationStatus.APPROVED));
            predicates.add(cb.isNull(root.get("archivedAt")));

            Join<Resource, City> cityJoin = root.join("city", JoinType.INNER);
            predicates.add(cb.equal(cityJoin.get("active"), true));

            Subquery<UUID> inactiveRegionSubquery = criteriaQuery.subquery(UUID.class);
            Root<Region> regionRoot = inactiveRegionSubquery.from(Region.class);
            inactiveRegionSubquery.select(regionRoot.get("id"))
                .where(cb.and(
                    cb.equal(regionRoot.get("id"), cityJoin.get("regionId")),
                    cb.equal(regionRoot.get("active"), false)
                ));
            predicates.add(cb.not(cb.exists(inactiveRegionSubquery)));

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    public Optional<ResourceDetail> findPublicResourceById(UUID id, SupportedLocale locale) {
        if (id == null) return Optional.empty();
        String langTag = locale != null ? locale.languageTag() : SupportedLocale.FR_MA.languageTag();
        Specification<Resource> spec = Specification.where(publicVisibilitySpec())
                .and((root, query, cb) -> cb.equal(root.get("id"), id));
        return resourceRepository.findOne(spec)
                .map(r -> {
                    UUID cityId = getCityId(r.getCity());
                    Map<UUID, CityView> cityMap = cityId != null ?
                            locationService.findPublicCitiesByIds(Set.of(cityId), langTag) : Map.of();
                    return resourceMapper.toDetail(r, null, locale, cityMap);
                });
    }

    public List<ResourceSummary> findPublicResourcesByIds(Collection<UUID> ids, SupportedLocale locale) {
        if (ids == null || ids.isEmpty()) return Collections.emptyList();
        String langTag = locale != null ? locale.languageTag() : SupportedLocale.FR_MA.languageTag();
        Specification<Resource> spec = Specification.where(publicVisibilitySpec())
                .and((root, query, cb) -> root.get("id").in(ids));
        List<Resource> publicResources = resourceRepository.findAll(spec);
        Set<UUID> cityIds = publicResources.stream()
                .map(r -> getCityId(r.getCity()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, CityView> cityMap = locationService.findPublicCitiesByIds(cityIds, langTag);

        return publicResources.stream()
                .map(r -> resourceMapper.toSummary(r, null, locale, cityMap))
                .toList();
    }

    public PageResponse<ResourceSummary> findPublicResources(ResourceSearchQuery query, Pageable pageable, SupportedLocale locale) {
        String langTag = locale != null ? locale.languageTag() : SupportedLocale.FR_MA.languageTag();
        Specification<Resource> spec = createPublicResourceSpecification(query, locale);
        Page<Resource> page = resourceRepository.findAll(spec, pageable);

        Set<UUID> cityIds = page.getContent().stream()
                .map(r -> getCityId(r.getCity()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, CityView> cityMap = locationService.findPublicCitiesByIds(cityIds, langTag);

        List<ResourceSummary> content = page.getContent().stream()
                .map(r -> resourceMapper.toSummary(r, null, locale, cityMap))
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

    public List<ResourceSummary> mapToResourceSummaries(List<Resource> resources, Map<UUID, Double> distances, SupportedLocale locale) {
        if (resources == null || resources.isEmpty()) return Collections.emptyList();
        String langTag = locale != null ? locale.languageTag() : SupportedLocale.FR_MA.languageTag();

        Set<UUID> cityIds = resources.stream()
                .map(r -> getCityId(r.getCity()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, CityView> cityMap = locationService.findPublicCitiesByIds(cityIds, langTag);

        return resources.stream()
                .map(r -> {
                    Double dist = distances != null ? distances.get(r.getId()) : null;
                    return resourceMapper.toSummary(r, dist, locale, cityMap);
                })
                .toList();
    }

    private Specification<Resource> createPublicResourceSpecification(ResourceSearchQuery searchQuery, SupportedLocale locale) {
        return (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Mandatory Public Visibility Rules (includes active city and region check)
            predicates.add(publicVisibilitySpec().toPredicate(root, criteriaQuery, cb));

            Join<Resource, City> cityJoin = (Join<Resource, City>) root.getJoins().stream()
                    .filter(j -> j.getAttribute().getName().equals("city"))
                    .findFirst()
                    .orElseGet(() -> root.join("city", JoinType.INNER));

            if (searchQuery == null) {
                return cb.and(predicates.toArray(new Predicate[0]));
            }

            // 3. FeeStatus Filter (Exact match)
            if (searchQuery.feeStatus() != null) {
                predicates.add(cb.equal(root.get("feeStatus"), searchQuery.feeStatus()));
            }

            // 4. Verified Filter
            if (searchQuery.verified() != null) {
                if (searchQuery.verified()) {
                    predicates.add(cb.equal(root.get("verificationStatus"), com.sos.backend.resource.entity.VerificationStatus.VERIFIED));
                } else {
                    predicates.add(cb.notEqual(root.get("verificationStatus"), com.sos.backend.resource.entity.VerificationStatus.VERIFIED));
                }
            }

            // 5. Category Filter
            if (searchQuery.categoryId() != null) {
                Join<Object, Object> categoriesJoin = root.join("categories", JoinType.INNER);
                predicates.add(cb.equal(categoriesJoin.get("id"), searchQuery.categoryId()));
            }

            // 6. City Filter
            if (searchQuery.cityId() != null) {
                predicates.add(cb.equal(cityJoin.get("id"), searchQuery.cityId()));
            }

            // 7. Region Filter
            if (searchQuery.regionId() != null) {
                predicates.add(cb.equal(cityJoin.get("regionId"), searchQuery.regionId()));
            }

            // 8. Text Search (q)
            if (searchQuery.q() != null && !searchQuery.q().isBlank()) {
                String searchPattern = "%" + searchQuery.q().trim().toLowerCase() + "%";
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
