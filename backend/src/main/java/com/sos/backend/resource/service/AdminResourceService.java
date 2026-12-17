package com.sos.backend.resource.service;

import com.sos.backend.category.entity.Category;
import com.sos.backend.category.repository.CategoryRepository;
import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.common.SupportedLocale;
import com.sos.backend.exception.ApiException;
import com.sos.backend.location.entity.City;
import com.sos.backend.location.repository.CityRepository;
import com.sos.backend.resource.dto.AdminResourceCreateRequest;
import com.sos.backend.resource.dto.AdminResourceUpdateRequest;
import com.sos.backend.resource.dto.OpeningHoursView;
import com.sos.backend.resource.dto.ResourceContactVerificationRequest;
import com.sos.backend.resource.dto.ResourceContactWrite;
import com.sos.backend.resource.dto.ResourceDetail;
import com.sos.backend.resource.dto.ResourceStatusChangeRequest;
import com.sos.backend.resource.dto.ResourceSummary;
import com.sos.backend.resource.dto.ResourceTranslationDto;
import com.sos.backend.resource.dto.ResourceVerificationRequest;
import com.sos.backend.resource.entity.FeeStatus;
import com.sos.backend.resource.entity.ModerationStatus;
import com.sos.backend.resource.entity.PublicationStatus;
import com.sos.backend.resource.entity.Resource;
import com.sos.backend.resource.entity.ResourceContact;
import com.sos.backend.resource.entity.ResourceOpeningHours;
import com.sos.backend.resource.entity.ResourceTranslation;
import com.sos.backend.resource.entity.VerificationStatus;
import com.sos.backend.resource.mapper.ResourceMapper;
import com.sos.backend.resource.repository.ResourceRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class AdminResourceService {

    private final ResourceRepository resourceRepository;
    private final CityRepository cityRepository;
    private final CategoryRepository categoryRepository;
    private final ResourceMapper resourceMapper;
    private final JdbcTemplate jdbcTemplate;

    public AdminResourceService(ResourceRepository resourceRepository,
                                CityRepository cityRepository,
                                CategoryRepository categoryRepository,
                                ResourceMapper resourceMapper,
                                JdbcTemplate jdbcTemplate) {
        this.resourceRepository = resourceRepository;
        this.cityRepository = cityRepository;
        this.categoryRepository = categoryRepository;
        this.resourceMapper = resourceMapper;
        this.jdbcTemplate = jdbcTemplate;
    }

    public PageResponse<ResourceSummary> findAdminResources(
            PublicationStatus publicationStatus,
            UUID cityId,
            UUID categoryId,
            Pageable pageable,
            SupportedLocale locale
    ) {
        Specification<Resource> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (publicationStatus != null) {
                predicates.add(cb.equal(root.get("publicationStatus"), publicationStatus));
            }
            if (cityId != null) {
                predicates.add(cb.equal(root.get("city").get("id"), cityId));
            }
            if (categoryId != null) {
                Join<Object, Object> catJoin = root.join("categories", JoinType.INNER);
                predicates.add(cb.equal(catJoin.get("id"), categoryId));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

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

    public ResourceDetail findAdminResourceById(UUID resourceId, SupportedLocale locale) {
        if (resourceId == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Ressource introuvable");
        }
        Resource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Ressource introuvable"));
        return resourceMapper.toDetail(resource, null, locale);
    }

    @Transactional
    public ResourceDetail createResource(AdminResourceCreateRequest request, UUID adminUserId, SupportedLocale locale) {
        City city = cityRepository.findById(request.cityId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Ville introuvable"));

        Resource resource = new Resource();
        resource.setCity(city);
        resource.setPublicationStatus(PublicationStatus.DRAFT);
        resource.setModerationStatus(ModerationStatus.PENDING);
        resource.setVerificationStatus(VerificationStatus.UNVERIFIED);
        resource.setFeeStatus(request.feeStatus() != null ? request.feeStatus() : FeeStatus.UNKNOWN);
        if (request.coordinates() != null) {
            resource.setLatitude(BigDecimal.valueOf(request.coordinates().latitude()));
            resource.setLongitude(BigDecimal.valueOf(request.coordinates().longitude()));
        }
        if (request.timeZone() != null && !request.timeZone().isBlank()) {
            resource.setTimeZone(request.timeZone());
        }
        resource.setCreatedByUserId(adminUserId);
        resource.setUpdatedByUserId(adminUserId);

        // Translations
        if (request.translations() != null) {
            for (ResourceTranslationDto trDto : request.translations()) {
                ResourceTranslation tr = new ResourceTranslation(
                        null, trDto.locale().languageTag(), trDto.name(), trDto.description(), trDto.addressText(), trDto.accessibilityNotes()
                );
                resource.getTranslations().add(tr);
            }
        }

        // Categories
        if (request.categoryIds() != null) {
            List<Category> categories = categoryRepository.findAllById(request.categoryIds());
            resource.setCategories(new HashSet<>(categories));
        }

        // Contacts
        if (request.contacts() != null) {
            for (ResourceContactWrite cDto : request.contacts()) {
                ResourceContact contact = new ResourceContact();
                contact.setResource(resource);
                contact.setContactType(cDto.type());
                contact.setValue(cDto.value());
                contact.setLabel(cDto.label());
                contact.setPublic(cDto.isPublic() != null ? cDto.isPublic() : true);
                resource.getContacts().add(contact);
            }
        }

        // Opening Hours
        if (request.openingHours() != null) {
            for (OpeningHoursView hDto : request.openingHours()) {
                ResourceOpeningHours hours = new ResourceOpeningHours();
                hours.setResource(resource);
                hours.setDayOfWeek((short) hDto.dayOfWeek());
                hours.setOpensAt(hDto.opensAt());
                hours.setClosesAt(hDto.closesAt());
                resource.getOpeningHours().add(hours);
            }
        }

        resource = resourceRepository.save(resource);
        return resourceMapper.toDetail(resource, null, locale);
    }

    @Transactional
    public ResourceDetail updateResource(UUID resourceId, AdminResourceUpdateRequest request, UUID adminUserId, SupportedLocale locale) {
        Resource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Ressource introuvable"));

        if (request.cityId() != null) {
            City city = cityRepository.findById(request.cityId())
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Ville introuvable"));
            resource.setCity(city);
        }

        if (request.coordinates() != null) {
            resource.setLatitude(BigDecimal.valueOf(request.coordinates().latitude()));
            resource.setLongitude(BigDecimal.valueOf(request.coordinates().longitude()));
        }

        if (request.timeZone() != null) {
            resource.setTimeZone(request.timeZone());
        }

        if (request.feeStatus() != null) {
            resource.setFeeStatus(request.feeStatus());
        }

        if (request.translations() != null) {
            resource.getTranslations().clear();
            for (ResourceTranslationDto trDto : request.translations()) {
                ResourceTranslation tr = new ResourceTranslation(
                        resource.getId(), trDto.locale().languageTag(), trDto.name(), trDto.description(), trDto.addressText(), trDto.accessibilityNotes()
                );
                resource.getTranslations().add(tr);
            }
        }

        if (request.categoryIds() != null) {
            List<Category> categories = categoryRepository.findAllById(request.categoryIds());
            resource.setCategories(new HashSet<>(categories));
        }

        resource.setUpdatedByUserId(adminUserId);
        resource.setUpdatedAt(Instant.now());

        resource = resourceRepository.save(resource);
        return resourceMapper.toDetail(resource, null, locale);
    }

    @Transactional
    public ResourceDetail updateResourceStatus(UUID resourceId, ResourceStatusChangeRequest request, UUID adminUserId, SupportedLocale locale) {
        Resource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Ressource introuvable"));

        PublicationStatus oldPub = resource.getPublicationStatus();
        ModerationStatus oldMod = resource.getModerationStatus();

        if (request.publicationStatus() == PublicationStatus.PUBLISHED && request.moderationStatus() != ModerationStatus.APPROVED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Une ressource ne peut être publiée que si sa modération est approuvée.");
        }

        resource.setPublicationStatus(request.publicationStatus());
        resource.setModerationStatus(request.moderationStatus());
        resource.setVerificationStatus(request.verificationStatus());
        if (request.publicationStatus() == PublicationStatus.PUBLISHED && resource.getPublishedAt() == null) {
            resource.setPublishedAt(Instant.now());
        }
        if (request.publicationStatus() == PublicationStatus.ARCHIVED && resource.getArchivedAt() == null) {
            resource.setArchivedAt(Instant.now());
        }
        resource.setUpdatedByUserId(adminUserId);
        resource.setUpdatedAt(Instant.now());

        resource = resourceRepository.save(resource);

        // Insert into resource_status_history
        jdbcTemplate.update(
                "INSERT INTO sos.resource_status_history (resource_id, from_publication_status, to_publication_status, from_moderation_status, to_moderation_status, changed_by_user_id, reason) VALUES (?, ?, ?, ?, ?, ?, ?)",
                resource.getId(), oldPub.name(), request.publicationStatus().name(), oldMod.name(), request.moderationStatus().name(), adminUserId, request.reason()
        );

        return resourceMapper.toDetail(resource, null, locale);
    }

    @Transactional
    public ResourceDetail addResourceVerification(UUID resourceId, ResourceVerificationRequest request, UUID adminUserId, SupportedLocale locale) {
        Resource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Ressource introuvable"));

        resource.setVerificationStatus(VerificationStatus.valueOf(request.outcome() == null ? "VERIFIED" : request.outcome()));
        resource.setUpdatedByUserId(adminUserId);
        resource.setUpdatedAt(Instant.now());
        resource = resourceRepository.save(resource);

        // Insert into resource_verifications (append-only)
        jdbcTemplate.update(
                "INSERT INTO sos.resource_verifications (resource_id, source_id, outcome, checked_at, valid_until, checked_by_user_id, notes) VALUES (?, ?, ?, ?, ?, ?, ?)",
                resource.getId(), request.sourceId(), request.outcome(), java.sql.Timestamp.from(request.checkedAt()), request.validUntil() != null ? java.sql.Timestamp.from(request.validUntil()) : null, adminUserId, request.notes()
        );

        return resourceMapper.toDetail(resource, null, locale);
    }

    @Transactional
    public ResourceDetail addContactVerification(UUID resourceId, UUID contactId, ResourceContactVerificationRequest request, UUID adminUserId, SupportedLocale locale) {
        Resource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Ressource introuvable"));

        ResourceContact contact = resource.getContacts().stream()
                .filter(c -> c.getId().equals(contactId))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Contact introuvable pour cette ressource"));

        contact.setVerificationStatus(VerificationStatus.valueOf(request.outcome() == null ? "VERIFIED" : request.outcome()));
        contact.setVerifiedAt(request.checkedAt());
        contact.setValidUntil(request.validUntil());
        resourceRepository.save(resource);

        // Insert into resource_contact_verifications (append-only)
        jdbcTemplate.update(
                "INSERT INTO sos.resource_contact_verifications (resource_contact_id, source_id, outcome, checked_at, valid_until, checked_by_user_id, notes) VALUES (?, ?, ?, ?, ?, ?, ?)",
                contact.getId(), request.sourceId(), request.outcome(), java.sql.Timestamp.from(request.checkedAt()), request.validUntil() != null ? java.sql.Timestamp.from(request.validUntil()) : null, adminUserId, request.notes()
        );

        return resourceMapper.toDetail(resource, null, locale);
    }
}
