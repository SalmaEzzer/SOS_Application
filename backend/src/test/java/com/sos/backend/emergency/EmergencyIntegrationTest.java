package com.sos.backend.emergency;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "sos.integration", matches = "true")
@Transactional
class EmergencyIntegrationTest {
    private static final String SERVICES = "/api/v1/emergency/services";
    private static final String CONTACTS = "/api/v1/emergency/contacts";
    private static final UUID REGION = UUID.randomUUID();
    private static final UUID CITY = UUID.randomUUID();
    private static final UUID SERVICE = UUID.randomUUID();
    private static final UUID SOURCE = UUID.randomUUID();
    private static final String LIST = CONTACTS + "?regionId=" + REGION;

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;

    @BeforeEach
    void setup() {
        db.update("insert into sos.regions(id,code) values (?, 'TEST-R')", REGION);
        db.update("insert into sos.region_translations values (?, 'fr-MA','Test R'), (?, 'ar-MA','منطقة اختبار')",
                REGION, REGION);
        db.update("insert into sos.cities(id,region_id,code) values (?,?,'TEST-C')", CITY, REGION);
        db.update("insert into sos.city_translations values (?, 'fr-MA','Test C'), (?, 'ar-MA','مدينة اختبار')",
                CITY, CITY);
        db.update("insert into sos.emergency_services(id,code) values (?, 'TEST-S')", SERVICE);
        db.update("""
                insert into sos.emergency_service_translations(emergency_service_id,locale,name,description)
                values (?, 'fr-MA','Service test','Description test'), (?, 'ar-MA','خدمة اختبار',null)
                """, SERVICE, SERVICE);
        db.update("""
                insert into sos.official_emergency_sources(id,source_name,authority,source_url)
                values (?, 'Source test','Autorité test','https://example.invalid/')
                """, SOURCE);
    }

    private UUID contact(UUID city, int days) {
        UUID id = UUID.randomUUID();
        db.update("""
                insert into sos.emergency_contacts(id,emergency_service_id,region_id,city_id,phone_number,
                    publication_status,moderation_status,verification_status,verified_at,valid_until,published_at)
                values (?,?,?,?,'NON-DIALABLE','PUBLISHED','APPROVED','VERIFIED',
                    now()-interval '2 days',now()+? * interval '1 day',now()-interval '1 day')
                """, id, SERVICE, REGION, city, days);
        return id;
    }

    private void verify(UUID id, String outcome, int hoursAgo, int days) {
        db.update("""
                insert into sos.emergency_contact_verifications
                    (emergency_contact_id,official_source_id,outcome,checked_at,valid_until)
                values (?,?,?,now()-? * interval '1 hour',now()+? * interval '1 day')
                """, id, SOURCE, outcome, hoursAgo, days);
    }

    private UUID approved() {
        UUID id = contact(CITY, 3);
        verify(id, "CONFIRMED", 48, 3);
        return id;
    }

    private void hidden(UUID id) throws Exception {
        mvc.perform(get(LIST)).andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.page.totalElements").value(0));
        mvc.perform(get(CONTACTS + "/" + id)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404)).andExpect(jsonPath("$.phoneNumber").doesNotExist());
    }

    @Test
    void servicesLanguagesAndActivation() throws Exception {
        mvc.perform(get(SERVICES)).andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Service test"))
                .andExpect(jsonPath("$[0].description").value("Description test"));
        mvc.perform(get(SERVICES).header("Accept-Language", "ar-MA")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("خدمة اختبار"));
        db.update("delete from sos.emergency_service_translations where locale='ar-MA' and emergency_service_id=?", SERVICE);
        mvc.perform(get(SERVICES + "?locale=ar-MA")).andExpect(header().string("Content-Language", "fr-MA"))
                .andExpect(jsonPath("$[0].name").value("Service test"));
        db.update("update sos.emergency_services set is_active=false where id=?", SERVICE);
        mvc.perform(get(SERVICES)).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void anonymousContactAndImmediateRevocation() throws Exception {
        UUID id = approved();
        mvc.perform(get(LIST)).andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(id.toString()))
                .andExpect(jsonPath("$.content[0].phoneNumber").value("NON-DIALABLE"))
                .andExpect(jsonPath("$.content[0].service.name").value("Service test"))
                .andExpect(jsonPath("$.content[0].verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.content[0].validUntil").exists());
        mvc.perform(get(CONTACTS + "/" + id + "?locale=ar-MA").header("Accept-Language", "fr-MA"))
                .andExpect(status().isOk()).andExpect(header().string("Content-Language", "ar-MA"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.service.name").value("خدمة اختبار"))
                .andExpect(jsonPath("$.city.name").value("مدينة اختبار"))
                .andExpect(jsonPath("$.city.region.name").value("منطقة اختبار"))
                .andExpect(jsonPath("$.source.name").value("Source test"))
                .andExpect(jsonPath("$.source.authority").value("Autorité test"))
                .andExpect(jsonPath("$.verifiedAt").exists());
        db.update("update sos.official_emergency_sources set is_active=false where id=?", SOURCE);
        hidden(id);
    }

    @Test
    void emptyAndUnknown() throws Exception {
        hidden(UUID.randomUUID());
        mvc.perform(get(LIST)).andExpect(jsonPath("$.page.page").value(0)).andExpect(jsonPath("$.page.size").value(20))
                .andExpect(jsonPath("$.page.totalPages").value(0)).andExpect(jsonPath("$.page.hasNext").value(false));
    }

    @Test
    void missingVerification() throws Exception {
        hidden(contact(CITY, 3));
    }

    @ParameterizedTest
    @ValueSource(strings = {"NOT_CONFIRMED", "UNREACHABLE"})
    void laterFailureOverridesConfirmation(String outcome) throws Exception {
        UUID id = approved();
        verify(id, outcome, 1, 3);
        hidden(id);
    }

    @Test
    void expiredProofEvenWhenContactStillCurrent() throws Exception {
        UUID id = contact(CITY, 3);
        verify(id, "CONFIRMED", 48, -1);
        hidden(id);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0})
    void expiredContact(int days) throws Exception {
        UUID id = contact(CITY, days);
        verify(id, "CONFIRMED", 48, 3);
        hidden(id);
    }

    @ParameterizedTest
    @ValueSource(strings = {"DRAFT", "SUSPENDED", "UNVERIFIED", "REJECTED"})
    void nonPublicStates(String state) throws Exception {
        UUID id = approved();
        // V4 forbids PUBLISHED with either UNVERIFIED or REJECTED.
        db.update("""
                update sos.emergency_contacts set publication_status=?, moderation_status=?, verification_status=?
                where id=?
                """, state.equals("SUSPENDED") ? state : "DRAFT", state.equals("REJECTED") ? state : "APPROVED",
                state.equals("UNVERIFIED") ? state : "VERIFIED", id);
        hidden(id);
    }

    @Test
    void contradictoryHistory() throws Exception {
        UUID id = approved();
        db.update("""
                insert into sos.emergency_contact_status_history
                (emergency_contact_id,to_publication_status,to_moderation_status,to_verification_status)
                values (?,'SUSPENDED','APPROVED','VERIFIED')
                """, id);
        hidden(id);
    }

    @Test
    void disabledScope() throws Exception {
        UUID id = approved();
        db.update("update sos.cities set is_active=false where id=?", CITY);
        hidden(id);
        db.update("update sos.cities set is_active=true where id=?", CITY);
        db.update("update sos.regions set is_active=false where id=?", REGION);
        hidden(id);
        db.update("update sos.regions set is_active=true where id=?", REGION);
        db.update("update sos.emergency_services set is_active=false where id=?", SERVICE);
        hidden(id);
    }

    @Test
    void filtersPaginationAndOrder() throws Exception {
        UUID local = approved();
        UUID regional = contact(null, 1);
        verify(regional, "CONFIRMED", 48, 1);
        contact(CITY, 4);
        mvc.perform(get(LIST + "&size=1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(regional.toString()))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2)).andExpect(jsonPath("$.page.hasNext").value(true));
        mvc.perform(get(LIST + "&size=1&page=1")).andExpect(jsonPath("$.content[0].id").value(local.toString()));
        mvc.perform(get(LIST + "&cityId=" + CITY + "&serviceId=" + SERVICE + "&sort=createdAt,desc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(local.toString()));
        for (String key : new String[]{"regionId", "serviceId", "cityId"}) {
            String url = key.equals("regionId") ? CONTACTS + "?" : LIST + "&";
            mvc.perform(get(url + key + "=" + UUID.randomUUID())).andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isEmpty());
        }
    }

    @Test
    void validationErrors() throws Exception {
        mvc.perform(get(CONTACTS)).andExpect(status().isBadRequest());
        mvc.perform(get(CONTACTS + "/invalid")).andExpect(status().isBadRequest());
        for (String query : new String[]{"page=-1", "size=51", "sort=name,asc", "locale=en-US", "cityId=invalid"}) {
            mvc.perform(get(LIST + "&" + query)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }
    }
}
