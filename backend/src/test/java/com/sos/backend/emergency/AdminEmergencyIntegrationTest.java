package com.sos.backend.emergency;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.sos.backend.auth.dto.AuthSessionResponse;
import com.sos.backend.auth.dto.RegisterRequest;
import com.sos.backend.emergency.dto.EmergencyAdmin.*;
import com.sos.backend.emergency.service.AdminEmergencyService;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.*;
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
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:55432/sos_auth_test",
        "spring.datasource.username=sos_test",
        "spring.datasource.password=auth-test-only"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named = "sos.integration", matches = "true")
@Transactional
class AdminEmergencyIntegrationTest {
    private static final String CONTACTS = "/api/v1/admin/emergency/contacts";
    private static final String SOURCES = "/api/v1/admin/emergency/sources";
    private static final String PUBLIC = "/api/v1/emergency/contacts";
    private static final String SOURCE = """
            {"sourceName":"Test","authority":"Test authority","sourceUrl":"https://example.invalid/test"}
            """;
    private final UUID region = UUID.randomUUID();
    private final UUID city = UUID.randomUUID();
    private final UUID service = UUID.randomUUID();
    private UUID actor;
    private String admin;
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper mapper;
    @Autowired jakarta.persistence.EntityManager entities;
    @Autowired TransactionTemplate transactions;
    @Autowired AdminEmergencyService writes;

    private AuthSessionResponse register() throws Exception {
        var user = new RegisterRequest(UUID.randomUUID() + "@example.test", "Test-Only-Passphrase!", "Test", "fr-MA");
        var result = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(user))).andExpect(status().isCreated()).andReturn();
        return mapper.readValue(result.getResponse().getContentAsString(), AuthSessionResponse.class);
    }

    @BeforeEach
    void setup() throws Exception {
        var session = register();
        actor = session.user().id();
        db.update("insert into sos.user_roles(user_id,role_id) select ?,id from sos.roles where code='ADMIN'", actor);
        entities.clear();
        admin = "Bearer " + session.accessToken();
        db.update("insert into sos.regions(id,code) values (?, 'UNIT-R')", region);
        db.update("insert into sos.region_translations values (?, 'fr-MA', 'Test R')", region);
        db.update("insert into sos.cities(id,region_id,code) values (?,?,'UNIT-C')", city, region);
        db.update("insert into sos.city_translations values (?, 'fr-MA', 'Test C')", city);
        db.update("insert into sos.emergency_services(id,code) values (?,'UNIT-S')", service);
        db.update("insert into sos.emergency_service_translations(emergency_service_id,locale,name) values (?, 'fr-MA','Test S')", service);
    }

    private ResultActions call(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", admin).contentType(MediaType.APPLICATION_JSON));
    }

    private UUID create(String path, String json) throws Exception {
        var result = call(post(path).content(json)).andExpect(status().isCreated())
                .andExpect(header().exists("Location")).andReturn();
        return UUID.fromString(mapper.readTree(result.getResponse().getContentAsString()).get("id").asString());
    }

    private UUID contact() throws Exception {
        return create(CONTACTS, """
                {"serviceId":"%s","regionId":"%s","cityId":"%s","phoneNumber":"NON-DIALABLE"}
                """.formatted(service, region, city));
    }

    private ResultActions verify(UUID id, UUID source, String outcome, Instant checked, Instant until) throws Exception {
        return call(post(CONTACTS + "/" + id + "/verifications").content("""
                {"officialSourceId":"%s","outcome":"%s","checkedAt":"%s","validUntil":"%s","referenceNote":"Test"}
                """.formatted(source, outcome, checked, until)));
    }

    private ResultActions transition(UUID id, String pub, String mod, String verification) throws Exception {
        return call(put(CONTACTS + "/" + id + "/status").content("""
                {"publicationStatus":"%s","moderationStatus":"%s","verificationStatus":"%s","reason":"Test"}
                """.formatted(pub, mod, verification)));
    }

    private void publish(UUID id, UUID source) throws Exception {
        verify(id, source, "CONFIRMED", Instant.now().minusSeconds(10), Instant.now().plusSeconds(900))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));
        transition(id, "PUBLISHED", "APPROVED", "VERIFIED").andExpect(status().isOk());
        mvc.perform(get(PUBLIC + "/" + id)).andExpect(status().isOk());
    }

    private void hidden(UUID id) throws Exception {
        mvc.perform(get(PUBLIC + "/" + id)).andExpect(status().isNotFound());
        mvc.perform(get(PUBLIC + "?regionId=" + region)).andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    void allEightRoutesRequireAdmin() throws Exception {
        String user = "Bearer " + register().accessToken();
        String target = CONTACTS + "/" + UUID.randomUUID();
        for (var request : new MockHttpServletRequestBuilder[]{get(CONTACTS), post(CONTACTS), patch(target),
                post(target + "/verifications"), put(target + "/status"), get(SOURCES), post(SOURCES),
                patch(SOURCES + "/" + UUID.randomUUID())}) {
            mvc.perform(request).andExpect(status().isUnauthorized());
            mvc.perform(request.header("Authorization", user)).andExpect(status().isForbidden());
        }
    }

    @Test
    void sourceLifecycle() throws Exception {
        UUID id = create(SOURCES, SOURCE);
        call(patch(SOURCES + "/" + id).content("""
                {"isActive":false,"sourceUrl":null,"officialReference":"Edited"}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.isActive").value(false));
        call(get(SOURCES + "?active=false&size=1&sort=authority,desc")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].officialReference").value("Edited"))
                .andExpect(jsonPath("$.content[0].sourceUrl").doesNotExist());
        call(get(SOURCES + "?active=true")).andExpect(jsonPath("$.page.totalElements").value(0));
        verify(contact(), id, "CONFIRMED", Instant.now().minusSeconds(1), Instant.now().plusSeconds(90))
                .andExpect(status().isBadRequest());
    }

    @Test
    void duplicateSource() throws Exception {
        create(SOURCES, SOURCE);
        call(post(SOURCES).content(SOURCE)).andExpect(status().isConflict());
    }

    @Test
    void draftFiltersAndPagination() throws Exception {
        UUID id = contact();
        contact();
        hidden(id);
        call(get(CONTACTS + "?regionId=" + region + "&serviceId=" + service
                + "&publicationStatus=DRAFT&moderationStatus=PENDING&verificationStatus=UNVERIFIED&size=1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.hasNext").value(true))
                .andExpect(jsonPath("$.content[0].phoneNumber").value("NON-DIALABLE"));
        call(get(CONTACTS + "?sort=validUntil,asc&size=1&page=1")).andExpect(jsonPath("$.content.length()").value(1));
        call(get(CONTACTS + "?publicationStatus=PUBLISHED")).andExpect(jsonPath("$.page.totalElements").value(0));
        call(get(CONTACTS + "?regionId=" + UUID.randomUUID())).andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    void cannotForgeVerification() throws Exception {
        UUID id = contact();
        transition(id, "PUBLISHED", "APPROVED", "VERIFIED").andExpect(status().isConflict());
        transition(id, "PUBLISHED", "APPROVED", "UNVERIFIED").andExpect(status().isConflict());
        transition(id, "SUSPENDED", "PENDING", "UNVERIFIED").andExpect(status().isConflict());
        hidden(id);
    }

    @Test
    void publishSuspendAndAudit() throws Exception {
        UUID id = contact();
        publish(id, create(SOURCES, SOURCE));
        transition(id, "PUBLISHED", "REJECTED", "VERIFIED").andExpect(status().isConflict());
        transition(id, "SUSPENDED", "APPROVED", "VERIFIED").andExpect(status().isOk());
        hidden(id);
        assertEquals(4, db.queryForObject("""
                select count(*) from sos.emergency_contact_status_history
                where emergency_contact_id=? and changed_by_user_id=?
                """, Integer.class, id, actor));
        assertEquals(actor, db.queryForObject("""
                select checked_by_user_id from sos.emergency_contact_verifications where emergency_contact_id=?
                """, UUID.class, id));
        assertEquals(actor, db.queryForObject("select updated_by_user_id from sos.emergency_contacts where id=?", UUID.class, id));
        transition(id, "PUBLISHED", "APPROVED", "VERIFIED").andExpect(status().isOk());
        transition(id, "ARCHIVED", "APPROVED", "VERIFIED").andExpect(status().isOk());
        hidden(id);
    }

    @Test
    void changedNumberCannotReuseProof() throws Exception {
        UUID id = contact();
        UUID source = create(SOURCES, SOURCE);
        publish(id, source);
        call(patch(CONTACTS + "/" + id).content("{\"phoneNumber\":\"NOT-A-PHONE\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.verificationStatus").value("UNVERIFIED"));
        hidden(id);
        transition(id, "PUBLISHED", "APPROVED", "VERIFIED").andExpect(status().isConflict());
        verify(id, source, "CONFIRMED", Instant.now().minusSeconds(5), Instant.now().plusSeconds(900))
                .andExpect(status().isConflict());
        assertEquals(1, db.queryForObject("select count(*) from sos.emergency_contact_verifications where emergency_contact_id=?",
                Integer.class, id));
        verify(id, source, "CONFIRMED", Instant.now(), Instant.now().plusSeconds(900)).andExpect(status().isCreated());
        transition(id, "PUBLISHED", "APPROVED", "VERIFIED").andExpect(status().isOk());
    }

    @Test
    void scopeAndNullableCity() throws Exception {
        UUID id = contact();
        publish(id, create(SOURCES, SOURCE));
        call(patch(CONTACTS + "/" + id).content("{\"regionId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isBadRequest());
        call(patch(CONTACTS + "/" + id).content("{\"cityId\":null}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("UNVERIFIED"));
        hidden(id);
    }

    @Test
    void negativeOverridesAndCannotBeReplayed() throws Exception {
        UUID source = create(SOURCES, SOURCE);
        UUID id = contact();
        publish(id, source);
        verify(id, source, "NOT_CONFIRMED", Instant.now().minusSeconds(2), Instant.now().plusSeconds(900))
                .andExpect(status().isCreated());
        verify(id, source, "CONFIRMED", Instant.now().minusSeconds(4), Instant.now().plusSeconds(900))
                .andExpect(status().isConflict());
        hidden(id);
        assertEquals(2, db.queryForObject("select count(*) from sos.emergency_contact_verifications where emergency_contact_id=?",
                Integer.class, id));
    }

    @Test
    void revokedSourceAndReactivation() throws Exception {
        UUID source = create(SOURCES, SOURCE);
        UUID id = contact();
        publish(id, source);
        call(patch(SOURCES + "/" + source).content("{\"isActive\":false}")).andExpect(status().isOk());
        hidden(id);
        call(patch(SOURCES + "/" + source).content("{\"isActive\":true}")).andExpect(status().isOk());
        hidden(id);
    }

    @Test
    void expiredProofCannotPublish() throws Exception {
        UUID id = contact();
        UUID source = create(SOURCES, SOURCE);
        verify(id, source, "CONFIRMED", Instant.now().minusSeconds(60), Instant.now().minusSeconds(10))
                .andExpect(status().isBadRequest());
        db.update("""
                update sos.emergency_contacts set verification_status='VERIFIED',verified_at=now()-interval '2 days',
                valid_until=now()-interval '1 day' where id=?
                """, id);
        db.update("""
                insert into sos.emergency_contact_verifications(emergency_contact_id,official_source_id,outcome,checked_at,valid_until)
                values (?,?,'CONFIRMED',now()-interval '2 days',now()-interval '1 day')
                """, id, source);
        transition(id, "PUBLISHED", "APPROVED", "VERIFIED").andExpect(status().isConflict());
        hidden(id);
    }

    @Test
    void validationAndUnknownIds() throws Exception {
        UUID unknown = UUID.randomUUID();
        call(get(CONTACTS + "?sort=phoneNumber,asc")).andExpect(status().isBadRequest());
        call(get(SOURCES + "?size=51")).andExpect(status().isBadRequest());
        call(post(SOURCES).content("{\"sourceName\":\" \"}")).andExpect(status().isBadRequest());
        call(post(CONTACTS).content("{}")).andExpect(status().isBadRequest());
        call(patch(CONTACTS + "/" + unknown).content("{\"cityId\":null}")).andExpect(status().isNotFound());
        call(patch(SOURCES + "/" + unknown).content("{\"isActive\":false}")).andExpect(status().isNotFound());
        verify(contact(), unknown, "CONFIRMED", Instant.now(), Instant.now().plusSeconds(30))
                .andExpect(status().isNotFound());
    }

    @Test
    void publicationCannotPassAnUncommittedNumberChange() throws Exception {
        UUID id = contact();
        publish(id, create(SOURCES, SOURCE));
        call(patch(CONTACTS + "/" + id).content("{\"phoneNumber\":\"NEW-NON-DIALABLE\"}"))
                .andExpect(status().isOk());
        try (var workers = Executors.newSingleThreadExecutor()) {
            var competing = workers.submit(() -> transactions.executeWithoutResult(tx -> {
                db.execute("set local lock_timeout = '500ms'");
                writes.status(actor, id, new Status(Publication.PUBLISHED, Moderation.APPROVED,
                        Verification.VERIFIED, "Concurrent publication"));
            }));
            var failure = assertThrows(ExecutionException.class, () -> competing.get(5, TimeUnit.SECONDS));
            Throwable cause = failure;
            while (cause.getCause() != null) cause = cause.getCause();
            assertEquals("55P03", assertInstanceOf(java.sql.SQLException.class, cause).getSQLState());
        }
        hidden(id);
    }

    @Test
    void rollbackRemovesVerificationAndBothHistories() throws Exception {
        UUID key = UUID.randomUUID();
        try (var worker = Executors.newSingleThreadExecutor()) {
            UUID contactId = worker.submit(() -> transactions.execute(tx -> {
                db.update("insert into sos.users(id,email,password_hash) values (?,?,?)",
                        key, key + "@example.invalid", "NOT-A-HASH");
                db.update("insert into sos.regions(id,code) values (?, 'ROLLBACK-R')", key);
                db.update("insert into sos.emergency_services(id,code) values (?, 'ROLLBACK-S')", key);
                db.update("insert into sos.official_emergency_sources(id,source_name,authority) values (?,'Test','Test')", key);
                var input = new ContactWrite();
                input.serviceId = key;
                input.regionId = key;
                input.phoneNumber = "NOT-DIALABLE";
                UUID target = writes.contact(key, null, input).id();
                writes.verify(key, target, new Check(key, Outcome.CONFIRMED,
                        Instant.now().minusSeconds(10), Instant.now().plusSeconds(900), null));
                assertEquals(2, db.queryForObject("select count(*) from sos.emergency_contact_status_history where emergency_contact_id=?",
                        Integer.class, target));
                tx.setRollbackOnly();
                return target;
            })).get(8, TimeUnit.SECONDS);
            assertNotNull(contactId);
            assertEquals(0, db.queryForObject("""
                    select (select count(*) from sos.emergency_contacts where id=?)
                         + (select count(*) from sos.emergency_contact_verifications where emergency_contact_id=?)
                         + (select count(*) from sos.emergency_contact_status_history where emergency_contact_id=?)
                    """, Integer.class, contactId, contactId, contactId));
        }
    }

    @Test
    void concurrentWriterCannotEnterUntilRollback() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var second = new CountDownLatch(1);
        var request = new SourceWrite();
        request.sourceName = "Concurrency test";
        request.authority = "Test";
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> transactions.executeWithoutResult(tx -> {
                writes.source(actor, null, request);
                entered.countDown();
                try {
                    assertTrue(release.await(8, TimeUnit.SECONDS));
                } catch (InterruptedException ex) {
                    throw new AssertionError(ex);
                }
                tx.setRollbackOnly();
            }));
            assertTrue(entered.await(8, TimeUnit.SECONDS));
            var other = workers.submit(() -> transactions.executeWithoutResult(tx -> {
                second.countDown();
                writes.source(actor, null, request);
                tx.setRollbackOnly();
            }));
            assertTrue(second.await(8, TimeUnit.SECONDS));
            try {
                assertThrows(TimeoutException.class, () -> other.get(250, TimeUnit.MILLISECONDS));
            } finally {
                release.countDown();
            }
            first.get(8, TimeUnit.SECONDS);
            other.get(8, TimeUnit.SECONDS);
        }
    }
}
