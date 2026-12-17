package com.sos.backend.common;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Locale values accepted by persisted translations and the public API. */
public enum SupportedLocale {
    FR_MA("fr-MA"),
    AR_MA("ar-MA");

    private final String languageTag;

    SupportedLocale(String languageTag) {
        this.languageTag = languageTag;
    }

    @JsonValue
    public String languageTag() {
        return languageTag;
    }

    @JsonCreator
    public static SupportedLocale fromLanguageTag(String value) {
        for (SupportedLocale locale : values()) {
            if (locale.languageTag.equalsIgnoreCase(value)) {
                return locale;
            }
        }
        throw new IllegalArgumentException("Locale non prise en charge.");
    }
}
