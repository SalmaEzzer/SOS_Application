package com.sos.backend.location;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.sos.backend.auth.dto.AuthSessionResponse;
import com.sos.backend.auth.dto.RegisterRequest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:55432/sos_auth_test",
        "spring.datasource.username=sos_test",
        "spring.datasource.password=auth-test-only"
})
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "sos.integration", matches = "true")
@AutoConfigureMockMvc
@Transactional
class AdminLocationIntegrationTest {
    static final String REGIONS = "/api/v1/admin/locations/regions";
    static final String CITIES = "/api/v1/admin/locations/cities";
    static final String PUBLIC = "/api/v1/locations/cities/";
    static final String DISABLE = "{\"isActive\":false}";
    static final String ENABLE = "{\"isActive\":true}";
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired jakarta.persistence.EntityManager entities;
    @Autowired ObjectMapper mapper;
    String admin;

    @BeforeEach
    void setup() throws Exception {
        var session = register();
        db.update("insert into sos.user_roles(user_id,role_id) select ?,id from sos.roles where code='ADMIN'",
                session.user().id());
        // The SQL grant bypasses the user already cached by registration.
        entities.clear();
        admin = "Bearer " + session.accessToken();
    }

    private AuthSessionResponse register() throws Exception {
        var request = new RegisterRequest(UUID.randomUUID() + "@example.test", "Correct-Horse-Battery-12",
                "Test Geo", "fr-MA");
        var response = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(request))).andExpect(status().isCreated()).andReturn().getResponse();
        return mapper.readValue(response.getContentAsString(), AuthSessionResponse.class);
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", admin).contentType(MediaType.APPLICATION_JSON));
    }

    private String body(String code, UUID region) {
        String parent = region == null ? "" : "\"regionId\":\"" + region + "\",";
        return """
                {%s"code":"%s","translations":[{"locale":"fr-MA","name":"Test %s"},
                {"locale":"ar-MA","name":"اختبار"}]}
                """.formatted(parent, code, code);
    }

    private UUID create(String code, UUID region) throws Exception {
        String path = region == null ? REGIONS : CITIES;
        var response = perform(post(path).content(body(code, region))).andExpect(status().isCreated())
                .andExpect(region == null ? jsonPath("$.regionId").doesNotHaveJsonPath()
                        : jsonPath("$.regionId").value(region.toString()))
                .andExpect(header().exists("Location")).andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.isActive").value(true))
                .andExpect(jsonPath("$.translations[1].name").value("اختبار")).andReturn().getResponse();
        return UUID.fromString(mapper.readTree(response.getContentAsString()).get("id").asString());
    }

    @Test
    void visitorAndUserDeniedOnAllSixRoutes() throws Exception {
        String user = "Bearer " + register().accessToken();
        for (String path : new String[]{REGIONS, CITIES}) {
            for (var request : new MockHttpServletRequestBuilder[]{
                    get(path), post(path), patch(path + "/" + UUID.randomUUID())}) {
                mvc.perform(request).andExpect(status().isUnauthorized());
                mvc.perform(request.header("Authorization", user)).andExpect(status().isForbidden());
            }
        }
    }

    @Test
    void regionLifecycleAndPartialTranslation() throws Exception {
        UUID region = create("R", null);
        perform(patch(REGIONS + "/" + region).content("""
                {"code":"R2","isActive":false,"translations":[{"locale":"fr-MA","name":"Test 2"}]}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.code").value("R2"))
                .andExpect(jsonPath("$.translations[0].name").value("Test 2"))
                .andExpect(jsonPath("$.translations[1].name").value("اختبار"));
        mvc.perform(get("/api/v1/locations/regions")).andExpect(jsonPath("$.length()").value(0));
        perform(get(REGIONS)).andExpect(status().isOk()).andExpect(jsonPath("$.content[0].isActive").value(false));
        perform(patch(REGIONS + "/" + region).content(ENABLE)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/locations/regions")).andExpect(jsonPath("$[0].name").value("Test 2"));
    }

    @Test
    void cityLifecycleAndPublicVisibility() throws Exception {
        UUID region = create("R", null);
        UUID city = create("C", region);
        String path = CITIES + "/" + city;
        perform(patch(path).content(DISABLE)).andExpect(status().isOk());
        mvc.perform(get(PUBLIC + city)).andExpect(status().isNotFound());
        perform(patch(path).content("""
                {"isActive":true,"translations":[{"locale":"ar-MA","name":"اختبار ثان"}]}
                """)).andExpect(status().isOk());
        mvc.perform(get(PUBLIC + city + "?locale=ar-MA")).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("اختبار ثان"));
        mvc.perform(get(PUBLIC + city)).andExpect(jsonPath("$.name").value("Test C"));
        perform(patch(REGIONS + "/" + region).content(DISABLE)).andExpect(status().isOk());
        mvc.perform(get(PUBLIC + city)).andExpect(status().isNotFound());
    }

    @Test
    void pageSortAndFilters() throws Exception {
        UUID first = create("A", null);
        UUID second = create("B", null);
        create("A", first);
        create("A", second);
        UUID hidden = create("B", first);
        perform(patch(CITIES + "/" + hidden).content(DISABLE)).andExpect(status().isOk());
        perform(get(REGIONS + "?size=1&page=1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].code").value("B")).andExpect(jsonPath("$.page.totalElements").value(2));
        perform(get(CITIES + "?sort=code,desc&size=1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].code").value("B")).andExpect(jsonPath("$.page.totalElements").value(3));
        perform(get(CITIES + "?regionId=" + first + "&active=false")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(hidden.toString()))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void duplicates() throws Exception {
        UUID region = create("R", null);
        create("C", region);
        perform(post(REGIONS).content(body("R", null))).andExpect(status().isConflict());
    }

    @Test
    void duplicateCity() throws Exception {
        UUID region = create("R", null);
        create("C", region);
        perform(post(CITIES).content(body("C", region))).andExpect(status().isConflict());
    }

    @Test
    void invalidRequests() throws Exception {
        for (String json : new String[]{"{}", body(" ", null), body("X".repeat(33), null),
                body("R", null).replace("ar-MA", "fr-MA"), body("R", null).replace("fr-MA", "en-US"),
                body("R", null).replace("Test R", " ")}) {
            perform(post(REGIONS).content(json)).andExpect(status().isBadRequest());
        }
        perform(post(CITIES).content(body("C", null))).andExpect(status().isBadRequest());
        perform(get(CITIES + "?size=51")).andExpect(status().isBadRequest());
        perform(get(REGIONS + "?sort=id,desc")).andExpect(status().isBadRequest());
        perform(patch(REGIONS + "/" + UUID.randomUUID()).content("{}")).andExpect(status().isBadRequest());
    }

    @Test
    void missingIds() throws Exception {
        UUID missing = UUID.randomUUID();
        perform(post(CITIES).content(body("C", missing))).andExpect(status().isNotFound());
        perform(patch(CITIES + "/" + missing).content(DISABLE)).andExpect(status().isNotFound());
        perform(patch(REGIONS + "/" + missing).content(DISABLE)).andExpect(status().isNotFound());
    }

    @Test
    void onlyUnlinkedCitiesCanMove() throws Exception {
        UUID a = create("A", null);
        UUID b = create("B", null);
        UUID city = create("C", a);
        perform(patch(CITIES + "/" + city).content(body("C", b))).andExpect(status().isOk());
        db.update("insert into sos.resources(city_id) values (?)", city);
        perform(patch(CITIES + "/" + city).content(body("C", a))).andExpect(status().isConflict());
        mvc.perform(get(PUBLIC + city)).andExpect(jsonPath("$.region.id").value(b.toString()));
    }
}
