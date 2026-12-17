package com.sos.backend.location;

import static org.junit.jupiter.api.Assertions.*;

import com.sos.backend.exception.ApiException;
import com.sos.backend.location.dto.NearbySearchQuery;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

class NearbySearchQueryTest {
    @Test
    void defaultsAndPrivacy() {
        var query = NearbySearchQuery.parse("12.345", "-67.890", "1", null, null, null, null);
        assertEquals(new BigDecimal("12.345"), query.latitude());
        assertEquals(new BigDecimal("-67.890"), query.longitude());
        assertEquals(0, query.page());
        assertEquals(20, query.size());
        assertEquals("distanceKm,asc", query.sort());
        assertNull(query.categoryId());
        assertFalse(query.toString().contains("12.345"));
        assertFalse(query.toString().contains("67.890"));
    }

    @ParameterizedTest
    @CsvSource({"-90,-180,0.1,1", "90,180,100,50", "0,0,1e-1,20"})
    void inclusiveBounds(String lat, String lon, String radius, String size) {
        UUID category = UUID.randomUUID();
        var q = NearbySearchQuery.parse(lat, lon, radius, category.toString(), "3", size, null);
        assertEquals(category, q.categoryId());
        assertEquals(new BigDecimal(radius), q.radiusKm());
        assertEquals(3, q.page());
        assertEquals(Integer.parseInt(size), q.size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"distanceKm,asc", "distanceKm,desc", "updatedAt,asc", "updatedAt,desc",
            "name,asc", "name,desc"})
    void documentedSorts(String sort) {
        assertEquals(sort, NearbySearchQuery.parse("0", "0", "1", null, null, null, sort).sort());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0|", "1|", "2|", "0|NaN", "1|Infinity", "2|''", "0|-90.01", "0|90.0000000000000001",
            "1|-180.1", "1|181", "2|0.099999999999999999", "2|100.00001", "2|0",
            "3|1-1-1-1-1", "3|invalid", "4|-1", "4|1.5", "5|0", "5|51", "5|''",
            "6|id,asc", "6|name,DESC", "6|distanceKm", "6|name,asc;drop"
    })
    void invalidInputReturnsBadRequestWithoutEcho(int index, String bad) {
        String[] args = {"12.345", "-67.890", "10", null, null, null, null};
        args[index] = bad;
        var ex = assertThrows(ApiException.class, () -> NearbySearchQuery.parse(
                args[0], args[1], args[2], args[3], args[4], args[5], args[6]));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertNull(ex.getCause());
        assertFalse(ex.getMessage().contains("12.345"));
        assertFalse(ex.getMessage().contains("-67.890"));
        assertFalse(ex.getMessage().contains("90.0000000000000001"));
    }
}
