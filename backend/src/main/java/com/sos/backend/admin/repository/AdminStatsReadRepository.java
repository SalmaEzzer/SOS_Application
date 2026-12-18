package com.sos.backend.admin.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Read-only database aggregates for the Admin dashboard. */
@Repository
public class AdminStatsReadRepository {
    private static final String EMERGENCY_CONTACTS_TO_VERIFY = """
            with latest_verification as (
                select v.emergency_contact_id, v.id, v.outcome, v.checked_at, v.valid_until,
                       src.is_active as source_active
                from sos.emergency_contact_verifications v
                left join sos.official_emergency_sources src on src.id = v.official_source_id
                where not exists (
                    select 1
                    from sos.emergency_contact_verifications newer
                    where newer.emergency_contact_id = v.emergency_contact_id
                      and newer.id <> v.id
                      and (
                          newer.checked_at > v.checked_at
                          or (newer.checked_at = v.checked_at and newer.created_at >= v.created_at)
                      )
                )
            )
            select count(distinct c.id)
            from sos.emergency_contacts c
            left join latest_verification v on v.emergency_contact_id = c.id
            where c.publication_status <> 'ARCHIVED'
              and c.archived_at is null
              and (
                  c.verification_status in ('UNVERIFIED', 'PENDING', 'EXPIRED')
                  or (
                      c.verification_status = 'VERIFIED'
                      and (
                          c.valid_until is null
                          or c.verified_at is null
                          or c.verified_at > ?
                          or v.id is null
                          or v.outcome is distinct from 'CONFIRMED'
                          or v.source_active is distinct from true
                          or v.checked_at > ?
                          or v.valid_until is null
                          or least(c.valid_until, v.valid_until) <= ?
                          or exists (
                              select 1
                              from sos.emergency_contact_status_history h
                              where h.emergency_contact_id = c.id
                                and h.changed_at = (
                                    select max(last_event.changed_at)
                                    from sos.emergency_contact_status_history last_event
                                    where last_event.emergency_contact_id = c.id
                                )
                                and (
                                    h.to_publication_status <> c.publication_status
                                    or h.to_moderation_status <> c.moderation_status
                                    or h.to_verification_status <> c.verification_status
                                )
                          )
                      )
                  )
              )
            """;

    private final JdbcTemplate jdbc;

    public AdminStatsReadRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Long> resourcesByPublicationStatus() {
        return jdbc.query("""
                select publication_status, count(*)
                from sos.resources
                group by publication_status
                order by publication_status
                """, resultSet -> {
            Map<String, Long> counts = new LinkedHashMap<>();
            while (resultSet.next()) {
                counts.put(resultSet.getString(1), resultSet.getLong(2));
            }
            return counts;
        });
    }

    public long pendingProposals() {
        return jdbc.queryForObject("""
                select count(*)
                from sos.resource_proposals
                where moderation_status in ('SUBMITTED', 'IN_REVIEW')
                """, Long.class);
    }

    public long openReports() {
        return jdbc.queryForObject("""
                select count(*)
                from sos.reports
                where status in ('OPEN', 'IN_REVIEW')
                """, Long.class);
    }

    public long emergencyContactsToVerify(Instant asOf) {
        Timestamp instant = Timestamp.from(asOf);
        return jdbc.queryForObject(EMERGENCY_CONTACTS_TO_VERIFY, Long.class, instant, instant, instant);
    }
}
