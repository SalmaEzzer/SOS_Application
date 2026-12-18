package com.sos.backend.location.repository;

import com.sos.backend.location.entity.City;
import java.util.Optional;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface CityRepository extends Repository<City, UUID> {
    String ADMIN_SELECT = """
            select x.id as id, x.code as code, x.active as active, x.regionId as regionId,
                   fr.name as french, ar.name as arabic, coalesce(fr.name, ar.name, x.code) as name
            from City x
            left join CityTranslation fr on fr.id.cityId = x.id and fr.id.locale = 'fr-MA'
            left join CityTranslation ar on ar.id.cityId = x.id and ar.id.locale = 'ar-MA'
            """;

    @Query(ADMIN_SELECT + """
            where (:regionId is null or x.regionId = :regionId)
              and (:active is null or x.active = :active)
            """)
    Page<AdminLocationRow> listAdmin(UUID regionId, Boolean active, Pageable pageable);

    @Query(ADMIN_SELECT + " where x.id in :ids")
    List<AdminLocationRow> adminByIds(Collection<UUID> ids);

    @Query(ADMIN_SELECT + " where x.id = :id")
    AdminLocationRow adminById(UUID id);

    String SELECT_LOCALIZED = """
            select x.id as id, x.code as code, coalesce(tr.name, fr.name) as name,
                   coalesce(tr.id.locale, fr.id.locale) as language, x.regionId as regionId
            from City x
            left join CityTranslation tr on tr.id.cityId = x.id and tr.id.locale = :locale
            left join CityTranslation fr on fr.id.cityId = x.id and fr.id.locale = 'fr-MA'
            where x.active = true and (tr.name is not null or fr.name is not null)
            """;

    @Query(SELECT_LOCALIZED + " and x.regionId = :regionId")
    Page<CityRow> listActive(UUID regionId, String locale, Pageable pageable);

    interface CityRow extends LocalizedRow {
        UUID getRegionId();
    }

    @Query(SELECT_LOCALIZED + " and x.id in :ids")
    List<CityRow> activeByIds(Collection<UUID> ids, String locale);

    @Query(SELECT_LOCALIZED + " and x.id = :id")
    Optional<CityRow> findActive(UUID id, String locale);
}
