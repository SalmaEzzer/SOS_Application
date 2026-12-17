package com.sos.backend.location.repository;

import java.util.UUID;

public interface AdminLocationRow {
    UUID getId();
    String getCode();
    boolean getActive();
    String getFrench();
    String getArabic();
}
