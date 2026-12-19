package com.sos.backend.emergency.repository;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
public class EmergencyRepository {
    private final EntityManager em;

    public EmergencyRepository(EntityManager em) {
        this.em = em;
    }

    public record ServiceRow(UUID id, String code, String name, String description, String language) {}

    private static final String SERVICE_FIELDS = """
            s.id, s.code, coalesce(st.name, sf.name),
            case when st.name is null then sf.description else st.description end,
            coalesce(st.id.locale, sf.id.locale)
            """;
    private static final String TRANSLATIONS = """
            left join EmergencyServiceTranslation st on st.id.emergencyServiceId = s.id and st.id.locale = :locale
            left join EmergencyServiceTranslation sf on sf.id.emergencyServiceId = s.id and sf.id.locale = 'fr-MA'
            """;

    public List<ServiceRow> services(String locale) {
        return em.createQuery("select " + SERVICE_FIELDS + " from EmergencyService s " + TRANSLATIONS + """
                where s.isActive = true and coalesce(st.name, sf.name) is not null
                order by coalesce(st.name, sf.name), s.id
                """, ServiceRow.class).setParameter("locale", locale).getResultList();
    }

    public record ContactRow(UUID id, UUID serviceId, String serviceCode, String serviceName,
            String description, String serviceLanguage, UUID regionId, String regionCode, String regionName,
            String regionLanguage, UUID cityId, String cityCode, String cityName, String cityLanguage,
            String phone, String publication, String verification, Instant verifiedAt, Instant validUntil,
            String source, String authority, String url) {}

    private static final String SELECT = "select c.id, " + SERVICE_FIELDS + """
            , r.id, r.code, coalesce(rt.name, rf.name), coalesce(rt.id.locale, rf.id.locale),
            city.id, city.code, coalesce(ct.name, cf.name), coalesce(ct.id.locale, cf.id.locale),
            c.phoneNumber, c.publicationStatus, c.verificationStatus, c.verifiedAt,
            least(c.validUntil, v.validUntil), src.sourceName, src.authority, src.sourceUrl
            """;

    // Never filter the history by outcome or source before selecting the latest check.
    // If the latest timestamps are indistinguishable, do not guess which check won.
    private static final String VISIBLE = """
            from EmergencyContact c
            join EmergencyService s on s.id = c.emergencyServiceId and s.isActive = true
            """ + TRANSLATIONS + """
            join Region r on r.id = c.regionId and r.active = true
            left join RegionTranslation rt on rt.id.regionId = r.id and rt.id.locale = :locale
            left join RegionTranslation rf on rf.id.regionId = r.id and rf.id.locale = 'fr-MA'
            left join City city on city.id = c.cityId and city.regionId = r.id and city.active = true
            left join CityTranslation ct on ct.id.cityId = city.id and ct.id.locale = :locale
            left join CityTranslation cf on cf.id.cityId = city.id and cf.id.locale = 'fr-MA'
            join EmergencyContactVerification v on v.emergencyContactId = c.id
            join OfficialEmergencySource src on src.id = v.officialSourceId and src.isActive = true
            where c.publicationStatus = 'PUBLISHED' and c.moderationStatus = 'APPROVED'
              and c.verificationStatus = 'VERIFIED' and c.archivedAt is null
              and c.publishedAt <= :now and c.verifiedAt <= :now and c.validUntil > :now
              and v.outcome = 'CONFIRMED' and v.checkedAt <= :now and v.validUntil > :now
              and not exists (select 1 from EmergencyContactStatusHistory h
                    where h.emergencyContactId = c.id
                      and h.changedAt = (select max(lastEvent.changedAt) from EmergencyContactStatusHistory lastEvent
                                         where lastEvent.emergencyContactId = c.id)
                      and (h.toPublicationStatus <> c.publicationStatus
                        or h.toModerationStatus <> c.moderationStatus
                        or h.toVerificationStatus <> c.verificationStatus))
              and not exists (select 1 from EmergencyContactVerification newer
                    where newer.emergencyContactId = c.id and newer.id <> v.id
                      and (newer.checkedAt > v.checkedAt or
                          (newer.checkedAt = v.checkedAt and newer.createdAt >= v.createdAt)))
              and coalesce(st.name, sf.name) is not null
              and coalesce(rt.name, rf.name) is not null
              and (c.cityId is null or coalesce(ct.name, cf.name) is not null)
            """;

    public java.util.Optional<ContactRow> contact(UUID id, String locale) {
        return em.createQuery(SELECT + VISIBLE + " and c.id = :id", ContactRow.class)
                .setParameter("now", Instant.now()).setParameter("locale", locale)
                .setParameter("id", id).getResultList().stream().findFirst();
    }

    public Page<ContactRow> contacts(UUID region, UUID city, UUID service, String locale, Pageable page) {
        String scope = VISIBLE + " and r.id = :region"
                + (city == null ? "" : " and city.id = :city")
                + (service == null ? "" : " and s.id = :service");
        var order = page.getSort().iterator().next();
        String field = order.getProperty().equals("createdAt") ? "c.createdAt" : "least(c.validUntil, v.validUntil)";
        String sort = " order by " + field + (order.isAscending() ? " asc" : " desc") + ", c.id";
        var data = em.createQuery(SELECT + scope + sort, ContactRow.class);
        var total = em.createQuery("select count(c.id) " + scope, Long.class);
        Instant now = Instant.now();
        for (var query : List.of(data, total)) {
            query.setParameter("now", now).setParameter("locale", locale).setParameter("region", region);
            if (city != null) query.setParameter("city", city);
            if (service != null) query.setParameter("service", service);
        }
        var rows = data.setFirstResult(Math.toIntExact(page.getOffset())).setMaxResults(page.getPageSize())
                .getResultList();
        return new PageImpl<>(rows, page, total.getSingleResult());
    }
}
