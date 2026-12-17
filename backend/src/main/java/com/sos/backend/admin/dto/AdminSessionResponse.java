package com.sos.backend.admin.dto;

import java.util.Set;
import java.util.UUID;

/** Minimal identity returned only after Spring Security has authorized an ADMIN session. */
public record AdminSessionResponse(UUID userId, String email, Set<String> roles) { }
