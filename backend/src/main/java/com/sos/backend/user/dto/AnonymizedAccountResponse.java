package com.sos.backend.user.dto;

import java.time.Instant;
import java.util.UUID;

public record AnonymizedAccountResponse(UUID id, String status, Instant anonymizedAt) { }
