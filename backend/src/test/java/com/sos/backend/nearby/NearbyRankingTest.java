package com.sos.backend.nearby;

import com.sos.backend.location.dto.NearbySearchQuery;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named = "sos.integration", matches = "true")
class NearbyRankingTest {
    private static final String CATEGORY = "00000000-0000-0000-0000-000000000001";
    private static final String INPUT = """
            with eligible as (
                select lpad(n::text, 32, '0')::uuid id, latitude, longitude,
                       case when n = 1 then 'Z' else 'A' end as name, n as updated_at,
                       case when n = 2 then array['00000000-0000-0000-0000-000000000001'::uuid]
                            else array[]::uuid[] end as category_ids
                from (values (2,0,0), (1,0,0), (3,0,0.001), (4,null,0), (5,0,null),
                             (6,0,-179.9999), (7,90,175), (8,91,0), (9,0,181), (10,0,1))
                     p(n,latitude,longitude) where n <> :excludedId
            )
            """;
    private final NamedParameterJdbcTemplate db = new NamedParameterJdbcTemplate(
            new DriverManagerDataSource("jdbc:postgresql://localhost:"
                    + Integer.getInteger("sos.test.port", 55432) + "/sos_auth_test",
                    "sos_test", "auth-test-only"));

    private NearbyRanking.Result page(String sort, String category, int index) {
        return NearbyRanking.search(db, INPUT, Map.of("excludedId", 0), NearbySearchQuery.parse("0", "0", "100",
                category, Integer.toString(index), "1", sort));
    }

    @Test void orderAndTotals() {
        var first = page(null, null, 0);
        assertEquals(3, first.total());
        assertEquals(new NearbyRanking.Hit(new UUID(0, 1), 0), first.hits().getFirst());
        assertEquals(new UUID(0, 2), page(null, null, 1).hits().getFirst().id());
        var distant = page("distanceKm,desc", null, 0);
        assertEquals(0.111195, distant.hits().getFirst().distanceKm(), 0.000001);
        var beyond = page(null, null, Integer.MAX_VALUE);
        assertEquals(3, beyond.total());
        assertTrue(beyond.hits().isEmpty());
    }

    @Test void categoryBeforePagingAndEmpty() {
        assertEquals(1, page(null, CATEGORY, 0).total());
        assertEquals(new UUID(0, 2), page(null, CATEGORY, 0).hits().getFirst().id());
        assertEquals(0, page(null, new UUID(0, 8).toString(), 0).total());
    }

    @Test void otherSorts() {
        assertEquals(new UUID(0, 2), page("name,asc", null, 0).hits().getFirst().id());
        assertEquals(new UUID(0, 1), page("name,desc", null, 0).hits().getFirst().id());
        assertEquals(new UUID(0, 3), page("updatedAt,desc", null, 0).hits().getFirst().id());
        assertEquals(new UUID(0, 1), page("updatedAt,asc", null, 0).hits().getFirst().id());
    }

    @Test void minimumRadiusPolesAndAntimeridian() {
        for (String[] point : new String[][] {{"0","0","2"}, {"90","-5","1"}, {"0","180","1"}, {"-90","0","0"}}) {
            var result = NearbyRanking.search(db, INPUT, Map.of("excludedId", 0), NearbySearchQuery.parse(
                    point[0], point[1], "0.1", null, null, null, null));
            assertEquals(Integer.parseInt(point[2]), result.total());
        }
    }

    @Test void catalogueExclusionsPrecedeCountAndLimit() {
        var result = NearbyRanking.search(db, INPUT, Map.of("excludedId", 1),
                NearbySearchQuery.parse("0", "0", "100", null, null, "1", null));
        assertEquals(2, result.total());
        assertEquals(new UUID(0, 2), result.hits().getFirst().id());
    }

    @Test void rankingCannotOverrideCatalogueParameters() {
        var query = NearbySearchQuery.parse("0", "0", "1", null, null, null, null);
        for (var key : new String[]{"lat", "lon", "category", "radius", "size", "offset"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> NearbyRanking.search(db, INPUT, Map.of(key, 7), query));
        }
    }

    @Test void radiusUsesUnroundedDistanceAndPageTiesAreStable() {
        // One thousandth of a degree at the equator is about 0.11119508 km.
        for (var radius : new String[]{"0.111195", "0.111196"}) {
            var query = NearbySearchQuery.parse("0", "0", radius, null, "0", "50", "distanceKm,desc");
            var result = NearbyRanking.search(db, INPUT, Map.of("excludedId", 0), query);
            assertEquals(radius.equals("0.111195") ? 2 : 3, result.total());
            assertEquals(result.total(), result.hits().size());
            assertEquals(new UUID(0, 1), result.hits().get(result.hits().size() - 2).id());
            assertEquals(new UUID(0, 2), result.hits().getLast().id());
        }
    }
}
