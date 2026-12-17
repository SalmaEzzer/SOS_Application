package com.sos.backend.common;

import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SupportedLocaleTest {
    @Test
    void mapsApiAndDatabaseLocaleTags() {
        assertEquals("fr-MA", SupportedLocale.fromLanguageTag("fr-MA").languageTag());
        assertEquals("ar-MA", SupportedLocale.fromLanguageTag("ar-MA").languageTag());
        assertEquals(SupportedLocale.FR_MA, SupportedLocale.fromLanguageTag("FR-ma"));
    }

    @Test
    void serializesAndDeserializesTheOpenApiLanguageTags() throws Exception {
        var mapper = new ObjectMapper();

        assertEquals("\"fr-MA\"", mapper.writeValueAsString(SupportedLocale.FR_MA));
        assertEquals(SupportedLocale.AR_MA,
                mapper.readValue("\"ar-MA\"", SupportedLocale.class));
    }

    @Test
    void rejectsLocalesOutsideTheSharedContract() {
        assertThrows(IllegalArgumentException.class, () -> SupportedLocale.fromLanguageTag("en-US"));
    }
}
