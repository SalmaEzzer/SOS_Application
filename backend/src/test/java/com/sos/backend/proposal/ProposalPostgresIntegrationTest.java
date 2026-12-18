package com.sos.backend.proposal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sos.backend.exception.ApiException;
import com.sos.backend.proposal.dto.ProposalCreateRequest;
import com.sos.backend.proposal.dto.ProposalDecision;
import com.sos.backend.proposal.dto.ProposalReviewRequest;
import com.sos.backend.proposal.entity.ProposalOperation;
import com.sos.backend.proposal.entity.ProposalStatus;
import com.sos.backend.proposal.service.ProposalService;
import com.sos.backend.security.AuthPrincipal;
import java.sql.Connection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;

/** PostgreSQL integration tests isolated to sos_m4_test; run with -Dsos.integration=true. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:55432/sos_m4_test",
        "spring.datasource.username=sos_test",
        "spring.datasource.password=auth-test-only"
})
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "sos.integration", matches = "true")
class ProposalPostgresIntegrationTest {
    private static final String M4_DATABASE_URL = "jdbc:postgresql://localhost:55432/sos_m4_test";

    @Autowired ProposalService proposals;
    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource dataSource;

    @BeforeEach
    void verifyDedicatedDatabase() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            assertEquals(M4_DATABASE_URL, connection.getMetaData().getURL(),
                    "Proposal integration tests must use sos_m4_test only.");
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
    void persistsCreateProposalAsJsonbWithInitialSubmittedHistory() {
        AuthPrincipal author = createPrincipal("USER");

        var response = proposals.submitProposal(author, createRequest());

        assertEquals(ProposalStatus.SUBMITTED, response.moderationStatus());
        assertEquals("object", jdbc.queryForObject(
                "select jsonb_typeof(proposed_data) from sos.resource_proposals where id = ?",
                String.class, response.id()));
        assertEquals("{}", jdbc.queryForObject(
                "select proposed_data::text from sos.resource_proposals where id = ?",
                String.class, response.id()));
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from sos.resource_proposal_status_history "
                        + "where proposal_id = ? and from_status is null and to_status = 'SUBMITTED'",
                Integer.class, response.id()));
    }

    @Test
    void persistsInReviewAndAcceptedTransitionsWithHistory() {
        AuthPrincipal author = createPrincipal("USER");
        AuthPrincipal admin = createPrincipal("ADMIN");
        var proposal = proposals.submitProposal(author, createRequest());

        proposals.markInReview(admin, proposal.id(), "Revue commencée");
        var accepted = proposals.reviewProposal(admin, proposal.id(),
                new ProposalReviewRequest(ProposalDecision.ACCEPTED, "Proposition acceptée", null));

        assertEquals(ProposalStatus.ACCEPTED, accepted.moderationStatus());
        assertEquals(3, jdbc.queryForObject(
                "select count(*) from sos.resource_proposal_status_history where proposal_id = ?",
                Integer.class, proposal.id()));
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from sos.resource_proposal_status_history "
                        + "where proposal_id = ? and from_status = 'SUBMITTED' and to_status = 'IN_REVIEW'",
                Integer.class, proposal.id()));
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from sos.resource_proposal_status_history "
                        + "where proposal_id = ? and from_status = 'IN_REVIEW' and to_status = 'ACCEPTED'",
                Integer.class, proposal.id()));
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from sos.resource_proposals "
                        + "where id = ? and reviewed_by_user_id = ? and reviewed_at is not null",
                Integer.class, proposal.id(), admin.userId()));
    }

    @Test
    void persistsRejectedTransitionAndRefusesInvalidTransitions() {
        AuthPrincipal author = createPrincipal("USER");
        AuthPrincipal admin = createPrincipal("ADMIN");
        var proposal = proposals.submitProposal(author, createRequest());

        ApiException notInReview = assertThrows(ApiException.class,
                () -> proposals.reviewProposal(admin, proposal.id(),
                        new ProposalReviewRequest(ProposalDecision.REJECTED, "Motif de rejet", null)));
        assertEquals(HttpStatus.CONFLICT, notInReview.getStatus());

        proposals.markInReview(admin, proposal.id(), "Revue commencée");
        var rejected = proposals.reviewProposal(admin, proposal.id(),
                new ProposalReviewRequest(ProposalDecision.REJECTED, "Données insuffisantes", null));
        assertEquals(ProposalStatus.REJECTED, rejected.moderationStatus());

        ApiException terminal = assertThrows(ApiException.class,
                () -> proposals.markInReview(admin, proposal.id(), "Nouvelle revue interdite"));
        assertEquals(HttpStatus.CONFLICT, terminal.getStatus());
    }

    @Test
    void postgresRejectsInvalidProposalForeignKeysAndBusinessConstraints() {
        AuthPrincipal author = createPrincipal("USER");
        UUID resourceId = createResource();

        assertThrows(DataAccessException.class, () -> jdbc.update(
                "insert into sos.resource_proposals (submitted_by_user_id, operation, proposed_data) "
                        + "values (?, 'CREATE', '{}'::jsonb)", UUID.randomUUID()));
        assertThrows(DataAccessException.class, () -> jdbc.update(
                "insert into sos.resource_proposals "
                        + "(submitted_by_user_id, operation, target_resource_id, proposed_data) "
                        + "values (?, 'CREATE', ?, '{}'::jsonb)", author.userId(), resourceId));
        assertThrows(DataAccessException.class, () -> jdbc.update(
                "insert into sos.resource_proposals (submitted_by_user_id, operation, proposed_data) "
                        + "values (?, 'CREATE', '[]'::jsonb)", author.userId()));
        assertThrows(DataAccessException.class, () -> jdbc.update(
                "insert into sos.resource_proposals "
                        + "(submitted_by_user_id, operation, proposed_data, schema_version) "
                        + "values (?, 'CREATE', '{}'::jsonb, 0)", author.userId()));
        assertThrows(DataAccessException.class, () -> jdbc.update(
                "insert into sos.resource_proposals "
                        + "(submitted_by_user_id, operation, proposed_data, moderation_status) "
                        + "values (?, 'CREATE', '{}'::jsonb, 'UNKNOWN')", author.userId()));
    }

    @Test
    void postgresV7TriggerRejectsProposalHistoryUpdateAndDelete() {
        AuthPrincipal author = createPrincipal("USER");
        var proposal = proposals.submitProposal(author, createRequest());
        UUID historyId = jdbc.queryForObject(
                "select id from sos.resource_proposal_status_history where proposal_id = ?",
                UUID.class, proposal.id());

        assertThrows(DataAccessException.class, () -> jdbc.update(
                "update sos.resource_proposal_status_history set reason = 'tampered' where id = ?", historyId));
        assertThrows(DataAccessException.class, () -> jdbc.update(
                "delete from sos.resource_proposal_status_history where id = ?", historyId));
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from sos.resource_proposal_status_history where id = ?", Integer.class, historyId));
    }

    @Test
    void failedHistoryInsertRollsBackProposalStatusTransition() {
        AuthPrincipal author = createPrincipal("USER");
        AuthPrincipal admin = createPrincipal("ADMIN");
        var proposal = proposals.submitProposal(author, createRequest());
        String suffix = proposal.id().toString().replace("-", "");
        String function = "fn_m4_fail_proposal_history_" + suffix;
        String trigger = "trg_m4_fail_proposal_history_" + suffix;
        installHistoryFailureTrigger(function, trigger, proposal.id());

        try {
            assertThrows(RuntimeException.class,
                    () -> proposals.markInReview(admin, proposal.id(), "Le test force un échec d'audit"));
        } finally {
            jdbc.execute("drop trigger if exists " + trigger + " on sos.resource_proposal_status_history");
            jdbc.execute("drop function if exists sos." + function + "()");
        }

        assertEquals("SUBMITTED", jdbc.queryForObject(
                "select moderation_status from sos.resource_proposals where id = ?", String.class, proposal.id()));
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from sos.resource_proposal_status_history "
                        + "where proposal_id = ? and to_status = 'SUBMITTED'",
                Integer.class, proposal.id()));
    }

    private ProposalCreateRequest createRequest() {
        return new ProposalCreateRequest(ProposalOperation.CREATE, null, null, (short) 1, Map.of());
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

    private void installHistoryFailureTrigger(String function, String trigger, UUID proposalId) {
        jdbc.execute(("""
                create function sos.%s() returns trigger language plpgsql as $$
                begin
                    if new.proposal_id = '%s'::uuid and new.to_status = 'IN_REVIEW' then
                        raise exception 'forced M4 proposal history failure';
                    end if;
                    return new;
                end;
                $$
                """).formatted(function, proposalId));
        jdbc.execute("create constraint trigger " + trigger
                + " after insert on sos.resource_proposal_status_history deferrable initially deferred for each row "
                + "execute function sos." + function + "()");
    }
}
