package com.sos.backend.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sos.backend.exception.ApiException;
import com.sos.backend.report.dto.ReportCreateRequest;
import com.sos.backend.report.dto.ReportReviewRequest;
import com.sos.backend.report.dto.ReportTarget;
import com.sos.backend.report.dto.ReportTargetType;
import com.sos.backend.report.entity.ReportStatus;
import com.sos.backend.report.entity.ReportType;
import com.sos.backend.report.service.ReportService;
import com.sos.backend.security.AuthPrincipal;
import java.sql.Connection;
import java.util.Set;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** PostgreSQL integration tests isolated to sos_m4_test; run with -Dsos.integration=true. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:55432/sos_m4_test",
        "spring.datasource.username=sos_test",
        "spring.datasource.password=auth-test-only"
})
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "sos.integration", matches = "true")
class ReportPostgresIntegrationTest {
    private static final String M4_DATABASE_URL = "jdbc:postgresql://localhost:55432/sos_m4_test";

    @Autowired ReportService reports;
    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource dataSource;

    @BeforeEach
    void verifyDedicatedDatabase() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            assertEquals(M4_DATABASE_URL, connection.getMetaData().getURL(),
                    "Report integration tests must use sos_m4_test only.");
        }
    }

    @Test
    void flywayAppliedMigrationsV1ThroughV8AndHibernateValidatedTheSchema() {
        assertEquals(8, jdbc.queryForObject(
                "select count(*) from sos.flyway_schema_history "
                        + "where success = true and version in ('1','2','3','4','5','6','7','8')",
                Integer.class));
    }

    @Test
    void persistsReportWithOpenStatusAndInitialHistory() {
        AuthPrincipal reporter = createPrincipal("USER");
        UUID resourceId = createResource();

        var receipt = reports.createReport(reporter, createRequest(resourceId));

        assertEquals(ReportStatus.OPEN, receipt.status());
        assertEquals("OPEN", jdbc.queryForObject(
                "select status from sos.reports where id = ?", String.class, receipt.id()));
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from sos.report_status_history "
                        + "where report_id = ? and from_status is null and to_status = 'OPEN'",
                Integer.class, receipt.id()));
        assertEquals(reporter.userId(), jdbc.queryForObject(
                "select reported_by_user_id from sos.reports where id = ?", UUID.class, receipt.id()));
    }

    @Test
    void persistsInReviewAndResolvedTransitionsAndSetsResolvedAt() {
        AuthPrincipal reporter = createPrincipal("USER");
        AuthPrincipal admin = createPrincipal("ADMIN");
        UUID resourceId = createResource();
        var receipt = reports.createReport(reporter, createRequest(resourceId));

        reports.reviewReport(admin, receipt.id(), new ReportReviewRequest(ReportStatus.IN_REVIEW, null));
        var resolved = reports.reviewReport(admin, receipt.id(),
                new ReportReviewRequest(ReportStatus.RESOLVED, "Information vérifiée"));

        assertEquals(ReportStatus.RESOLVED, resolved.status());
        assertNotNull(jdbc.queryForObject(
                "select resolved_at from sos.reports where id = ?", java.time.OffsetDateTime.class, receipt.id()));
        assertEquals(3, jdbc.queryForObject(
                "select count(*) from sos.report_status_history where report_id = ?",
                Integer.class, receipt.id()));
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from sos.report_status_history "
                        + "where report_id = ? and from_status = 'OPEN' and to_status = 'IN_REVIEW'",
                Integer.class, receipt.id()));
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from sos.report_status_history "
                        + "where report_id = ? and from_status = 'IN_REVIEW' and to_status = 'RESOLVED'",
                Integer.class, receipt.id()));
    }

    @Test
    void persistsDismissedTransitionAndRefusesInvalidTransitions() {
        AuthPrincipal reporter = createPrincipal("USER");
        AuthPrincipal admin = createPrincipal("ADMIN");
        UUID resourceId = createResource();
        var receipt = reports.createReport(reporter, createRequest(resourceId));

        ApiException invalid = assertThrows(ApiException.class,
                () -> reports.reviewReport(admin, receipt.id(),
                        new ReportReviewRequest(ReportStatus.RESOLVED, "Clôture directe interdite")));
        assertEquals(HttpStatus.CONFLICT, invalid.getStatus());

        reports.reviewReport(admin, receipt.id(), new ReportReviewRequest(ReportStatus.IN_REVIEW, null));
        var dismissed = reports.reviewReport(admin, receipt.id(),
                new ReportReviewRequest(ReportStatus.DISMISSED, "Signalement non confirmé"));
        assertEquals(ReportStatus.DISMISSED, dismissed.status());
        assertNotNull(jdbc.queryForObject(
                "select resolved_at from sos.reports where id = ?", java.time.OffsetDateTime.class, receipt.id()));

        ApiException terminal = assertThrows(ApiException.class,
                () -> reports.reviewReport(admin, receipt.id(),
                        new ReportReviewRequest(ReportStatus.IN_REVIEW, null)));
        assertEquals(HttpStatus.CONFLICT, terminal.getStatus());
    }

    @Test
    void postgresRejectsInvalidReportForeignKeysAndBusinessConstraints() {
        AuthPrincipal reporter = createPrincipal("USER");
        UUID resourceId = createResource();

        assertThrows(DataAccessException.class, () -> jdbc.update(
                "insert into sos.reports (reported_by_user_id, resource_id, report_type) "
                        + "values (?, ?, 'OTHER')", UUID.randomUUID(), resourceId));
        assertThrows(DataAccessException.class, () -> jdbc.update(
                "insert into sos.reports (reported_by_user_id, resource_id, report_type) "
                        + "values (?, ?, 'OTHER')", reporter.userId(), UUID.randomUUID()));
        assertThrows(DataAccessException.class, () -> jdbc.update(
                "insert into sos.reports "
                        + "(reported_by_user_id, emergency_contact_id, report_type) "
                        + "values (?, ?, 'OTHER')", reporter.userId(), UUID.randomUUID()));
        assertThrows(DataAccessException.class, () -> jdbc.update(
                "insert into sos.reports (reported_by_user_id, report_type) values (?, 'OTHER')",
                reporter.userId()));
        assertThrows(DataAccessException.class, () -> jdbc.update(
                "insert into sos.reports (reported_by_user_id, resource_id, emergency_contact_id, report_type) "
                        + "values (?, ?, ?, 'OTHER')", reporter.userId(), resourceId, UUID.randomUUID()));
        assertThrows(DataAccessException.class, () -> jdbc.update(
                "insert into sos.reports (reported_by_user_id, resource_id, report_type) "
                        + "values (?, ?, 'INVALID')", reporter.userId(), resourceId));
        assertThrows(DataAccessException.class, () -> jdbc.update(
                "insert into sos.reports (reported_by_user_id, resource_id, report_type, status) "
                        + "values (?, ?, 'OTHER', 'RESOLVED')", reporter.userId(), resourceId));
    }

    @Test
    void postgresV7TriggerRejectsReportHistoryUpdateAndDelete() {
        AuthPrincipal reporter = createPrincipal("USER");
        var receipt = reports.createReport(reporter, createRequest(createResource()));
        UUID historyId = jdbc.queryForObject(
                "select id from sos.report_status_history where report_id = ?", UUID.class, receipt.id());

        assertThrows(DataAccessException.class, () -> jdbc.update(
                "update sos.report_status_history set reason = 'tampered' where id = ?", historyId));
        assertThrows(DataAccessException.class, () -> jdbc.update(
                "delete from sos.report_status_history where id = ?", historyId));
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from sos.report_status_history where id = ?", Integer.class, historyId));
    }

    @Test
    void failedHistoryInsertRollsBackReportStatusTransition() {
        AuthPrincipal reporter = createPrincipal("USER");
        AuthPrincipal admin = createPrincipal("ADMIN");
        var receipt = reports.createReport(reporter, createRequest(createResource()));
        String suffix = receipt.id().toString().replace("-", "");
        String function = "fn_m4_fail_report_history_" + suffix;
        String trigger = "trg_m4_fail_report_history_" + suffix;
        installHistoryFailureTrigger(function, trigger, receipt.id());

        try {
            assertThrows(RuntimeException.class,
                    () -> reports.reviewReport(admin, receipt.id(),
                            new ReportReviewRequest(ReportStatus.IN_REVIEW, null)));
        } finally {
            jdbc.execute("drop trigger if exists " + trigger + " on sos.report_status_history");
            jdbc.execute("drop function if exists sos." + function + "()");
        }

        assertEquals("OPEN", jdbc.queryForObject(
                "select status from sos.reports where id = ?", String.class, receipt.id()));
        assertNull(jdbc.queryForObject(
                "select resolved_at from sos.reports where id = ?", java.time.OffsetDateTime.class, receipt.id()));
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from sos.report_status_history "
                        + "where report_id = ? and to_status = 'OPEN'",
                Integer.class, receipt.id()));
    }

    private ReportCreateRequest createRequest(UUID resourceId) {
        return new ReportCreateRequest(
                new ReportTarget(ReportTargetType.RESOURCE, resourceId), ReportType.OTHER, null);
    }

    private AuthPrincipal createPrincipal(String role) {
        UUID userId = UUID.randomUUID();
        jdbc.update("insert into sos.users (id, email, password_hash, preferred_locale, status) "
                        + "values (?, ?, ?, 'fr-MA', 'ACTIVE')",
                userId, "m4-" + userId + "@integration.invalid", "integration-test-hash");
        return new AuthPrincipal(userId, null, Set.of(role));
    }

    private UUID createResource() {
        UUID regionId = UUID.randomUUID();
        UUID cityId = UUID.randomUUID();
        UUID resourceId = UUID.randomUUID();
        String code = "m4" + regionId.toString().replace("-", "").substring(0, 24);
        jdbc.update("insert into sos.regions (id, code) values (?, ?)", regionId, code);
        jdbc.update("insert into sos.cities (id, region_id, code) values (?, ?, ?)", cityId, regionId, code);
        jdbc.update("insert into sos.resources (id, city_id) values (?, ?)", resourceId, cityId);
        return resourceId;
    }

    private void installHistoryFailureTrigger(String function, String trigger, UUID reportId) {
        jdbc.execute(("""
                create function sos.%s() returns trigger language plpgsql as $$
                begin
                    if new.report_id = '%s'::uuid and new.to_status = 'IN_REVIEW' then
                        raise exception 'forced M4 report history failure';
                    end if;
                    return new;
                end;
                $$
                """).formatted(function, reportId));
        jdbc.execute("create constraint trigger " + trigger
                + " after insert on sos.report_status_history deferrable initially deferred for each row "
                + "execute function sos." + function + "()");
    }
}
