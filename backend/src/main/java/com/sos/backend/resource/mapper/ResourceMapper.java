package com.sos.backend.resource.mapper;

import com.sos.backend.category.dto.CategoryView;
import com.sos.backend.category.entity.Category;
import com.sos.backend.category.entity.CategoryTranslation;
import com.sos.backend.common.SupportedLocale;
import com.sos.backend.location.dto.CityView;
import com.sos.backend.location.dto.Coordinates;
import com.sos.backend.location.dto.RegionView;
import com.sos.backend.location.entity.City;
import com.sos.backend.resource.dto.OpeningHoursView;
import com.sos.backend.resource.dto.OpeningIntervalView;
import com.sos.backend.resource.dto.ResourceContactView;
import com.sos.backend.resource.dto.ResourceDetail;
import com.sos.backend.resource.dto.ResourceSummary;
import com.sos.backend.resource.dto.ScheduleExceptionView;
import com.sos.backend.resource.entity.Resource;
import com.sos.backend.resource.entity.ResourceContact;
import com.sos.backend.resource.entity.ResourceOpeningHours;
import com.sos.backend.resource.entity.ResourceScheduleExceptionDay;
import com.sos.backend.resource.entity.ResourceTranslation;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
public class ResourceMapper {

    private final EntityManager entityManager;

    public ResourceMapper(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    private UUID getCityId(City city) {
        if (city == null) return null;
        Object id = entityManager.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(city);
        return id instanceof UUID ? (UUID) id : null;
    }

    public ResourceSummary toSummary(Resource resource, Double distanceKm, SupportedLocale locale) {
        return toSummary(resource, distanceKm, locale, Instant.now(), Collections.emptyMap());
    }

    public ResourceSummary toSummary(Resource resource, Double distanceKm, SupportedLocale locale, Map<UUID, CityView> cityViewMap) {
        return toSummary(resource, distanceKm, locale, Instant.now(), cityViewMap);
    }

    public ResourceSummary toSummary(Resource resource, Double distanceKm, SupportedLocale locale, Instant now, Map<UUID, CityView> cityViewMap) {
        if (resource == null) return null;

        String langTag = locale != null ? locale.languageTag() : SupportedLocale.FR_MA.languageTag();
        ResourceTranslation tr = selectTranslation(resource.getTranslations(), langTag);

        String name = tr != null ? tr.getName() : "";
        String description = tr != null ? tr.getDescription() : null;

        List<CategoryView> categories = mapCategories(resource.getCategories(), langTag);
        UUID cityId = getCityId(resource.getCity());
        CityView cityView = (cityViewMap != null && cityId != null) ? cityViewMap.get(cityId) : null;
        RegionView regionView = cityView != null ? cityView.region() : null;
        Coordinates coords = mapCoordinates(resource);
        List<ResourceContactView> contacts = mapContacts(resource.getContacts(), now);
        List<OpeningHoursView> openingHours = mapOpeningHours(resource.getOpeningHours());

        return new ResourceSummary(
                resource.getId(),
                name,
                description,
                categories,
                cityView,
                regionView,
                coords,
                distanceKm,
                resource.getPublicationStatus(),
                resource.getVerificationStatus(),
                resource.getFeeStatus(),
                contacts,
                openingHours,
                resource.getUpdatedAt()
        );
    }

    public ResourceDetail toDetail(Resource resource, Double distanceKm, SupportedLocale locale) {
        return toDetail(resource, distanceKm, locale, Instant.now(), Collections.emptyMap());
    }

    public ResourceDetail toDetail(Resource resource, Double distanceKm, SupportedLocale locale, Map<UUID, CityView> cityViewMap) {
        return toDetail(resource, distanceKm, locale, Instant.now(), cityViewMap);
    }

    public ResourceDetail toDetail(Resource resource, Double distanceKm, SupportedLocale locale, Instant now, Map<UUID, CityView> cityViewMap) {
        if (resource == null) return null;

        String langTag = locale != null ? locale.languageTag() : SupportedLocale.FR_MA.languageTag();
        ResourceTranslation tr = selectTranslation(resource.getTranslations(), langTag);

        String name = tr != null ? tr.getName() : "";
        String description = tr != null ? tr.getDescription() : null;
        String addressText = tr != null ? tr.getAddressText() : null;
        String accessibilityNotes = tr != null ? tr.getAccessibilityNotes() : null;

        List<CategoryView> categories = mapCategories(resource.getCategories(), langTag);
        UUID cityId = getCityId(resource.getCity());
        CityView cityView = (cityViewMap != null && cityId != null) ? cityViewMap.get(cityId) : null;
        RegionView regionView = cityView != null ? cityView.region() : null;
        Coordinates coords = mapCoordinates(resource);
        List<ResourceContactView> contacts = mapContacts(resource.getContacts(), now);
        List<OpeningHoursView> openingHours = mapOpeningHours(resource.getOpeningHours());
        List<ScheduleExceptionView> exceptions = mapScheduleExceptions(resource.getExceptionDays());

        return new ResourceDetail(
                resource.getId(),
                name,
                description,
                addressText,
                accessibilityNotes,
                resource.getTimeZone(),
                categories,
                cityView,
                regionView,
                coords,
                distanceKm,
                resource.getPublicationStatus(),
                resource.getVerificationStatus(),
                resource.getFeeStatus(),
                contacts,
                openingHours,
                exceptions,
                resource.getUpdatedAt()
        );
    }

    private ResourceTranslation selectTranslation(Set<ResourceTranslation> translations, String langTag) {
        if (translations == null || translations.isEmpty()) return null;
        return translations.stream()
                .filter(t -> t.getLocale().equalsIgnoreCase(langTag))
                .findFirst()
                .orElseGet(() -> translations.stream()
                        .filter(t -> t.getLocale().equalsIgnoreCase(SupportedLocale.FR_MA.languageTag()))
                        .findFirst()
                        .orElseGet(() -> translations.iterator().next()));
    }

    public List<CategoryView> mapCategories(Set<Category> categories, String langTag) {
        if (categories == null || categories.isEmpty()) return Collections.emptyList();
        return categories.stream()
                .filter(Category::isActive)
                .map(cat -> {
                    CategoryTranslation tr = selectCategoryTranslation(cat.getTranslations(), langTag);
                    String name = tr != null ? tr.getName() : cat.getCode();
                    String desc = tr != null ? tr.getDescription() : null;
                    return new CategoryView(cat.getId(), cat.getCode(), cat.getParentId(), name, desc, cat.getSortOrder());
                })
                .sorted(Comparator.comparingInt(CategoryView::sortOrder))
                .toList();
    }

    private CategoryTranslation selectCategoryTranslation(Set<CategoryTranslation> translations, String langTag) {
        if (translations == null || translations.isEmpty()) return null;
        return translations.stream()
                .filter(t -> t.getLocale().equalsIgnoreCase(langTag))
                .findFirst()
                .orElseGet(() -> translations.stream()
                        .filter(t -> t.getLocale().equalsIgnoreCase(SupportedLocale.FR_MA.languageTag()))
                        .findFirst()
                        .orElseGet(() -> translations.iterator().next()));
    }

    private Coordinates mapCoordinates(Resource resource) {
        if (resource.getLatitude() != null && resource.getLongitude() != null) {
            return new Coordinates(resource.getLatitude().doubleValue(), resource.getLongitude().doubleValue());
        }
        return null;
    }

    public List<ResourceContactView> mapContacts(Set<ResourceContact> contacts, Instant now) {
        if (contacts == null || contacts.isEmpty()) return Collections.emptyList();
        return contacts.stream()
                .filter(ResourceContact::isPublic)
                .filter(c -> c.getValidUntil() == null || c.getValidUntil().isAfter(now))
                .map(c -> new ResourceContactView(
                        c.getContactType(),
                        c.getValue(),
                        c.getLabel(),
                        c.getVerificationStatus(),
                        c.getVerifiedAt(),
                        c.getValidUntil()
                ))
                .toList();
    }

    public List<OpeningHoursView> mapOpeningHours(Set<ResourceOpeningHours> openingHours) {
        if (openingHours == null || openingHours.isEmpty()) return Collections.emptyList();
        return openingHours.stream()
                .map(h -> new OpeningHoursView(h.getDayOfWeek(), h.getOpensAt(), h.getClosesAt()))
                .sorted(Comparator.comparingInt(OpeningHoursView::dayOfWeek).thenComparing(OpeningHoursView::opensAt))
                .toList();
    }

    public List<ScheduleExceptionView> mapScheduleExceptions(Set<ResourceScheduleExceptionDay> days) {
        if (days == null || days.isEmpty()) return Collections.emptyList();
        return days.stream()
                .map(day -> {
                    List<OpeningIntervalView> intervals = day.getIntervals() != null ? day.getIntervals().stream()
                            .map(i -> new OpeningIntervalView(i.getOpensAt(), i.getClosesAt()))
                            .sorted(Comparator.comparing(OpeningIntervalView::opensAt))
                            .toList() : Collections.emptyList();
                    return new ScheduleExceptionView(day.getExceptionDate(), day.isClosedAllDay(), day.getNote(), intervals);
                })
                .sorted(Comparator.comparing(ScheduleExceptionView::exceptionDate))
                .toList();
    }
}
