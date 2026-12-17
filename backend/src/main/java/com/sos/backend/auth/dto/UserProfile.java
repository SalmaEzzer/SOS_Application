package com.sos.backend.auth.dto;

import com.sos.backend.user.entity.User;
import java.time.Instant;
import java.util.UUID;

public record UserProfile(UUID id, String email, String displayName, String phone,
                          String preferredLocale, String status, Instant createdAt) {
    public static UserProfile from(User user) {
        return new UserProfile(user.getId(), user.getEmail(), user.getDisplayName(), user.getPhone(),
                user.getPreferredLocale(), user.getStatus().name(), user.getCreatedAt());
    }
}
