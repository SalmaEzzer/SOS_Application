package com.sos.backend.location.repository;

import com.sos.backend.exception.ApiException;
import com.sos.backend.location.dto.LocationTranslation;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class LocationWriter {
    private final JdbcTemplate db;

    public LocationWriter(JdbcTemplate db) {
        this.db = db;
    }

    public UUID region(UUID id, String code, Boolean active, List<LocationTranslation> names) {
        if (id == null) {
            id = db.queryForObject("""
                    insert into sos.regions(code, is_active) values (?, coalesce(?, true)) returning id
                    """, UUID.class, code, active);
        } else if (db.update("""
                update sos.regions set code=coalesce(?, code), is_active=coalesce(?, is_active),
                       updated_at=current_timestamp where id=?
                """, code, active, id) == 0) {
            throw missing();
        }
        for (var name : names) {
            db.update("""
                    insert into sos.region_translations(region_id, locale, name) values (?, ?, ?)
                    on conflict(region_id, locale) do update set name=excluded.name
                    """, id, name.locale().languageTag(), name.name().strip());
        }
        return id;
    }

    public UUID city(UUID id, UUID region, String code, Boolean active, List<LocationTranslation> names) {
        if (id == null) {
            id = db.queryForObject("""
                    insert into sos.cities(region_id, code, is_active)
                    values (?, ?, coalesce(?, true)) returning id
                    """, UUID.class, region, code, active);
        } else {
            // Serialize moves with concurrent foreign-key references to this city.
            UUID current = db.query("select region_id from sos.cities where id=? for update",
                    rs -> rs.next() ? rs.getObject(1, UUID.class) : null, id);
            if (current == null) throw missing();
            if (region != null && !region.equals(current) && Boolean.TRUE.equals(db.queryForObject("""
                    select exists(select 1 from sos.resources where city_id=?)
                        or exists(select 1 from sos.emergency_contacts where city_id=?)
                    """, Boolean.class, id, id))) {
                throw ApiException.conflict("Ville déjà rattachée à une ressource ou à un contact.");
            }
            db.update("""
                    update sos.cities set region_id=coalesce(?, region_id), code=coalesce(?, code),
                           is_active=coalesce(?, is_active), updated_at=current_timestamp where id=?
                    """, region, code, active, id);
        }
        for (var name : names) {
            db.update("""
                    insert into sos.city_translations(city_id, locale, name) values (?, ?, ?)
                    on conflict(city_id, locale) do update set name=excluded.name
                    """, id, name.locale().languageTag(), name.name().strip());
        }
        return id;
    }

    private ApiException missing() {
        return new ApiException(HttpStatus.NOT_FOUND, "Lieu introuvable.");
    }
}
