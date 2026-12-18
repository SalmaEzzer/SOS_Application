package com.sos.backend.location.repository;

import java.util.UUID;

public interface LocalizedRow {
    UUID getId();
    String getCode();
    String getName();
    String getLanguage();
}
