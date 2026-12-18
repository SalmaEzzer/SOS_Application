package com.sos.backend.nearby;

import com.sos.backend.common.SupportedLocale;
import com.sos.backend.location.dto.NearbySearchQuery;
import com.sos.backend.resource.entity.Resource;
import com.sos.backend.resource.entity.ResourceTranslation;
import com.sos.backend.resource.service.PublicResourceService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Public filtering and unrounded kilometres are evaluated by PostgreSQL before paging. */
@Repository
public class NearbyRanking {
    private final EntityManager em;

    public NearbyRanking(EntityManager em) {
        this.em = em;
    }

    record Result(List<Resource> resources, Map<UUID, Double> distances, long total) {}

    Result search(NearbySearchQuery input, SupportedLocale locale) {
        var cb = em.getCriteriaBuilder();
        var count = cb.createQuery(Long.class);
        var counted = count.from(Resource.class);
        restrict(input, counted, count, cb);
        long total = em.createQuery(count.select(cb.count(counted))).getSingleResult();
        long offset = (long) input.page() * input.size();
        if (offset >= total) return new Result(List.of(), Map.of(), total);

        var page = cb.createTupleQuery();
        var root = page.from(Resource.class);
        var km = restrict(input, root, page, cb);
        Expression<?> sort = switch (input.sort().split(",")[0]) {
            case "name" -> localizedName(root, locale, cb);
            case "updatedAt" -> root.get("updatedAt");
            default -> km;
        };
        page.select(cb.tuple(root.get("id"), km));
        page.orderBy(input.sort().endsWith(",desc") ? cb.desc(sort) : cb.asc(sort), cb.asc(root.get("id")));
        var distances = new LinkedHashMap<UUID, Double>();
        for (Tuple row : em.createQuery(page).setFirstResult(Math.toIntExact(offset))
                .setMaxResults(input.size()).getResultList()) {
            distances.put(row.get(0, UUID.class), row.get(1, Double.class));
        }
        // Fetch only this page. Separate joins avoid multiplying hours by contacts and categories.
        var ids = distances.keySet();
        var byId = new java.util.HashMap<UUID, Resource>();
        for (var resource : em.createQuery("""
                select r from Resource r join fetch r.city left join fetch r.translations
                where r.id in :ids
                """, Resource.class).setParameter("ids", ids).getResultList()) {
            byId.put(resource.getId(), resource);
        }
        for (String path : List.of("categories c left join fetch c.translations", "contacts", "openingHours")) {
            em.createQuery("select r from Resource r left join fetch r." + path + " where r.id in :ids",
                    Resource.class).setParameter("ids", ids).getResultList();
        }
        return new Result(ids.stream().map(byId::get).toList(), distances, total);
    }

    private Expression<Double> restrict(NearbySearchQuery input, Root<Resource> root,
                                        CriteriaQuery<?> query, CriteriaBuilder cb) {
        var visible = PublicResourceService.publicVisibilitySpec().toPredicate(root, query, cb);
        var lat = cb.toDouble(root.get("latitude"));
        var lon = cb.toDouble(root.get("longitude"));
        var km = distance(cb, lat, lon, input.latitude().doubleValue(), input.longitude().doubleValue());
        var category = input.categoryId() == null ? cb.conjunction()
                : cb.equal(root.join("categories").get("id"), input.categoryId());
        query.where(visible, category, cb.between(lat, -90d, 90d), cb.between(lon, -180d, 180d),
                cb.le(km, input.radiusKm().doubleValue()));
        return km;
    }

    private Expression<String> localizedName(Root<Resource> root, SupportedLocale locale, CriteriaBuilder cb) {
        Join<Resource, ResourceTranslation> fr = root.join("translations", JoinType.LEFT);
        Join<Resource, ResourceTranslation> ar = root.join("translations", JoinType.LEFT);
        fr.on(cb.equal(fr.get("locale"), "fr-MA"));
        ar.on(cb.equal(ar.get("locale"), "ar-MA"));
        return locale == SupportedLocale.AR_MA
                ? cb.coalesce(ar.<String>get("name"), fr.get("name"))
                : cb.coalesce(fr.<String>get("name"), ar.get("name"));
    }

    private Expression<Double> distance(CriteriaBuilder cb, Expression<Double> lat, Expression<Double> lon,
                                        double originLat, double originLon) {
        var dy = cb.function("sin", Double.class, cb.prod(cb.diff(lat, originLat), Math.PI / 360));
        var dx = cb.function("sin", Double.class, cb.prod(cb.diff(lon, originLon), Math.PI / 360));
        var weight = cb.prod(cb.function("cos", Double.class, cb.prod(lat, Math.PI / 180)), Math.cos(Math.toRadians(originLat)));
        var h = cb.sum(cb.prod(dy, dy), cb.prod(weight, cb.prod(dx, dx)));
        var bounded = cb.function("least", Double.class, cb.literal(1d),
                cb.function("greatest", Double.class, cb.literal(0d), h));
        return cb.prod(cb.function("asin", Double.class, cb.sqrt(bounded)), 2 * 6371.0088);
    }
}
