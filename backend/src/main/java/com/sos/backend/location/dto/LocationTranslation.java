package com.sos.backend.location.dto;

import com.sos.backend.common.SupportedLocale;

public record LocationTranslation(
    SupportedLocale locale,
    String name
) {}
