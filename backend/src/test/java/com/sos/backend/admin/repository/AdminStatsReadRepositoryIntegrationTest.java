package com.sos.backend.admin.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** Run only against the disposable PostgreSQL database with -Dsos.integration=true. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:${sos.test.port:55432}/sos_auth_test",
        "spring.datasource.username=sos_test",
        "spring.datasource.password=auth-test-only"
})
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "sos.integration", matches = "true")
@Transactional
class AdminStatsReadRepositoryIntegrationTest {
    private static final Instant AS_OF = Instant.parse("2026-12-17T12:00:00Z");

    @Autowired JdbcTemplate db;
    @Autowired AdminStatsReadRepository stats;

    @Test
    void aggregatesConfiguredResourceProposalReportAndEmergencyStatuses() {
        Map<String, Long> resourcesBefore = stats.resourcesByPublicationStatus();
        long proposalsBefore = stats.pendingProposals();
        long reportsBefore = stats.openReports();
        long contactsBefore = stats.emergencyContactsToVerify(AS_OF);

        UUID region = createRegion();
        UUID city = createCity(region);
        UUID user = createUser();
        UUID publishedResource = createResource(city, "PUBLISHED", "APPROVED", AS_OF.minusSeconds(60), null);
        createResource(city, "DRAFT", "PENDING", null, null);

        createProposal(user, "SUBMITTED");
        createProposal(user, "IN_REVIEW");
        createProposal(user, "WITHDRAWN");

        createReport(user, publishedResource, "OPEN", null);
        createReport(user, publishedResource, "IN_REVIEW", null);
        createReport(user, publishedResource, "RESOLVED", AS_OF.minusSeconds(1));

        UUID service = createEmergencyService();
        UUID activeSource = createOfficialSource(true);
        UUID inactiveSource = createOfficialSource(false);
        createContact(service, region, "UNVERIFIED", "DRAFT", null, null);
        createContact(service, region, "PENDING", "DRAFT", null, null);
        createContact(service, region, "EXPIRED", "DRAFT", null, null);

        Instant oldCheck = AS_OF.minusSeconds(3_600);
        UUID expiredContactDate = createContact(service, region, "VERIFIED", "DRAFT",
                oldCheck, AS_OF.minusSeconds(30));
        addVerification(expiredContactDate, activeSource, "CONFIRMED", oldCheck, AS_OF.plusSeconds(60), oldCheck);

        UUID expiredVerificationDate = createContact(service, region, "VERIFIED", "DRAFT",
                oldCheck, AS_OF.plusSeconds(3_600));
        addVerification(expiredVerificationDate, activeSource, "CONFIRMED", oldCheck,
                AS_OF.minusSeconds(30), oldCheck);

        UUID currentlyValid = createContact(service, region, "VERIFIED", "DRAFT",
                oldCheck, AS_OF.plusSeconds(3_600));
        addVerification(currentlyValid, activeSource, "CONFIRMED", oldCheck,
                AS_OF.plusSeconds(1_800), oldCheck);

        createContact(service, region, "VERIFIED", "DRAFT", oldCheck, AS_OF.plusSeconds(3_600));

        UUID tiedLatest = createContact(service, region, "VERIFIED", "DRAFT",
                oldCheck, AS_OF.plusSeconds(3_600));
        addVerification(tiedLatest, activeSource, "CONFIRMED", oldCheck,
                AS_OF.plusSeconds(1_800), oldCheck);
        addVerification(tiedLatest, activeSource, "CONFIRMED", oldCheck,
                AS_OF.plusSeconds(1_800), oldCheck);

        UUID contactExpiresAtBoundary = createContact(service, region, "VERIFIED", "DRAFT",
                oldCheck, AS_OF);
        addVerification(contactExpiresAtBoundary, activeSource, "CONFIRMED", oldCheck,
                AS_OF.plusSeconds(3_600), oldCheck);

        UUID proofExpiresAtBoundary = createContact(service, region, "VERIFIED", "DRAFT",
                oldCheck, AS_OF.plusSeconds(3_600));
        addVerification(proofExpiresAtBoundary, activeSource, "CONFIRMED", oldCheck, AS_OF, oldCheck);

        UUID latestNegativeProof = createContact(service, region, "VERIFIED", "DRAFT",
                oldCheck, AS_OF.plusSeconds(3_600));
        addVerification(latestNegativeProof, activeSource, "CONFIRMED", oldCheck,
                AS_OF.plusSeconds(2_400), oldCheck);
        addVerification(latestNegativeProof, activeSource, "NOT_CONFIRMED", oldCheck.plusSeconds(10),
                AS_OF.plusSeconds(1_800), oldCheck.plusSeconds(11));

        UUID inactiveSourceProof = createContact(service, region, "VERIFIED", "DRAFT",
                oldCheck, AS_OF.plusSeconds(3_600));
        addVerification(inactiveSourceProof, inactiveSource, "CONFIRMED", oldCheck,
                AS_OF.plusSeconds(1_800), oldCheck);

        UUID futureCheck = createContact(service, region, "VERIFIED", "DRAFT",
                oldCheck, AS_OF.plusSeconds(3_600));
        addVerification(futureCheck, activeSource, "CONFIRMED", AS_OF.plusSeconds(30),
                AS_OF.plusSeconds(60), AS_OF.plusSeconds(10));

        UUID futureContactVerificationDate = createContact(service, region, "VERIFIED", "DRAFT",
                AS_OF.plusSeconds(30), AS_OF.plusSeconds(3_600));
        addVerification(futureContactVerificationDate, activeSource, "CONFIRMED", oldCheck,
                AS_OF.plusSeconds(1_800), oldCheck);

        UUID inconsistentHistory = createContact(service, region, "VERIFIED", "DRAFT",
                oldCheck, AS_OF.plusSeconds(3_600));
        addVerification(inconsistentHistory, activeSource, "CONFIRMED", oldCheck,
                AS_OF.plusSeconds(1_800), oldCheck);
        addInconsistentStatusHistory(inconsistentHistory);

        UUID multipleProblems = createContact(service, region, "VERIFIED", "DRAFT",
                oldCheck, AS_OF.minusSeconds(30));
        addVerification(multipleProblems, inactiveSource, "NOT_CONFIRMED", oldCheck,
                AS_OF.minusSeconds(30), oldCheck);
        addInconsistentStatusHistory(multipleProblems);

        UUID tiedStatusHistory = createContact(service, region, "VERIFIED", "DRAFT",
                oldCheck, AS_OF.plusSeconds(3_600));
        addVerification(tiedStatusHistory, activeSource, "CONFIRMED", oldCheck,
                AS_OF.plusSeconds(1_800), oldCheck);
        Instant sameHistoryTime = AS_OF.minusSeconds(5);
        addStatusHistory(tiedStatusHistory, "DRAFT", "PENDING", "VERIFIED", sameHistoryTime);
        long countBeforeConflictingHistory = stats.emergencyContactsToVerify(AS_OF);
        addStatusHistory(tiedStatusHistory, "SUSPENDED", "APPROVED", "VERIFIED", sameHistoryTime);
        assertEquals(countBeforeConflictingHistory + 1L, stats.emergencyContactsToVerify(AS_OF));

        createContact(service, region, "UNVERIFIED", "ARCHIVED", null, null);

        Map<String, Long> resourcesAfter = stats.resourcesByPublicationStatus();
        assertEquals(resourcesBefore.getOrDefault("PUBLISHED", 0L) + 1L, resourcesAfter.get("PUBLISHED"));
        assertEquals(resourcesBefore.getOrDefault("DRAFT", 0L) + 1L, resourcesAfter.get("DRAFT"));
        assertEquals(proposalsBefore + 2L, stats.pendingProposals());
        assertEquals(reportsBefore + 2L, stats.openReports());
        assertEquals(contactsBefore + 16L, stats.emergencyContactsToVerify(AS_OF));
        assertEquals(1L, db.queryForObject("select count(*) from sos.emergency_contacts where id=?",
                Long.class, multipleProblems));
    }

    private UUID createRegion() {
        UUID id = UUID.randomUUID();
        db.update("insert into sos.regions(id, code) values (?, ?)", id, "st-" + id.toString().substring(0, 12));
        return id;
    }

    private UUID createCity(UUID region) {
        UUID id = UUID.randomUUID();
        db.update("insert into sos.cities(id, region_id, code) values (?, ?, ?)", id, region, "st-" + id.toString().substring(0, 12));
        return id;
    }

    private UUID createUser() {
        UUID id = UUID.randomUUID();
        db.update("insert into sos.users(id, email, password_hash) values (?, ?, ?)",
                id, id + "@example.test", "integration-test-hash");
        return id;
    }

    private UUID createResource(UUID city, String publication, String moderation, Instant publishedAt, Instant archivedAt) {
        UUID id = UUID.randomUUID();
        db.update("""
                insert into sos.resources(id, city_id, publication_status, moderation_status, published_at, archived_at)
                values (?, ?, ?, ?, ?, ?)
                """, id, city, publication, moderation, timestamp(publishedAt), timestamp(archivedAt));
        return id;
    }

    private void createProposal(UUID user, String status) {
        db.update("""
                insert into sos.resource_proposals(submitted_by_user_id, operation, proposed_data, moderation_status)
                values (?, 'CREATE', '{}'::jsonb, ?)
                """, user, status);
    }

    private void createReport(UUID user, UUID resource, String status, Instant resolvedAt) {
        db.update("""
                insert into sos.reports(reported_by_user_id, resource_id, report_type, status, resolved_at)
                values (?, ?, 'OTHER', ?, ?)
                """, user, resource, status, timestamp(resolvedAt));
    }

    private UUID createEmergencyService() {
        UUID id = UUID.randomUUID();
        db.update("insert into sos.emergency_services(id, code) values (?, ?)", id, "stats-" + id);
        return id;
    }

    private UUID createOfficialSource(boolean active) {
        UUID id = UUID.randomUUID();
        db.update("""
                insert into sos.official_emergency_sources(id, source_name, authority, is_active)
                values (?, ?, ?, ?)
                """, id, "Src-" + id.toString().substring(0, 12), "Auth-" + id.toString().substring(0, 12), active);
        return id;
    }

    private UUID createContact(UUID service, UUID region, String verification, String publication,
            Instant verifiedAt, Instant validUntil) {
        UUID id = UUID.randomUUID();
        db.update("""
                insert into sos.emergency_contacts(id, emergency_service_id, region_id, phone_number,
                    verification_status, publication_status, verified_at, valid_until, archived_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, id, service, region, "t-" + id.toString().substring(0, 12), verification, publication,
                timestamp(verifiedAt), timestamp(validUntil),
                "ARCHIVED".equals(publication) ? Timestamp.from(AS_OF.minusSeconds(60)) : null);
        return id;
    }

    private void addVerification(UUID contact, UUID source, String outcome, Instant checkedAt,
            Instant validUntil, Instant createdAt) {
        db.update("""
                insert into sos.emergency_contact_verifications(id, emergency_contact_id, official_source_id,
                    outcome, checked_at, valid_until, created_at)
                values (?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), contact, source, outcome, Timestamp.from(checkedAt),
                Timestamp.from(validUntil), Timestamp.from(createdAt));
    }

    private void addInconsistentStatusHistory(UUID contact) {
        addStatusHistory(contact, "SUSPENDED", "APPROVED", "VERIFIED", AS_OF);
    }

    private void addStatusHistory(UUID contact, String publication, String moderation,
            String verification, Instant changedAt) {
        db.update("""
                insert into sos.emergency_contact_status_history(emergency_contact_id,
                    to_publication_status, to_moderation_status, to_verification_status, changed_at)
                values (?, ?, ?, ?, ?)
                """, contact, publication, moderation, verification, Timestamp.from(changedAt));
    }

    private static Timestamp timestamp(Instant value) {
        return value == null ? null : Timestamp.from(value);
    }
}
