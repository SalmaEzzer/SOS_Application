package com.sos.backend.location;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import static org.junit.jupiter.api.Assertions.*;

import com.sos.backend.location.service.AdminLocationService;
import com.sos.backend.location.service.LocationService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:55432/sos_auth_test",
        "spring.datasource.username=sos_test",
        "spring.datasource.password=auth-test-only"
})
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "sos.integration", matches = "true")
@AutoConfigureMockMvc
@Transactional
class LocationIntegrationTest {
    private static final String REGIONS = "/api/v1/locations/regions";
    private static final String LIST = REGIONS + "/{id}/cities";
    private static final String CITY = "/api/v1/locations/cities/{id}";
    @Autowired MockMvc mvc;
    @Autowired LocationService locations;
    @Autowired AdminLocationService admin;
    @Autowired EntityManagerFactory factory;

    @Test
    void batchesHaveConstantQueryCountAndRespectVisibility() {
        var stats = factory.unwrap(SessionFactory.class).getStatistics();
        boolean enabled = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        try {
            long start = stats.getPrepareStatementCount();
            assertTrue(locations.findPublicCitiesByIds(List.of(), "fr-MA").isEmpty());
            assertTrue(admin.findAdminCitiesByIds(List.of()).isEmpty());
            assertEquals(start, stats.getPrepareStatementCount());

            var ids = List.of(city, city, fallback, orphan, inactive, UUID.randomUUID());
            var visible = locations.findPublicCitiesByIds(ids, "ar-MA");
            assertEquals(start + 2, stats.getPrepareStatementCount());
            assertEquals(Set.of(city, fallback), visible.keySet());
            assertEquals("مدينة اختبار", visible.get(city).name());
            assertEquals("منطقة اختبار", visible.get(city).region().name());
            assertEquals("Zulu", visible.get(fallback).name());

            var all = admin.findAdminCitiesByIds(ids);
            assertEquals(start + 4, stats.getPrepareStatementCount());
            assertEquals(Set.of(city, fallback, inactive, orphan), all.keySet());
            assertFalse(all.get(inactive).city().isActive());
            assertFalse(all.get(orphan).region().isActive());
            assertEquals(hidden, all.get(orphan).city().regionId());
            assertEquals(2, all.get(city).region().translations().size());
            assertEquals(2, all.get(city).city().translations().size());
        } finally {
            stats.setStatisticsEnabled(enabled);
        }
    }

    @Test
    void multipleActiveParentsAndFrenchFallback() {
        db.update("update sos.regions set is_active=true where id=?", hidden);
        var ids = List.of(city, orphan);
        var fr = locations.findPublicCitiesByIds(ids, "fr-MA");
        assertEquals("Alpha", fr.get(city).name());
        assertEquals(region, fr.get(city).region().id());
        assertEquals(hidden, fr.get(orphan).region().id());
        var ar = locations.findPublicCitiesByIds(ids, "ar-MA");
        assertEquals("Off", ar.get(orphan).region().name());
        assertEquals("Hidden", ar.get(orphan).name());
        assertTrue(locations.findPublicCitiesByIds(List.of(UUID.randomUUID()), "fr-MA").isEmpty());
    }

    @Autowired JdbcTemplate db;
    private final UUID region = UUID.randomUUID();
    private final UUID hidden = UUID.randomUUID();
    private final UUID city = UUID.randomUUID();
    private final UUID inactive = UUID.randomUUID();
    private final UUID orphan = UUID.randomUUID();
    private final UUID fallback = UUID.randomUUID();

    @BeforeEach
    void fixtures() {
        db.update("insert into sos.regions(id,code,is_active) values (?, 'TEST', true), (?, 'OFF', false)",
                region, hidden);
        db.update("""
                insert into sos.region_translations values
                (?, 'fr-MA', 'Test R'), (?, 'ar-MA', 'منطقة اختبار'), (?, 'fr-MA', 'Off')
                """, region, region, hidden);
        db.update("""
                insert into sos.cities(id,region_id,code,is_active) values
                (?, ?, 'B', true), (?, ?, 'A', true), (?, ?, 'C', false), (?, ?, 'D', true),
                (gen_random_uuid(), ?, 'NO_NAME', true)
                """, city, region, fallback, region, inactive, region, orphan, hidden, region);
        db.update("""
                insert into sos.city_translations values
                (?, 'fr-MA', 'Alpha'), (?, 'ar-MA', 'مدينة اختبار'), (?, 'fr-MA', 'Zulu'),
                (?, 'fr-MA', 'Off'), (?, 'fr-MA', 'Hidden')
                """, city, city, fallback, inactive, orphan);
    }

    @Test
    void publicRegions() throws Exception {
        mvc.perform(get(REGIONS)).andExpect(status().isOk())
                .andExpect(header().string("Content-Language", "fr-MA"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(region.toString()))
                .andExpect(jsonPath("$[0].name").value("Test R"));
    }

    @Test
    void publicCitiesArePagedAfterFiltering() throws Exception {
        mvc.perform(get(LIST, region).param("size", "1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Alpha"))
                .andExpect(jsonPath("$.content[0].region.code").value("TEST"))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2))
                .andExpect(jsonPath("$.page.hasNext").value(true));
        mvc.perform(get(LIST, region).param("sort", "code,desc").param("page", "1").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].code").value("A"))
                .andExpect(jsonPath("$.page.hasNext").value(false));
    }

    @Test
    void publicCityAndLanguageOverride() throws Exception {
        mvc.perform(get(CITY, city).header("Accept-Language", "ar-MA"))
                .andExpect(status().isOk()).andExpect(header().string("Content-Language", "ar-MA"))
                .andExpect(jsonPath("$.name").value("مدينة اختبار"))
                .andExpect(jsonPath("$.region.name").value("منطقة اختبار"));
        mvc.perform(get(CITY, city).header("Accept-Language", "ar-MA").param("locale", "fr-MA"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Alpha"));
    }

    @Test
    void frenchFallback() throws Exception {
        db.update("delete from sos.region_translations where region_id=? and locale='ar-MA'", region);
        mvc.perform(get(CITY, fallback).param("locale", "ar-MA"))
                .andExpect(status().isOk()).andExpect(header().string("Content-Language", "fr-MA"))
                .andExpect(jsonPath("$.name").value("Zulu")).andExpect(jsonPath("$.region.name").value("Test R"));
    }

    @Test
    void hiddenOrMissing() throws Exception {
        for (UUID id : new UUID[]{inactive, orphan, UUID.randomUUID()}) {
            mvc.perform(get(CITY, id)).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        }
        for (UUID id : new UUID[]{hidden, UUID.randomUUID()}) {
            mvc.perform(get(LIST, id)).andExpect(status().isNotFound());
        }
    }

    @Test
    void invalidInput() throws Exception {
        for (String query : new String[]{"size=51", "size=0", "page=-1", "sort=id,asc", "sort=name,no"}) {
            mvc.perform(get(LIST + "?" + query, region)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }
        mvc.perform(get(REGIONS).param("locale", "en-US")).andExpect(status().isBadRequest());
        mvc.perform(get(CITY, "invalid")).andExpect(status().isBadRequest());
    }
}
