package com.sos.backend.nearby;

import com.sos.backend.location.dto.NearbySearchQuery;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

/**
 * PostgreSQL ranking over a trusted, pre-authorized CTE named eligible.
 * The catalogue supplies one row per public id, localized name, updated_at,
 * latitude, longitude and category_ids (uuid[]). Never use raw request SQL.
 */
final class NearbyRanking {
    record Hit(UUID id, double distanceKm) {}
    record Result(List<Hit> hits, long total) {}

    static Result search(NamedParameterJdbcOperations db, String eligibleCte,
                         Map<String, ?> catalogueParameters, NearbySearchQuery query) {
        String order = switch (query.sort()) {
            case "distanceKm,asc" -> "km asc";
            case "distanceKm,desc" -> "km desc";
            case "name,asc" -> "name asc";
            case "name,desc" -> "name desc";
            case "updatedAt,asc" -> "updated_at asc";
            case "updatedAt,desc" -> "updated_at desc";
            default -> throw new IllegalArgumentException("sort");
        };
        String sql = eligibleCte + """
                , measured as (
                    select id, name, updated_at,
                        2 * 6371.0088 * asin(sqrt(least(1.0, greatest(0.0,
                            power(sin(radians(latitude - :lat) / 2), 2)
                            + cos(radians(:lat)) * cos(radians(latitude))
                            * power(sin(radians(longitude - :lon) / 2), 2)
                        )))) as km
                    from eligible
                    where latitude between -90 and 90 and longitude between -180 and 180
                    and (cast(:category as uuid) is null or :category = any(category_ids))
                ), matches as (
                    select * from measured where km <= :radius
                ), page_rows as (
                    select * from matches order by %s, id limit :size offset :offset
                )
                select total, id, km from (select count(*) total from matches) totals
                left join page_rows on true order by %s, id
                """.formatted(order, order);
        var params = new MapSqlParameterSource()
                .addValue("lat", query.latitude().doubleValue())
                .addValue("lon", query.longitude().doubleValue())
                .addValue("category", query.categoryId())
                .addValue("radius", query.radiusKm().doubleValue())
                .addValue("size", query.size())
                .addValue("offset", (long) query.page() * query.size());
        if (catalogueParameters.keySet().stream().anyMatch(params::hasValue)) {
            throw new IllegalArgumentException("Conflicting catalogue and ranking parameters");
        }
        params.addValues(catalogueParameters);
        return db.query(sql, params, rs -> {
            var hits = new java.util.ArrayList<Hit>();
            long total = 0;
            while (rs.next()) {
                total = rs.getLong("total");
                var id = rs.getObject("id", UUID.class);
                if (id != null) hits.add(new Hit(id, rs.getDouble("km")));
            }
            return new Result(List.copyOf(hits), total);
        });
    }

    private NearbyRanking() {}
}
