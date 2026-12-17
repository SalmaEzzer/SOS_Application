package com.sos.backend.auth.service;

import com.sos.backend.auth.entity.PasswordResetToken;
import com.sos.backend.auth.entity.UserSession;
import com.sos.backend.auth.repository.PasswordResetTokenRepository;
import com.sos.backend.exception.ApiException;
import com.sos.backend.user.entity.User;
import com.sos.backend.user.entity.UserStatus;
import com.sos.backend.user.repository.UserRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordResetService {
    private static final Duration TOKEN_LIFETIME = Duration.ofMinutes(30);
    private final PasswordResetTokenRepository tokens;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;
    private final PasswordResetEmailSender emailSender;
    private final LoginAttemptLimiter limiter;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public PasswordResetService(PasswordResetTokenRepository tokens, UserRepository users,
            PasswordEncoder passwordEncoder, SessionService sessions, PasswordResetEmailSender emailSender,
            LoginAttemptLimiter limiter, Clock clock) {
        this.tokens = tokens;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.emailSender = emailSender;
        this.limiter = limiter;
        this.clock = clock;
    }

    @Transactional
    public void request(String email, String remoteAddress) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        String rateKey = AuthService.attemptKey("reset:" + normalized, remoteAddress);
        limiter.check(rateKey);
        limiter.failed(rateKey);
        if (!emailSender.isConfigured()) throw ApiException.unavailable();

        User user = users.findByEmailIgnoreCase(normalized).orElse(null);
        if (user == null || user.getStatus() != UserStatus.ACTIVE) return;
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = clock.instant();
        tokens.save(new PasswordResetToken(user.getId(), TokenDigests.sha256(rawToken), now,
                now.plus(TOKEN_LIFETIME)));
        emailSender.sendResetLink(normalized, rawToken);
    }

    @Transactional
    public void reset(String rawToken, String newPassword) {
        Instant now = clock.instant();
        PasswordResetToken token = tokens.findByTokenHashForUpdate(TokenDigests.sha256(rawToken))
                .orElseThrow(() -> ApiException.gone("Le jeton de réinitialisation est invalide ou expiré."));
        if (token.getUsedAt() != null || !token.getExpiresAt().isAfter(now)) {
            throw ApiException.gone("Le jeton de réinitialisation est invalide ou expiré.");
        }
        User user = users.findByIdForUpdate(token.getUserId()).orElseThrow(ApiException::unauthorized);
        if (user.getStatus() != UserStatus.ACTIVE) throw ApiException.gone("Le jeton de réinitialisation est invalide ou expiré.");
        token.markUsed(now);
        tokens.invalidateAllForUser(user.getId(), now);
        user.changePassword(passwordEncoder.encode(newPassword));
        sessions.revokeAllForUser(user.getId(), UserSession.RevocationReason.PASSWORD_RESET);
    }
}
