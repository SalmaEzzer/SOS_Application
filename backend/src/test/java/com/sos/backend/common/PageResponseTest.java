package com.sos.backend.common;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PageResponseTest {
    @Test
    void copiesContentAndMatchesTheOpenApiPageEnvelope() {
        var source = new ArrayList<>(List.of("resource-id"));
        var response = new PageResponse<>(source, new PageMetadata(0, 20, 1, 1, false));

        source.clear();

        assertEquals(List.of("resource-id"), response.content());
        assertEquals(new PageMetadata(0, 20, 1, 1, false), response.page());
        assertThrows(UnsupportedOperationException.class, () -> response.content().add("another-id"));
    }
}
