package com.sos.backend.emergency.dto;

import java.util.UUID;

public record EmergencyServiceView(UUID id, String code, String name, String description) {}
