package com.sos.backend.resource;

import com.sos.backend.category.entity.Category;
import com.sos.backend.category.repository.CategoryRepository;
import com.sos.backend.common.PageResponse;
import com.sos.backend.common.SupportedLocale;
import com.sos.backend.location.dto.LocationTranslation;
import com.sos.backend.location.entity.City;
import com.sos.backend.location.repository.LocationWriter;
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
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "spring.datasource.url=jdbc:postgresql://localhost:${sos.test.port:55449}/sos_auth_test",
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
    private CategoryRepository categoryRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    private City testCity;
    private Category testCategory;
    private Resource publishedApprovedResource;
    private Resource draftResource;
    private Resource suspendedResource;
    private Resource archivedResource;
    private Resource verifiedUnpublishedResource;

    @BeforeEach
    void setUpData() {
        jdbcTemplate.execute("truncate table sos.report_status_history, sos.reports, sos.resource_proposal_status_history, sos.resource_proposals cascade");
        resourceRepository.deleteAll();

        LocationWriter locationWriter = new LocationWriter(jdbcTemplate);
        UUID regionId = locationWriter.region(null, "REG_TEST_" + UUID.randomUUID().toString().substring(0, 8), true, List.of(new LocationTranslation(SupportedLocale.FR_MA, "Région Test")));
        UUID cityId = locationWriter.city(null, regionId, "CITY_TEST_" + UUID.randomUUID().toString().substring(0, 8), true, List.of(new LocationTranslation(SupportedLocale.FR_MA, "Ville Test")));
        testCity = entityManager.find(City.class, cityId);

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
        Optional<ResourceDetail> visible = publicResourceService.findPublicResourceById(publishedApprovedResource.getId(), SupportedLocale.FR_MA);
        assertTrue(visible.isPresent(), "PUBLISHED & APPROVED resource must be visible");

        Optional<ResourceDetail> draft = publicResourceService.findPublicResourceById(draftResource.getId(), SupportedLocale.FR_MA);
        assertFalse(draft.isPresent(), "DRAFT resource must be invisible");

        Optional<ResourceDetail> suspended = publicResourceService.findPublicResourceById(suspendedResource.getId(), SupportedLocale.FR_MA);
        assertFalse(suspended.isPresent(), "SUSPENDED resource must be invisible");

        Optional<ResourceDetail> archived = publicResourceService.findPublicResourceById(archivedResource.getId(), SupportedLocale.FR_MA);
        assertFalse(archived.isPresent(), "ARCHIVED resource must be invisible");

        Optional<ResourceDetail> verUnpub = publicResourceService.findPublicResourceById(verifiedUnpublishedResource.getId(), SupportedLocale.FR_MA);
        assertFalse(verUnpub.isPresent(), "VERIFIED but DRAFT resource must be invisible");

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

    @Test
    @DisplayName("Resources in inactive cities are excluded before pagination with exact metadata and findById check")
    void excludesInactiveCities() {
        LocationWriter locationWriter = new LocationWriter(jdbcTemplate);
        UUID inactiveRegId = locationWriter.region(null, "REG_INAC_" + UUID.randomUUID().toString().substring(0, 8), true, List.of(new LocationTranslation(SupportedLocale.FR_MA, "Région Active")));
        UUID inactiveCityId = locationWriter.city(null, inactiveRegId, "CITY_INAC_" + UUID.randomUUID().toString().substring(0, 8), false, List.of(new LocationTranslation(SupportedLocale.FR_MA, "Ville Inactive")));
        City inactiveCity = entityManager.find(City.class, inactiveCityId);

        Resource resInInactiveCity = new Resource();
        resInInactiveCity.setCity(inactiveCity);
        resInInactiveCity.setPublicationStatus(PublicationStatus.PUBLISHED);
        resInInactiveCity.setModerationStatus(ModerationStatus.APPROVED);
        resInInactiveCity.setVerificationStatus(VerificationStatus.VERIFIED);
        resInInactiveCity.setFeeStatus(FeeStatus.FREE);
        resInInactiveCity.setPublishedAt(Instant.now());
        Resource savedRes = resourceRepository.save(resInInactiveCity);

        PageResponse<ResourceSummary> searchResult = publicResourceService.findPublicResources(null, PageRequest.of(0, 10), SupportedLocale.FR_MA);

        boolean foundInactive = searchResult.content().stream().anyMatch(r -> r.id().equals(savedRes.getId()));
        assertFalse(foundInactive, "Resources in inactive cities must be excluded");
        assertEquals(1L, searchResult.page().totalElements());
        assertEquals(1, searchResult.page().totalPages());
        assertFalse(searchResult.page().hasNext());

        // findPublicResourceById should return Optional.empty()
        Optional<ResourceDetail> detailOpt = publicResourceService.findPublicResourceById(savedRes.getId(), SupportedLocale.FR_MA);
        assertFalse(detailOpt.isPresent(), "findPublicResourceById must return empty for resource in inactive city");

        // findPublicResourcesByIds should not return it
        List<ResourceSummary> batchResult = publicResourceService.findPublicResourcesByIds(List.of(savedRes.getId()), SupportedLocale.FR_MA);
        assertTrue(batchResult.isEmpty(), "findPublicResourcesByIds must not return resource in inactive city");
    }

    @Test
    @DisplayName("Resources in inactive regions are excluded before pagination with exact metadata and findById check")
    void excludesInactiveRegions() {
        LocationWriter locationWriter = new LocationWriter(jdbcTemplate);
        UUID inactiveRegId = locationWriter.region(null, "REG_INAC_" + UUID.randomUUID().toString().substring(0, 8), false, List.of(new LocationTranslation(SupportedLocale.FR_MA, "Région Inactive")));
        UUID activeCityInInactiveRegId = locationWriter.city(null, inactiveRegId, "CITY_AC_" + UUID.randomUUID().toString().substring(0, 8), true, List.of(new LocationTranslation(SupportedLocale.FR_MA, "Ville Active en Région Inactive")));
        City cityInInactiveReg = entityManager.find(City.class, activeCityInInactiveRegId);

        Resource resInInactiveReg = new Resource();
        resInInactiveReg.setCity(cityInInactiveReg);
        resInInactiveReg.setPublicationStatus(PublicationStatus.PUBLISHED);
        resInInactiveReg.setModerationStatus(ModerationStatus.APPROVED);
        resInInactiveReg.setVerificationStatus(VerificationStatus.VERIFIED);
        resInInactiveReg.setFeeStatus(FeeStatus.FREE);
        resInInactiveReg.setPublishedAt(Instant.now());
        Resource savedRes = resourceRepository.save(resInInactiveReg);

        PageResponse<ResourceSummary> searchResult = publicResourceService.findPublicResources(null, PageRequest.of(0, 10), SupportedLocale.FR_MA);

        boolean foundInactiveReg = searchResult.content().stream().anyMatch(r -> r.id().equals(savedRes.getId()));
        assertFalse(foundInactiveReg, "Resources in inactive regions must be excluded");
        assertEquals(1L, searchResult.page().totalElements());
        assertEquals(1, searchResult.page().totalPages());
        assertFalse(searchResult.page().hasNext());

        // findPublicResourceById should return Optional.empty()
        Optional<ResourceDetail> detailOpt = publicResourceService.findPublicResourceById(savedRes.getId(), SupportedLocale.FR_MA);
        assertFalse(detailOpt.isPresent(), "findPublicResourceById must return empty for resource in inactive region");

        // findPublicResourcesByIds should not return it
        List<ResourceSummary> batchResult = publicResourceService.findPublicResourcesByIds(List.of(savedRes.getId()), SupportedLocale.FR_MA);
        assertTrue(batchResult.isEmpty(), "findPublicResourcesByIds must not return resource in inactive region");
    }

    @Test
    @DisplayName("Pagination metadata totalElements, totalPages, size, page, and hasNext are correct for exact single resource and multi-page scenarios")
    void paginationMetadataIsCorrect() {
        // Scenario 1: Exactly 1 public resource in DB, page size 1
        PageResponse<ResourceSummary> page0 = publicResourceService.findPublicResources(null, PageRequest.of(0, 1), SupportedLocale.FR_MA);
        assertEquals(1L, page0.page().totalElements());
        assertEquals(1, page0.page().totalPages());
        assertEquals(1, page0.page().size());
        assertEquals(0, page0.page().page());
        assertFalse(page0.page().hasNext());
        assertEquals(1, page0.content().size());
        assertEquals(publishedApprovedResource.getId(), page0.content().get(0).id());

        // Scenario 2: Add a second public resource for multi-page test
        Resource secondPublicResource = createResource(PublicationStatus.PUBLISHED, ModerationStatus.APPROVED, VerificationStatus.VERIFIED, FeeStatus.FREE);

        PageRequest pageRequest0 = PageRequest.of(0, 1, Sort.by("id").ascending());
        PageResponse<ResourceSummary> multiPage0 = publicResourceService.findPublicResources(null, pageRequest0, SupportedLocale.FR_MA);
        assertEquals(2L, multiPage0.page().totalElements());
        assertEquals(2, multiPage0.page().totalPages());
        assertEquals(1, multiPage0.content().size());
        assertTrue(multiPage0.page().hasNext(), "hasNext must be true on page 0 when there are more pages");

        PageRequest pageRequest1 = PageRequest.of(1, 1, Sort.by("id").ascending());
        PageResponse<ResourceSummary> multiPage1 = publicResourceService.findPublicResources(null, pageRequest1, SupportedLocale.FR_MA);
        assertEquals(2L, multiPage1.page().totalElements());
        assertEquals(2, multiPage1.page().totalPages());
        assertEquals(1, multiPage1.content().size());
        assertFalse(multiPage1.page().hasNext(), "hasNext must be false on the last page");
    }

    @Test
    @DisplayName("mapToResourceSummaries preserves exact order and injects distinct distances without silent filtering")
    void mapToResourceSummariesPreservesOrderAndDistances() {
        // Create second resource
        Resource secondResource = createResource(PublicationStatus.PUBLISHED, ModerationStatus.APPROVED, VerificationStatus.VERIFIED, FeeStatus.FREE);

        List<Resource> list = List.of(publishedApprovedResource, secondResource);
        Map<UUID, Double> distances = Map.of(
                publishedApprovedResource.getId(), 1.2,
                secondResource.getId(), 3.7
        );

        List<ResourceSummary> summaries = publicResourceService.mapToResourceSummaries(list, distances, SupportedLocale.FR_MA);

        assertEquals(2, summaries.size(), "Exact cardinality of 2 must be preserved");
        assertEquals(publishedApprovedResource.getId(), summaries.get(0).id(), "Order of first resource must be preserved");
        assertEquals(1.2, summaries.get(0).distanceKm(), "Distance 1.2 must be injected correctly");
        assertEquals(secondResource.getId(), summaries.get(1).id(), "Order of second resource must be preserved");
        assertEquals(3.7, summaries.get(1).distanceKm(), "Distance 3.7 must be injected correctly");
    }
}
