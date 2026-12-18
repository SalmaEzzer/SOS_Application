package com.sos.backend.admin.dto;

import com.sos.backend.user.entity.User;
import com.sos.backend.user.entity.UserStatus;
import java.time.Instant;
import java.util.UUID;

/** Publicly safe projection for Admin user reads; deliberately omits credentials and phone. */
public record AdminUserResponse(UUID id, String email, String displayName, UserStatus status,
        String preferredLocale, Instant createdAt) {
    public static AdminUserResponse from(User user) {
        return new AdminUserResponse(user.getId(), user.getEmail(), user.getDisplayName(),
                user.getStatus(), user.getPreferredLocale(), user.getCreatedAt());
    }
}
