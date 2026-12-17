package com.sos.backend.auth.service;

import com.sos.backend.auth.dto.AuthSessionResponse;
import com.sos.backend.auth.dto.UserProfile;
import com.sos.backend.auth.entity.RefreshToken;
import com.sos.backend.auth.entity.UserSession;
import com.sos.backend.auth.repository.RefreshTokenRepository;
import com.sos.backend.auth.repository.UserSessionRepository;
import com.sos.backend.exception.ApiException;
import com.sos.backend.security.JwtService;
import com.sos.backend.user.entity.User;
import com.sos.backend.user.entity.UserStatus;
import com.sos.backend.user.repository.UserRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

@Service
public class SessionService {
    public static final long REFRESH_TOKEN_SECONDS = 604_800;
    public static final long MAX_SESSION_SECONDS = 2_592_000;
    private static final Duration REFRESH_LIFETIME = Duration.ofSeconds(REFRESH_TOKEN_SECONDS);
    private static final Duration SESSION_LIFETIME = Duration.ofSeconds(MAX_SESSION_SECONDS);
    private final UserSessionRepository sessions;
    private final RefreshTokenRepository refreshTokens;
    private final UserRepository users;
    private final JwtService jwtService;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    @PersistenceContext
    private EntityManager entityManager;

    public SessionService(UserSessionRepository sessions, RefreshTokenRepository refreshTokens,
            UserRepository users, JwtService jwtService, Clock clock) {
        this.sessions = sessions;
        this.refreshTokens = refreshTokens;
        this.users = users;
        this.jwtService = jwtService;
        this.clock = clock;
    }

    @Transactional
    public AuthSessionResponse create(User user) {
        Instant now = clock.instant();
        UserSession session = sessions.saveAndFlush(new UserSession(user.getId(), now, now.plus(SESSION_LIFETIME)));
        return issue(user, session, now);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthSessionResponse rotate(String rawToken) {
        String hash = TokenDigests.sha256(rawToken);
        RefreshToken candidate = refreshTokens.findByTokenHash(hash).orElseThrow(ApiException::unauthorized);
        UserSession session = sessions.findByIdForUpdate(candidate.getSessionId()).orElseThrow(ApiException::unauthorized);
        RefreshToken current = refreshTokens.findByTokenHashForUpdate(hash).orElseThrow(ApiException::unauthorized);
        entityManager.refresh(current, LockModeType.PESSIMISTIC_WRITE);
        Instant now = clock.instant();

        if (current.getUsedAt() != null) {
            session.revoke(now, UserSession.RevocationReason.TOKEN_REUSE);
            refreshTokens.revokeAllForSession(session.getId(), now);
            throw ApiException.unauthorized();
        }
        if (current.getRevokedAt() != null || !session.isActiveAt(now)) throw ApiException.unauthorized();
        if (!current.getExpiresAt().isAfter(now)) throw ApiException.gone("Le jeton de session a expiré.");

        User user = users.findWithRolesById(session.getUserId()).orElseThrow(ApiException::unauthorized);
        if (user.getStatus() != UserStatus.ACTIVE) {
            session.revoke(now, UserSession.RevocationReason.ADMIN_ACTION);
            refreshTokens.revokeAllForSession(session.getId(), now);
            throw ApiException.unauthorized();
        }
        current.markUsed(now);
        refreshTokens.flush();
        return issue(user, session, now);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public void logout(String rawToken) {
        RefreshToken token = refreshTokens.findByTokenHash(TokenDigests.sha256(rawToken)).orElse(null);
        if (token == null) return;
        UserSession session = sessions.findByIdForUpdate(token.getSessionId()).orElse(null);
        if (session == null) return;
        Instant now = clock.instant();
        session.revoke(now, UserSession.RevocationReason.LOGOUT);
        refreshTokens.revokeAllForSession(session.getId(), now);
    }

    @Transactional
    public void revokeAllForUser(UUID userId, UserSession.RevocationReason reason) {
        Instant now = clock.instant();
        refreshTokens.revokeAllForUser(userId, now);
        sessions.revokeAllForUser(userId, now, reason);
    }

    private AuthSessionResponse issue(User user, UserSession session, Instant now) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String rawRefresh = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant refreshExpires = min(now.plus(REFRESH_LIFETIME), session.getExpiresAt());
        refreshTokens.save(new RefreshToken(session.getId(), TokenDigests.sha256(rawRefresh), now, refreshExpires));
        String access = jwtService.issue(user.getId(), session.getId(), now);
        return new AuthSessionResponse(UserProfile.from(user), access, JwtService.ACCESS_TOKEN_SECONDS,
                rawRefresh, Duration.between(now, refreshExpires).toSeconds());
    }

    private static Instant min(Instant first, Instant second) { return first.isBefore(second) ? first : second; }
}
