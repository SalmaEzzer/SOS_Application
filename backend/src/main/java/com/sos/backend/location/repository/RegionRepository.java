package com.sos.backend.location.repository;

import com.sos.backend.location.entity.Region;
import java.util.List;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface RegionRepository extends Repository<Region, UUID> {
    String ADMIN_SELECT = """
            select x.id as id, x.code as code, x.active as active, null as regionId,
                   fr.name as french, ar.name as arabic, coalesce(fr.name, ar.name, x.code) as name
            from Region x
            left join RegionTranslation fr on fr.id.regionId = x.id and fr.id.locale = 'fr-MA'
            left join RegionTranslation ar on ar.id.regionId = x.id and ar.id.locale = 'ar-MA'
            """;

    @Query(ADMIN_SELECT)
    Page<AdminLocationRow> listAdmin(Pageable pageable);

    @Query(ADMIN_SELECT + " where x.id in :ids")
    List<AdminLocationRow> adminByIds(Collection<UUID> ids);

    @Query(ADMIN_SELECT + " where x.id = :id")
    AdminLocationRow adminById(UUID id);

    boolean existsById(UUID id);

    String SELECT_LOCALIZED = """
            select x.id as id, x.code as code, coalesce(tr.name, fr.name) as name,
                   coalesce(tr.id.locale, fr.id.locale) as language
            from Region x
            left join RegionTranslation tr on tr.id.regionId = x.id and tr.id.locale = :locale
            left join RegionTranslation fr on fr.id.regionId = x.id and fr.id.locale = 'fr-MA'
            where x.active = true and (tr.name is not null or fr.name is not null)
            """;

    @Query(SELECT_LOCALIZED + " order by name, x.id")
    List<LocalizedRow> listActive(String locale);

    @Query(SELECT_LOCALIZED + " and x.id in :ids")
    List<LocalizedRow> activeByIds(Collection<UUID> ids, String locale);

    @Query(SELECT_LOCALIZED + " and x.id = :id")
    java.util.Optional<LocalizedRow> findActive(UUID id, String locale);
}
