package com.sos.backend.resource;

import com.sos.backend.common.SupportedLocale;
import com.sos.backend.location.dto.LocationTranslation;
import com.sos.backend.location.entity.City;
import com.sos.backend.location.repository.LocationWriter;
import com.sos.backend.resource.dto.AdminResourceCreateRequest;
import com.sos.backend.resource.dto.ResourceDetail;
import com.sos.backend.resource.dto.ResourceTranslationDto;
import com.sos.backend.resource.entity.FeeStatus;
import com.sos.backend.resource.service.AdminResourceService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;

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
class AdminResourceIntegrationTest {

    @Autowired
    private AdminResourceService adminResourceService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    private City testCity;

    @BeforeEach
    void setUp() {
        LocationWriter locationWriter = new LocationWriter(jdbcTemplate);
        UUID regionId = locationWriter.region(null, "REG_ADM_" + UUID.randomUUID().toString().substring(0, 8), true, List.of(new LocationTranslation(SupportedLocale.FR_MA, "Région Admin")));
        UUID cityId = locationWriter.city(null, regionId, "CITY_ADM_" + UUID.randomUUID().toString().substring(0, 8), true, List.of(new LocationTranslation(SupportedLocale.FR_MA, "Ville Admin")));
        testCity = entityManager.find(City.class, cityId);
    }

    @Test
    @DisplayName("Admin can create a resource successfully")
    void adminCanCreateResource() {
        UUID cityId = (UUID) entityManager.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(testCity);
        AdminResourceCreateRequest request = new AdminResourceCreateRequest(
                cityId,
                null,
                "UTC",
                FeeStatus.FREE,
                List.of(new ResourceTranslationDto(SupportedLocale.FR_MA, "Hôpital Test", "Desc", "Adr", "Notes")),
                List.of(),
                List.of(),
                List.of()
        );

        UUID author = UUID.randomUUID();
        jdbcTemplate.update("insert into sos.users(id,email,password_hash) values (?,?,?)",
                author, author + "@example.invalid", "test-only-unusable");
        ResourceDetail created = adminResourceService.createResource(request, author, SupportedLocale.FR_MA);
        entityManager.flush();
        entityManager.clear();
        org.junit.jupiter.api.Assertions.assertEquals("Hôpital Test", jdbcTemplate.queryForObject(
                "select name from sos.resource_translations where resource_id=? and locale='fr-MA'",
                String.class, created.id()));
        assertNotNull(created);
        assertNotNull(created.id());
    }
}
