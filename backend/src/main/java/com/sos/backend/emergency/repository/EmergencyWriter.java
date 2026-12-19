package com.sos.backend.emergency.repository;

import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.emergency.dto.EmergencyAdmin.*;
import com.sos.backend.exception.ApiException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class EmergencyWriter {
    private final JdbcTemplate db;

    public EmergencyWriter(JdbcTemplate db) { this.db = db; }

    // One transaction-scoped lock orders edits involving multiple sources and contacts.
    // Public reads use MVCC and never acquire this lock.
    public void lockWrites() {
        db.queryForObject("select pg_advisory_xact_lock(1936683825, 4)", Object.class);
    }

    private static final RowMapper<Source> SOURCE = (rs, n) -> new Source(rs.getObject("id", UUID.class),
            rs.getString("source_name"), rs.getString("authority"), rs.getString("source_url"),
            rs.getString("official_reference"), rs.getBoolean("is_active"), rs.getTimestamp("created_at").toInstant());

    public PageResponse<Source> sources(Boolean active, int page, int size, String sort) {
        long offset = (long) page * size;
        if (page < 0 || size < 1 || size > 50 || offset > Integer.MAX_VALUE
                || !sort.matches("(sourceName|authority),(asc|desc)")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Pagination ou tri invalide.");
        }
        String scope = " from sos.official_emergency_sources where (?::boolean is null or is_active=?)";
        String order = sort.startsWith("sourceName,") ? "source_name" : "authority";
        order += sort.endsWith(",desc") ? " desc" : " asc";
        long count = db.queryForObject("select count(*)" + scope, Long.class, active, active);
        var rows = db.query("select *" + scope + " order by " + order + ", id limit ? offset ?",
                SOURCE, active, active, size, offset);
        return new PageResponse<>(rows, new PageMetadata(page, size, count,
                Math.toIntExact((count + size - 1) / size), offset + size < count));
    }

    public Source source(UUID id) {
        return db.query("select * from sos.official_emergency_sources where id=? for update", SOURCE, id)
                .stream().findFirst().orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Source introuvable."));
    }

    public Source saveSource(UUID id, String name, String authority, String url, String reference, boolean active) {
        if (id == null) {
            return db.queryForObject("""
                    insert into sos.official_emergency_sources(source_name,authority,source_url,official_reference,is_active)
                    values (?,?,?,?,?) returning *
                    """, SOURCE, name, authority, url, reference, active);
        }
        return db.queryForObject("""
                update sos.official_emergency_sources set source_name=?, authority=?, source_url=?,
                  official_reference=?, is_active=?, updated_at=clock_timestamp() where id=? returning *
                """, SOURCE, name, authority, url, reference, active, id);
    }

    public List<UUID> verifiedBy(UUID source) {
        return db.queryForList("""
                select c.id from sos.emergency_contacts c where c.verification_status='VERIFIED'
                and exists (select 1 from sos.emergency_contact_verifications v
                  where v.emergency_contact_id=c.id and v.official_source_id=?
                    and v.checked_at=(select max(checked_at) from sos.emergency_contact_verifications
                                     where emergency_contact_id=c.id))
                order by c.id for update
                """, UUID.class, source);
    }

    public record State(UUID id, UUID service, UUID region, UUID city, String phone, Publication publication,
                        Moderation moderation, Verification verification, Instant verified, Instant until) {
        public Contact view() {
            return new Contact(id, phone, publication.name(), moderation.name(), verification.name(), until);
        }
    }

    private static Instant instant(Timestamp ts) { return ts == null ? null : ts.toInstant(); }
    private static Timestamp time(Instant value) { return value == null ? null : Timestamp.from(value); }

    public State contact(UUID id) {
        return db.query("select * from sos.emergency_contacts where id=? for update", (rs, n) ->
                new State(id, rs.getObject("emergency_service_id", UUID.class), rs.getObject("region_id", UUID.class),
                        rs.getObject("city_id", UUID.class), rs.getString("phone_number"),
                        Publication.valueOf(rs.getString("publication_status")),
                        Moderation.valueOf(rs.getString("moderation_status")),
                        Verification.valueOf(rs.getString("verification_status")),
                        instant(rs.getTimestamp("verified_at")), instant(rs.getTimestamp("valid_until"))), id)
                .stream().findFirst().orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Contact introuvable."));
    }

    public void validateScope(UUID service, UUID region, UUID city, boolean publishing) {
        if (db.queryForList("select id from sos.emergency_services where id=? and (not ? or is_active) for share",
                UUID.class, service, publishing).isEmpty()
                || db.queryForList("select id from sos.regions where id=? and (not ? or is_active) for share",
                UUID.class, region, publishing).isEmpty()
                || (city != null && db.queryForList("""
                select id from sos.cities where id=? and region_id=? and (not ? or is_active) for share
                """, UUID.class, city, region, publishing).isEmpty())) {
            throw new ApiException(publishing ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST,
                    "Service, région ou rattachement de ville invalide.");
        }
    }

    public State create(UUID service, UUID region, UUID city, String phone, UUID actor) {
        var id = db.queryForObject("""
                insert into sos.emergency_contacts(emergency_service_id,region_id,city_id,phone_number,
                    created_by_user_id,updated_by_user_id) values (?,?,?,?,?,?) returning id
                """, UUID.class, service, region, city, phone, actor, actor);
        State created = contact(id);
        history(null, created, actor, "Création");
        return created;
    }

    public State update(State before, State next, UUID actor, String reason) {
        db.update("""
                update sos.emergency_contacts set emergency_service_id=?, region_id=?, city_id=?, phone_number=?,
                    publication_status=?, moderation_status=?, verification_status=?, verified_at=?, valid_until=?,
                    published_at=case when ?='PUBLISHED' and publication_status<>'PUBLISHED' then clock_timestamp()
                                      else published_at end,
                    archived_at=case when ?='ARCHIVED' then coalesce(archived_at,clock_timestamp()) else null end,
                    updated_by_user_id=?, updated_at=clock_timestamp() where id=?
                """, next.service(), next.region(), next.city(), next.phone(), next.publication().name(),
                next.moderation().name(), next.verification().name(), time(next.verified()), time(next.until()),
                next.publication().name(), next.publication().name(), actor, before.id());
        history(before, next, actor, reason);
        return contact(before.id());
    }

    private void history(State before, State after, UUID actor, String reason) {
        db.update("""
                insert into sos.emergency_contact_status_history(emergency_contact_id,from_publication_status,
                    to_publication_status,from_moderation_status,to_moderation_status,from_verification_status,
                    to_verification_status,changed_by_user_id,reason,changed_at)
                values (?,?,?,?,?,?,?,?,?,clock_timestamp())
                """, after.id(), before == null ? null : before.publication().name(), after.publication().name(),
                before == null ? null : before.moderation().name(), after.moderation().name(),
                before == null ? null : before.verification().name(), after.verification().name(), actor, reason);
    }

    public Instant now() {
        return db.queryForObject("select clock_timestamp()", Timestamp.class).toInstant();
    }

    public boolean stale(UUID id, Instant checked) {
        return Boolean.TRUE.equals(db.queryForObject("""
                select exists(select 1 from sos.emergency_contact_verifications
                              where emergency_contact_id=? and checked_at>=?)
                    or exists(select 1 from sos.emergency_contact_status_history where emergency_contact_id=?
                              and from_verification_status is not null and to_verification_status='UNVERIFIED'
                              and changed_at>=?)
                """, Boolean.class, id, time(checked), id, time(checked)));
    }

    public UUID appendCheck(UUID id, Check check, UUID actor) {
        return db.queryForObject("""
                insert into sos.emergency_contact_verifications(emergency_contact_id,official_source_id,outcome,
                    checked_at,valid_until,checked_by_user_id,reference_note,created_at)
                values (?,?,?,?,?,?,?,clock_timestamp()) returning id
                """, UUID.class, id, check.officialSourceId(), check.outcome().name(), time(check.checkedAt()),
                time(check.validUntil()), actor, check.referenceNote());
    }

    public boolean validProof(State state) {
        return Boolean.TRUE.equals(db.queryForObject("""
                select count(*)=1 and bool_and(v.outcome='CONFIRMED' and s.is_active
                    and v.checked_at=? and v.checked_at<=clock_timestamp()
                    and v.valid_until>clock_timestamp() and ?::timestamptz>clock_timestamp())
                from sos.emergency_contact_verifications v
                join sos.official_emergency_sources s on s.id=v.official_source_id
                where v.emergency_contact_id=? and v.checked_at=(
                    select max(checked_at) from sos.emergency_contact_verifications where emergency_contact_id=?)
                """, Boolean.class, time(state.verified()), time(state.until()), state.id(), state.id()));
    }
}
