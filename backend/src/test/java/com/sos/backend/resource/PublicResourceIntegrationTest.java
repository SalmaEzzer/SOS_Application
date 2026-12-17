package com.sos.backend.resource;

import com.sos.backend.category.entity.Category;
import com.sos.backend.category.repository.CategoryRepository;
import com.sos.backend.common.PageResponse;
import com.sos.backend.common.SupportedLocale;
import com.sos.backend.location.entity.City;
import com.sos.backend.location.entity.Region;
import com.sos.backend.location.repository.CityRepository;
import com.sos.backend.location.repository.RegionRepository;
import com.sos.backend.resource.dto.ResourceDetail;
import com.sos.backend.resource.dto.ResourceSearchQuery;
import com.sos.backend.resource.dto.ResourceSummary;
import com.sos.backend.resource.entity.FeeStatus;
import com.sos.backend.resource.entity.ModerationStatus;
import com.sos.backend.resource.entity.PublicationStatus;
import com.sos.backend.resource.entity.Resource;
import com.sos.backend.resource.entity.ResourceTranslation;
import com.sos.backend.resource.entity.VerificationStatus;
import com.sos.backend.resource.repository.ResourceRepository;
import com.sos.backend.resource.service.PublicResourceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration test for public resource visibility and search against PostgreSQL.
 * Run against a disposable PostgreSQL container with -Dsos.integration=true.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "spring.datasource.url=jdbc:postgresql://localhost:55432/sos_auth_test",
                "spring.datasource.username=sos_test",
                "spring.datasource.password=auth-test-only",
                "spring.flyway.baseline-on-migrate=true",
                "sos.security.jwt.secret=XyZ1234567890123456789012345678901234567890="
        })
@EnabledIfSystemProperty(named = "sos.integration", matches = "true")
@Transactional
class PublicResourceIntegrationTest {

    @Autowired
    private PublicResourceService publicResourceService;

    @Autowired
    private ResourceRepository resourceRepository;

    @Autowired
    private RegionRepository regionRepository;

    @Autowired
    private CityRepository cityRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    private City testCity;
    private Category testCategory;
    private Resource publishedApprovedResource;
    private Resource draftResource;
    private Resource suspendedResource;
    private Resource archivedResource;
    private Resource verifiedUnpublishedResource;

    @BeforeEach
    void setUpData() {
        resourceRepository.deleteAll();

        Region region = new Region();
        region.setCode("REG_TEST_" + UUID.randomUUID().toString().substring(0, 8));
        region = regionRepository.save(region);

        City city = new City();
        city.setRegion(region);
        city.setCode("CITY_TEST_" + UUID.randomUUID().toString().substring(0, 8));
        testCity = cityRepository.save(city);

        Category category = new Category();
        category.setCode("CAT_TEST_" + UUID.randomUUID().toString().substring(0, 8));
        testCategory = categoryRepository.save(category);

        // 1. Published & Approved Resource
        publishedApprovedResource = createResource(PublicationStatus.PUBLISHED, ModerationStatus.APPROVED, VerificationStatus.VERIFIED, FeeStatus.FREE);

        // 2. Draft Resource
        draftResource = createResource(PublicationStatus.DRAFT, ModerationStatus.PENDING, VerificationStatus.UNVERIFIED, FeeStatus.FREE);

        // 3. Suspended Resource
        suspendedResource = createResource(PublicationStatus.SUSPENDED, ModerationStatus.APPROVED, VerificationStatus.VERIFIED, FeeStatus.PAID);

        // 4. Archived Resource
        archivedResource = createResource(PublicationStatus.ARCHIVED, ModerationStatus.APPROVED, VerificationStatus.VERIFIED, FeeStatus.PARTIALLY_FREE);

        // 5. Verified but Unpublished (Draft) Resource
        verifiedUnpublishedResource = createResource(PublicationStatus.DRAFT, ModerationStatus.PENDING, VerificationStatus.VERIFIED, FeeStatus.UNKNOWN);
    }

    private Resource createResource(PublicationStatus pub, ModerationStatus mod, VerificationStatus ver, FeeStatus fee) {
        Resource r = new Resource();
        r.setCity(testCity);
        r.setPublicationStatus(pub);
        r.setModerationStatus(mod);
        r.setVerificationStatus(ver);
        r.setFeeStatus(fee);
        r.setLatitude(new BigDecimal("34.010000"));
        r.setLongitude(new BigDecimal("-6.830000"));
        if (pub == PublicationStatus.PUBLISHED) {
            r.setPublishedAt(Instant.now());
        }
        if (pub == PublicationStatus.ARCHIVED) {
            r.setPublishedAt(Instant.now());
            r.setArchivedAt(Instant.now());
        }
        r.getCategories().add(testCategory);

        r = resourceRepository.save(r);

        ResourceTranslation trFr = new ResourceTranslation(r.getId(), "fr-MA", "Ressource " + pub, "Description", "Adresse", "Notes");
        r.getTranslations().add(trFr);

        return resourceRepository.save(r);
    }

    @Test
    @DisplayName("Only published & approved resources are visible publicly")
    void publicVisibilityRules() {
        // 1. Published resource is visible
        Optional<ResourceDetail> visible = publicResourceService.findPublicResourceById(publishedApprovedResource.getId(), SupportedLocale.FR_MA);
        assertTrue(visible.isPresent(), "PUBLISHED & APPROVED resource must be visible");

        // 2. Draft is invisible
        Optional<ResourceDetail> draft = publicResourceService.findPublicResourceById(draftResource.getId(), SupportedLocale.FR_MA);
        assertFalse(draft.isPresent(), "DRAFT resource must be invisible");

        // 3. Suspended is invisible
        Optional<ResourceDetail> suspended = publicResourceService.findPublicResourceById(suspendedResource.getId(), SupportedLocale.FR_MA);
        assertFalse(suspended.isPresent(), "SUSPENDED resource must be invisible");

        // 4. Archived is invisible
        Optional<ResourceDetail> archived = publicResourceService.findPublicResourceById(archivedResource.getId(), SupportedLocale.FR_MA);
        assertFalse(archived.isPresent(), "ARCHIVED resource must be invisible");

        // 5. Verified but unpublished is invisible
        Optional<ResourceDetail> verUnpub = publicResourceService.findPublicResourceById(verifiedUnpublishedResource.getId(), SupportedLocale.FR_MA);
        assertFalse(verUnpub.isPresent(), "VERIFIED but DRAFT resource must be invisible");

        // 6. Absent UUID returns empty
        Optional<ResourceDetail> absent = publicResourceService.findPublicResourceById(UUID.randomUUID(), SupportedLocale.FR_MA);
        assertFalse(absent.isPresent(), "Absent UUID must return Optional.empty()");
    }

    @Test
    @DisplayName("Batch selection by IDs filters out non-public resources (For Favorites module - Member 1)")
    void findPublicResourcesByIdsFiltersNonPublic() {
        List<UUID> requestedIds = List.of(
                publishedApprovedResource.getId(),
                draftResource.getId(),
                suspendedResource.getId(),
                archivedResource.getId(),
                UUID.randomUUID()
        );

        List<ResourceSummary> results = publicResourceService.findPublicResourcesByIds(requestedIds, SupportedLocale.FR_MA);

        assertEquals(1, results.size(), "Must only return published & approved resources");
        assertEquals(publishedApprovedResource.getId(), results.get(0).id());
    }

    @Test
    @DisplayName("Search query filters by feeStatus exact match")
    void searchFiltersByFeeStatus() {
        ResourceSearchQuery queryFree = new ResourceSearchQuery(null, null, null, null, null, FeeStatus.FREE, null, null, null, null);
        PageResponse<ResourceSummary> resFree = publicResourceService.findPublicResources(queryFree, PageRequest.of(0, 10), SupportedLocale.FR_MA);

        assertEquals(1, resFree.content().size());
        assertEquals(publishedApprovedResource.getId(), resFree.content().get(0).id());
        assertEquals(FeeStatus.FREE, resFree.content().get(0).feeStatus());

        ResourceSearchQuery queryPaid = new ResourceSearchQuery(null, null, null, null, null, FeeStatus.PAID, null, null, null, null);
        PageResponse<ResourceSummary> resPaid = publicResourceService.findPublicResources(queryPaid, PageRequest.of(0, 10), SupportedLocale.FR_MA);

        assertEquals(0, resPaid.content().size(), "Paid resource is suspended, so 0 public results should be returned");
    }
}
