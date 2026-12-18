package com.sos.backend.resource;

import com.sos.backend.category.entity.Category;
import com.sos.backend.category.entity.CategoryTranslation;
import com.sos.backend.common.SupportedLocale;
import com.sos.backend.location.dto.CityView;
import com.sos.backend.location.dto.RegionView;
import com.sos.backend.location.entity.City;
import com.sos.backend.location.entity.Region;
import com.sos.backend.resource.dto.ResourceSummary;
import com.sos.backend.resource.entity.ContactType;
import com.sos.backend.resource.entity.FeeStatus;
import com.sos.backend.resource.entity.ModerationStatus;
import com.sos.backend.resource.entity.PublicationStatus;
import com.sos.backend.resource.entity.Resource;
import com.sos.backend.resource.entity.ResourceContact;
import com.sos.backend.resource.entity.ResourceOpeningHours;
import com.sos.backend.resource.entity.ResourceTranslation;
import com.sos.backend.resource.entity.VerificationStatus;
import com.sos.backend.resource.mapper.ResourceMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnitUtil;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ResourceMapperTest {

    private ResourceMapper mapper;
    private EntityManager entityManager;
    private PersistenceUnitUtil persistenceUnitUtil;
    private UUID sampleCityId;

    @BeforeEach
    void setUp() {
        entityManager = mock(EntityManager.class);
        EntityManagerFactory emf = mock(EntityManagerFactory.class);
        persistenceUnitUtil = mock(PersistenceUnitUtil.class);
        when(entityManager.getEntityManagerFactory()).thenReturn(emf);
        when(emf.getPersistenceUnitUtil()).thenReturn(persistenceUnitUtil);

        sampleCityId = UUID.randomUUID();
        when(persistenceUnitUtil.getIdentifier(any())).thenReturn(sampleCityId);

        mapper = new ResourceMapper(entityManager);
    }

    @Test
    @DisplayName("Maps feeStatus, translations fr-MA and ar-MA with fallback to French")
    void mapsTranslationsAndFeeStatus() {
        Resource resource = createSampleResource();
        Map<UUID, CityView> cityMap = createSampleCityMap(sampleCityId);

        // 1. fr-MA locale
        ResourceSummary summaryFr = mapper.toSummary(resource, 2.5, SupportedLocale.FR_MA, cityMap);
        assertEquals("Hôpital Avicenne", summaryFr.name());
        assertEquals("Centre hospitalier universitaire", summaryFr.description());
        assertEquals(FeeStatus.FREE, summaryFr.feeStatus());
        assertEquals(2.5, summaryFr.distanceKm());

        // 2. ar-MA locale
        ResourceSummary summaryAr = mapper.toSummary(resource, 2.5, SupportedLocale.AR_MA, cityMap);
        assertEquals("مستشفى ابن سينا", summaryAr.name());
        assertEquals("présentation ar", summaryAr.description());

        // 3. Fallback when requested locale is missing
        Resource singleLangResource = createSampleResource();
        singleLangResource.setTranslations(Set.of(
                new ResourceTranslation(singleLangResource.getId(), "fr-MA", "Hôpital Seul", "Desc", "Adr", "Acc")
        ));
        ResourceSummary summaryFallback = mapper.toSummary(singleLangResource, null, SupportedLocale.AR_MA, cityMap);
        assertEquals("Hôpital Seul", summaryFallback.name(), "Should fall back to fr-MA translation when ar-MA is absent");
    }

    @Test
    @DisplayName("Excludes private or expired contacts from public summary")
    void excludesPrivateAndExpiredContacts() {
        Resource resource = createSampleResource();
        Map<UUID, CityView> cityMap = createSampleCityMap(sampleCityId);

        Instant now = Instant.now();
        ResourceContact validPublic = new ResourceContact();
        validPublic.setId(UUID.randomUUID());
        validPublic.setResource(resource);
        validPublic.setContactType(ContactType.PHONE);
        validPublic.setValue("0537000000");
        validPublic.setPublic(true);
        validPublic.setValidUntil(now.plus(10, ChronoUnit.DAYS));

        ResourceContact privateContact = new ResourceContact();
        privateContact.setId(UUID.randomUUID());
        privateContact.setResource(resource);
        privateContact.setContactType(ContactType.EMAIL);
        privateContact.setValue("admin@hospital.ma");
        privateContact.setPublic(false); // PRIVATE

        ResourceContact expiredContact = new ResourceContact();
        expiredContact.setId(UUID.randomUUID());
        expiredContact.setResource(resource);
        expiredContact.setContactType(ContactType.PHONE);
        expiredContact.setValue("0537999999");
        expiredContact.setPublic(true);
        expiredContact.setValidUntil(now.minus(1, ChronoUnit.DAYS)); // EXPIRED

        resource.setContacts(Set.of(validPublic, privateContact, expiredContact));

        ResourceSummary summary = mapper.toSummary(resource, null, SupportedLocale.FR_MA, now, cityMap);

        assertEquals(1, summary.contacts().size(), "Only public and non-expired contacts should be mapped");
        assertEquals("0537000000", summary.contacts().get(0).value());
    }

    @Test
    @DisplayName("Handles null coordinates correctly")
    void handlesNullCoordinates() {
        Resource resource = createSampleResource();
        resource.setLatitude(null);
        resource.setLongitude(null);
        Map<UUID, CityView> cityMap = createSampleCityMap(sampleCityId);

        ResourceSummary summary = mapper.toSummary(resource, null, SupportedLocale.FR_MA, cityMap);
        assertNull(summary.coordinates(), "Coordinates must be null when latitude/longitude are null");
    }

    @Test
    @DisplayName("Serializes ResourceSummary JSON matching OpenAPI contract with 'type' field in contact")
    void serializesToJsonMatchingOpenApi() throws Exception {
        Resource resource = createSampleResource();
        Map<UUID, CityView> cityMap = createSampleCityMap(sampleCityId);

        Instant now = Instant.now();
        ResourceContact contact = new ResourceContact();
        contact.setId(UUID.randomUUID());
        contact.setResource(resource);
        contact.setContactType(ContactType.PHONE);
        contact.setValue("0537112233");
        contact.setPublic(true);
        contact.setValidUntil(now.plus(30, ChronoUnit.DAYS));
        resource.setContacts(Set.of(contact));

        ResourceSummary summary = mapper.toSummary(resource, 1.2, SupportedLocale.FR_MA, now, cityMap);

        ObjectMapper objectMapper = new ObjectMapper();
        String json = objectMapper.writeValueAsString(summary);

        assertTrue(json.contains("\"id\":\"" + resource.getId() + "\""));
        assertTrue(json.contains("\"name\":\"Hôpital Avicenne\""));
        assertTrue(json.contains("\"feeStatus\":\"FREE\""));
        assertTrue(json.contains("\"type\":\"PHONE\""), "Contact must serialize with 'type' matching OpenAPI schema");
        assertTrue(!json.contains("\"contactType\""), "Contact must not contain internal 'contactType' field");
    }

    private Map<UUID, CityView> createSampleCityMap(UUID cityId) {
        RegionView regionView = new RegionView(UUID.randomUUID(), "RABAT_SALE_KENITRA", "Rabat-Salé-Kénitra");
        CityView cityView = new CityView(cityId, "RABAT", "Rabat", regionView);
        return Map.of(cityId, cityView);
    }

    private Resource createSampleResource() {
        UUID resId = UUID.randomUUID();

        Region region = new Region();
        City city = new City();

        Category category = new Category();
        category.setId(UUID.randomUUID());
        category.setCode("HEALTH");
        category.setSortOrder((short) 10);
        category.setTranslations(Set.of(new CategoryTranslation(category.getId(), "fr-MA", "Santé", "Services de santé")));

        Resource resource = new Resource();
        resource.setId(resId);
        resource.setCity(city);
        resource.setPublicationStatus(PublicationStatus.PUBLISHED);
        resource.setModerationStatus(ModerationStatus.APPROVED);
        resource.setVerificationStatus(VerificationStatus.VERIFIED);
        resource.setFeeStatus(FeeStatus.FREE);
        resource.setLatitude(new BigDecimal("34.015000"));
        resource.setLongitude(new BigDecimal("-6.832700"));
        resource.setTimeZone("Africa/Casablanca");

        resource.setTranslations(Set.of(
                new ResourceTranslation(resId, "fr-MA", "Hôpital Avicenne", "Centre hospitalier universitaire", "Avenue Ibn Sina", "Accès RMP"),
                new ResourceTranslation(resId, "ar-MA", "مستشفى ابن سينا", "présentation ar", "شارع ابن سينا", "ملاحظات")
        ));
        resource.setCategories(Set.of(category));

        ResourceOpeningHours hours = new ResourceOpeningHours();
        hours.setId(UUID.randomUUID());
        hours.setResource(resource);
        hours.setDayOfWeek((short) 1);
        hours.setOpensAt(LocalTime.of(8, 0));
        hours.setClosesAt(LocalTime.of(18, 0));
        resource.getOpeningHours().add(hours);

        return resource;
    }
}
