package com.sos.backend.location;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.DriverManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Numerical experiment only. Synthetic points, no catalogue tables or production query. */
@EnabledIfSystemProperty(named = "sos.integration", matches = "true")
class NearbyDistanceStudyTest {
    private static final String TEST_URL = "jdbc:postgresql://localhost:"
            + Integer.getInteger("sos.test.port", 55432) + "/sos_auth_test";
    @Test
    void stablePagesAfterRadiusAndBeforeRounding() throws Exception {
        String sql = """
                with points(id, lat, lon) as (values
                    (5, 0, -179.999), (4, 0, 179.999), (3, 0, 179.999),
                    (1, 0, 180), (2, 90, 180), (6, -90, -180), (7, 0, -180)
                ), distances as (
                    select id, 2 * 6371.0088 * asin(sqrt(least(1.0, greatest(0.0,
                        power(sin(radians(lat) / 2), 2) + cos(radians(lat))
                        * power(sin(radians(mod(lon - 180 + 540, 360) - 180) / 2), 2)
                    )))) as km from points
                )
                select id, km, count(*) over () from distances
                where km <= ? order by km, id limit 2 offset ?
                """;
        try (var connection = DriverManager.getConnection(
                TEST_URL, "sos_test", "auth-test-only");
             var query = connection.prepareStatement(sql)) {
            int[] expected = {1, 7, 3, 4, 5, 2, 6};
            for (double radius : new double[]{0.1, 0.11119, 0.11120, 100, 11000}) {
                // The last radius is a numerical check at both poles, never an API input.
                int total = radius < 0.111195 ? 2 : radius <= 100 ? 5 : 7;
                query.setDouble(1, radius);
                for (int offset = 0; offset <= total + 1; offset += 2) {
                    query.setInt(2, offset);
                    try (var rows = query.executeQuery()) {
                        for (int i = offset; i < Math.min(total, offset + 2); i++) {
                            assertTrue(rows.next());
                            assertEquals(expected[i], rows.getInt(1));
                            assertEquals(i < 2 ? 0 : i < 5 ? 0.11119508 : 10007.557221,
                                    rows.getDouble(2), 0.000001);
                            assertEquals(total, rows.getInt(3));
                        }
                        assertFalse(rows.next());
                    }
                }
            }
        }
    }

    @Test
    void sphericalDistancesOnSyntheticPoints() throws Exception {
        // Illustrative mean radius in km, pending validation.
        String sql = """
                with points(id, lat0, lon0, lat, lon) as (values
                    (1, 0, 0, 0, 0),
                    (2, 0, 0, 0, 0.001),
                    (3, 0, 0, 0.01, 0),
                    (4, 0, 179.999, 0, -179.999),
                    (5, 60, 0, 60, 0.001),
                    (6, 0, 0, 0, 180),
                    (7, 0, 0, null, null),
                    (8, 0, 0, 91, 0),
                    (9, 0, 0, 0, -181)
                ), terms as (
                    select id, power(sin(radians(lat - lat0) / 2), 2)
                        + cos(radians(lat0)) * cos(radians(lat))
                        * power(sin(radians(lon - lon0) / 2), 2) as a
                    from points
                    where lat between -90 and 90 and lon between -180 and 180
                )
                select id, 2 * 6371.0088 * asin(sqrt(least(1.0, greatest(0.0, a)))) as km
                from terms order by km, id
                """;
        try (var connection = DriverManager.getConnection(
                TEST_URL, "sos_test", "auth-test-only");
             var statement = connection.createStatement();
             var rows = statement.executeQuery(sql)) {
            int[] ids = {1, 5, 2, 4, 3, 6};
            double[] distances = {0, 0.055598, 0.111195, 0.222390, 1.111951, 20015.114442};
            for (int i = 0; i < ids.length; i++) {
                assertTrue(rows.next());
                assertEquals(ids[i], rows.getInt("id"));
                assertEquals(distances[i], rows.getDouble("km"), 0.000001);
                assertEquals(i < 4, rows.getDouble("km") <= 1.0);
            }
            assertFalse(rows.next());
        }
    }
}
