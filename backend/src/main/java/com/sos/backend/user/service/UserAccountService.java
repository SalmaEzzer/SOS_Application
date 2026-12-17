package com.sos.backend.user.service;

import com.sos.backend.auth.dto.UserProfile;
import com.sos.backend.auth.entity.UserSession;
import com.sos.backend.auth.service.SessionService;
import com.sos.backend.auth.repository.PasswordResetTokenRepository;
import com.sos.backend.exception.ApiException;
import com.sos.backend.user.dto.AnonymizeAccountRequest;
import com.sos.backend.user.dto.AnonymizedAccountResponse;
import com.sos.backend.user.dto.ChangePasswordRequest;
import com.sos.backend.user.dto.UpdateProfileRequest;
import com.sos.backend.user.entity.User;
import com.sos.backend.user.entity.UserStatus;
import com.sos.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAccountService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;
    private final PasswordResetTokenRepository resetTokens;
    private final Clock clock;

    public UserAccountService(UserRepository users, PasswordEncoder passwordEncoder,
            SessionService sessions, PasswordResetTokenRepository resetTokens, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.resetTokens = resetTokens;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public UserProfile getProfile(UUID userId) { return UserProfile.from(requireActive(userId)); }

    @Transactional
    public UserProfile updateProfile(UUID userId, UpdateProfileRequest request) {
        if (!request.hasChanges()) throw new ApiException(org.springframework.http.HttpStatus.BAD_REQUEST,
                "Au moins un champ de profil doit être fourni.");
        User user = requireActive(userId);
        user.updateProfile(request.hasDisplayName() ? request.displayName() : user.getDisplayName(),
                request.hasPhone() ? request.phone() : user.getPhone(),
                request.hasPreferredLocale() ? request.preferredLocale() : user.getPreferredLocale());
        return UserProfile.from(user);
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        User user = requireActiveForUpdate(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw ApiException.unauthorized();
        }
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        resetTokens.invalidateAllForUser(userId, clock.instant());
        sessions.revokeAllForUser(userId, UserSession.RevocationReason.PASSWORD_CHANGE);
    }

    @Transactional
    public AnonymizedAccountResponse anonymize(UUID userId, AnonymizeAccountRequest request) {
        User user = requireActiveForUpdate(userId);
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) throw ApiException.unauthorized();
        Instant now = clock.instant();
        sessions.revokeAllForUser(userId, UserSession.RevocationReason.ACCOUNT_ANONYMIZED);
        user.anonymize(now);
        return new AnonymizedAccountResponse(user.getId(), UserStatus.ANONYMIZED.name(), now);
    }

    private User requireActive(UUID userId) {
        User user = users.findById(userId).orElseThrow(ApiException::unauthorized);
        if (user.getStatus() != UserStatus.ACTIVE) throw ApiException.unauthorized();
        return user;
    }

    private User requireActiveForUpdate(UUID userId) {
        User user = users.findByIdForUpdate(userId).orElseThrow(ApiException::unauthorized);
        if (user.getStatus() != UserStatus.ACTIVE) throw ApiException.unauthorized();
        return user;
    }
}
