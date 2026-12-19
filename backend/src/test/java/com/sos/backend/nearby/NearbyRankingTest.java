package com.sos.backend.nearby;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:${sos.test.port:55432}/sos_auth_test",
        "spring.datasource.username=sos_test",
        "spring.datasource.password=auth-test-only"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "sos.integration", matches = "true")
@Transactional
class NearbyRankingTest {
    @Autowired JdbcTemplate db;
    @Autowired MockMvc mvc;
    private final UUID region = UUID.randomUUID();
    private final UUID city = UUID.randomUUID();
    private final UUID category = UUID.randomUUID();
    private final UUID first = new UUID(0, 1);
    private final UUID second = new UUID(0, 2);
    private final UUID third = new UUID(0, 3);

    @BeforeEach void setup() {
        db.update("insert into sos.regions(id,code) values (?,?)", region, "N" + region.toString().substring(0, 12));
        db.update("insert into sos.cities(id,region_id,code) values (?,?,?)", city, region, city.toString());
        db.update("insert into sos.region_translations(region_id,locale,name) values (?,'fr-MA','R')", region);
        db.update("insert into sos.city_translations(city_id,locale,name) values (?,'fr-MA','C')", city);
        db.update("insert into sos.categories(id,code) values (?,?)", category, category.toString());
        db.update("insert into sos.category_translations(category_id,locale,name) values (?,'fr-MA','K')", category);
        insert(first, 0d, 0d, "Z");
        insert(second, 0d, 0d, "A");
        insert(third, 0d, 0.001, "B");
        insert(UUID.randomUUID(), null, null, "Absent");
        insert(UUID.randomUUID(), 0d, 1d, "Far");
        db.update("insert into sos.resource_categories(resource_id,category_id) values (?,?)", second, category);
        db.update("insert into sos.resource_translations(resource_id,locale,name) values (?,'ar-MA','اختبار')", first);
    }

    private void insert(UUID id, Double lat, Double lon, String name) {
        db.update("""
                insert into sos.resources(id,city_id,publication_status,moderation_status,latitude,longitude,published_at)
                values (?,?,'PUBLISHED','APPROVED',?,?,now())
                """, id, city, lat, lon);
        db.update("insert into sos.resource_translations(resource_id,locale,name) values (?,'fr-MA',?)", id, name);
    }

    private MockHttpServletRequestBuilder search(String lat, String lon, String radius) {
        return get("/api/v1/locations/nearby").param("latitude", lat).param("longitude", lon).param("radiusKm", radius);
    }

    @Test void guestDistanceAndPage() throws Exception {
        mvc.perform(search("0","0","100").param("size","1")).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.hasNext").value(true))
                .andExpect(jsonPath("$.content[0].id").value(first.toString()))
                .andExpect(jsonPath("$.content[0].distanceKm").value(0.0))
                .andExpect(jsonPath("$.content[0].city.name").value("C"));
        mvc.perform(search("0","0","100").param("size","1").param("page","1"))
                .andExpect(jsonPath("$.content[0].id").value(second.toString()));
        mvc.perform(search("0","0","100").param("size","50").param("page","2147483647"))
                .andExpect(jsonPath("$.page.totalElements").value(3)).andExpect(jsonPath("$.content").isEmpty());
    }

    @Test void unroundedRadius() throws Exception {
        mvc.perform(search("0","0","0.111195")).andExpect(jsonPath("$.page.totalElements").value(2));
        mvc.perform(search("0","0","0.111196").param("sort","distanceKm,desc"))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].id").value(third.toString()))
                .andExpect(jsonPath("$.content[1].id").value(first.toString()));
    }

    @Test void categoryBeforePaging() throws Exception {
        mvc.perform(search("0","0","1").param("categoryId",category.toString()).param("size","1"))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(second.toString()));
        mvc.perform(search("0","0","1").param("categoryId",UUID.randomUUID().toString()))
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test void inactiveCity() throws Exception {
        db.update("update sos.cities set is_active=false where id=?", city);
        mvc.perform(search("0","0","1")).andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test void inactiveRegion() throws Exception {
        db.update("update sos.regions set is_active=false where id=?", region);
        mvc.perform(search("0","0","1")).andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test void nonPublicRowsNeverCount() throws Exception {
        db.update("update sos.resources set publication_status='DRAFT' where id=?", first);
        db.update("update sos.resources set publication_status='SUSPENDED',moderation_status='REJECTED' where id=?", second);
        db.update("update sos.resources set publication_status='ARCHIVED',archived_at=now() where id=?", third);
        mvc.perform(search("0","0","1")).andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test void localizedNamesAndSorts() throws Exception {
        mvc.perform(search("0","0","1").header("Accept-Language","ar-MA"))
                .andExpect(jsonPath("$.content[0].name").value("اختبار"))
                .andExpect(jsonPath("$.content[1].name").value("A"));
        mvc.perform(search("0","0","1").param("sort","name,asc")).andExpect(jsonPath("$.content[0].name").value("A"));
        mvc.perform(search("0","0","1").param("sort","name,desc")).andExpect(jsonPath("$.content[0].name").value("Z"));
        db.update("update sos.resources set updated_at=now()-interval '1 day' where id=?", third);
        mvc.perform(search("0","0","1").param("sort","updatedAt,asc")).andExpect(jsonPath("$.content[0].name").value("B"));
        mvc.perform(search("0","0","1").param("sort","updatedAt,desc")).andExpect(jsonPath("$.content[0].name").value("Z"));
    }

    @Test void geographicBoundaries() throws Exception {
        insert(UUID.randomUUID(), 90d, 175d, "Pole");
        insert(UUID.randomUUID(), 0d, -179.9999, "Date line");
        mvc.perform(search("90","-5","0.1")).andExpect(jsonPath("$.page.totalElements").value(1));
        mvc.perform(search("0","180","0.1")).andExpect(jsonPath("$.page.totalElements").value(1));
        mvc.perform(search("-90","0","0.1")).andExpect(jsonPath("$.content").isEmpty());
    }

    @Test void detailUsesSamePublicVisibilityAndLocale() throws Exception {
        String detail = "/api/v1/resources/" + first;
        mvc.perform(get(detail).header("Accept-Language", "ar-MA"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(first.toString()))
                .andExpect(jsonPath("$.name").value("اختبار"))
                .andExpect(jsonPath("$.coordinates.latitude").value(0.0))
                .andExpect(jsonPath("$.feeStatus").value("UNKNOWN"));
        db.update("update sos.regions set is_active=false where id=?", region);
        mvc.perform(get(detail)).andExpect(status().isNotFound());
    }

    @Test void filtersBeforePageAndKeepsArabicFallback() throws Exception {
        db.update("update sos.resources set publication_status='DRAFT' where id=?", first);
        mvc.perform(search("0","0","1").param("size","1").header("Accept-Language","ar-MA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].id").value(second.toString()))
                .andExpect(jsonPath("$.content[0].name").value("A"));
    }

    @Test void rejectsInvalidInput() throws Exception {
        mvc.perform(search("91","0","1")).andExpect(status().isBadRequest());
        mvc.perform(search("0","0","0.09")).andExpect(status().isBadRequest());
        mvc.perform(search("0","0","1").param("sort","other")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/locations/nearby")).andExpect(status().isBadRequest());
    }
}
