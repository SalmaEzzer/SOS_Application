package com.sos.backend.auth.service;

import com.sos.backend.auth.dto.AuthSessionResponse;
import com.sos.backend.auth.dto.LoginRequest;
import com.sos.backend.auth.dto.RegisterRequest;
import com.sos.backend.exception.ApiException;
import com.sos.backend.user.entity.Role;
import com.sos.backend.user.entity.User;
import com.sos.backend.user.entity.UserStatus;
import com.sos.backend.user.repository.RoleRepository;
import com.sos.backend.user.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;
    private final LoginAttemptLimiter limiter;
    private final String dummyHash;

    public AuthService(UserRepository users, RoleRepository roles, PasswordEncoder passwordEncoder,
            SessionService sessions, LoginAttemptLimiter limiter) {
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.limiter = limiter;
        this.dummyHash = passwordEncoder.encode("constant-time-comparison-placeholder");
    }

    @Transactional
    public AuthSessionResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            throw ApiException.conflict("Impossible de créer un compte avec ces informations.");
        }
        Role userRole = roles.findByCode("USER").orElseThrow(() -> new IllegalStateException("Le rôle USER est absent."));
        User user = new User(email, passwordEncoder.encode(request.password()), request.displayName(),
                request.preferredLocale() == null ? "fr-MA" : request.preferredLocale());
        user.addRole(userRole);
        user = users.saveAndFlush(user);
        return sessions.create(user);
    }

    @Transactional
    public AuthSessionResponse login(LoginRequest request, String remoteAddress) {
        String email = normalize(request.email());
        String key = attemptKey(email, remoteAddress);
        String ipKey = attemptKey("*", remoteAddress);
        limiter.check(key);
        limiter.check(ipKey);
        User user = users.findByEmailIgnoreCase(email).orElse(null);
        String hash = user == null ? dummyHash : user.getPasswordHash();
        boolean validPassword = passwordEncoder.matches(request.password(), hash);
        if (user == null || !validPassword || user.getStatus() != UserStatus.ACTIVE) {
            limiter.failed(key);
            limiter.failed(ipKey);
            throw ApiException.unauthorized();
        }
        limiter.succeeded(key);
        return sessions.create(user);
    }

    static String normalize(String email) { return email.trim().toLowerCase(Locale.ROOT); }

    static String attemptKey(String email, String remoteAddress) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(
                    (email + "\n" + remoteAddress).getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
