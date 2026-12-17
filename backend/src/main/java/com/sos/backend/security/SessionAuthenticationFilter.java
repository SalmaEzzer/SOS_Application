package com.sos.backend.security;

import com.sos.backend.auth.repository.UserSessionRepository;
import com.sos.backend.user.entity.User;
import com.sos.backend.user.entity.UserStatus;
import com.sos.backend.user.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class SessionAuthenticationFilter extends OncePerRequestFilter {
    private final JwtDecoder jwtDecoder;
    private final UserSessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public SessionAuthenticationFilter(JwtDecoder jwtDecoder, UserSessionRepository sessionRepository,
            UserRepository userRepository, Clock clock) {
        this.jwtDecoder = jwtDecoder;
        this.sessionRepository = sessionRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            authenticate(header.substring(7));
        }
        chain.doFilter(request, response);
    }

    private void authenticate(String token) {
        try {
            Jwt jwt = jwtDecoder.decode(token);
            UUID sessionId = UUID.fromString(jwt.getClaimAsString("sid"));
            UUID userId = UUID.fromString(jwt.getSubject());
            var session = sessionRepository.findById(sessionId).orElse(null);
            if (session == null || !session.getUserId().equals(userId) || !session.isActiveAt(clock.instant())) return;
            User user = userRepository.findWithRolesById(userId).orElse(null);
            if (user == null || user.getStatus() != UserStatus.ACTIVE) return;
            Set<String> roles = user.getRoles().stream().map(role -> role.getCode()).collect(Collectors.toUnmodifiableSet());
            var authorities = roles.stream().map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList();
            AuthPrincipal principal = new AuthPrincipal(userId, user.getEmail(), roles);
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(principal, null, authorities));
        } catch (JwtException | IllegalArgumentException ignored) {
            // Invalid credentials are handled as unauthenticated by Spring Security; never log tokens.
        }
    }
}
