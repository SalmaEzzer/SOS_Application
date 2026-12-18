package com.sos.backend.admin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sos.backend.admin.dto.AdminUserResponse;
import com.sos.backend.admin.service.AdminUserReadService;
import com.sos.backend.auth.entity.UserSession;
import com.sos.backend.auth.repository.UserSessionRepository;
import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.security.SecurityConfig;
import com.sos.backend.security.SessionAuthenticationFilter;
import com.sos.backend.user.entity.Role;
import com.sos.backend.user.entity.User;
import com.sos.backend.user.entity.UserStatus;
import com.sos.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AdminUserController.class)
@Import({SecurityConfig.class, SessionAuthenticationFilter.class})
class AdminUserSecurityTest {
    private static final Instant NOW = Instant.parse("2026-12-17T12:00:00Z");
    private static final UUID ADMIN_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID ADMIN_SESSION_ID = UUID.randomUUID();
    private static final UUID USER_SESSION_ID = UUID.randomUUID();

    @Autowired MockMvc mvc;
    @MockitoBean AdminUserReadService adminUsers;
    @MockitoBean JwtDecoder jwtDecoder;
    @MockitoBean UserSessionRepository sessions;
    @MockitoBean UserRepository users;
    @MockitoBean Clock clock;

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(NOW);
        when(jwtDecoder.decode("valid-admin-token")).thenReturn(jwt("valid-admin-token", ADMIN_ID, ADMIN_SESSION_ID));
        when(jwtDecoder.decode("valid-user-token")).thenReturn(jwt("valid-user-token", USER_ID, USER_SESSION_ID));
        when(sessions.findById(ADMIN_SESSION_ID)).thenReturn(Optional.of(activeSession(ADMIN_ID)));
        when(sessions.findById(USER_SESSION_ID)).thenReturn(Optional.of(activeSession(USER_ID)));
        doReturn(Optional.of(userWithRole("ADMIN"))).when(users).findWithRolesById(ADMIN_ID);
        doReturn(Optional.of(userWithRole("USER"))).when(users).findWithRolesById(USER_ID);

        AdminUserResponse userResponse = new AdminUserResponse(USER_ID, "user@example.test", "User",
                UserStatus.ACTIVE, "fr-MA", NOW);
        when(adminUsers.list(any(), any(), anyInt(), anyInt(), any()))
                .thenReturn(new PageResponse<>(List.of(userResponse), new PageMetadata(0, 20, 1, 1, false)));
        when(adminUsers.get(USER_ID)).thenReturn(userResponse);
    }

    @Test
    void adminWithValidTokenAndActiveSessionCanReadListAndDetail() throws Exception {
        mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer valid-admin-token"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/users/{userId}", USER_ID)
                        .header("Authorization", "Bearer valid-admin-token"))
                .andExpect(status().isOk());
        verify(adminUsers).list(any(), any(), anyInt(), anyInt(), any());
        verify(adminUsers).get(USER_ID);
    }

    @Test
    void authenticatedUserWithoutAdminRoleGetsForbiddenAndServiceIsNotCalled() throws Exception {
        mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer valid-user-token"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/users/{userId}", USER_ID)
                        .header("Authorization", "Bearer valid-user-token"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(adminUsers);
    }

    @Test
    void visitorGetsUnauthorizedAndServiceIsNotCalled() throws Exception {
        mvc.perform(get("/api/v1/admin/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/users/{userId}", USER_ID)).andExpect(status().isUnauthorized());
        verifyNoInteractions(adminUsers);
    }

    private UserSession activeSession(UUID userId) {
        return new UserSession(userId, NOW.minusSeconds(60), NOW.plusSeconds(600));
    }

    private Jwt jwt(String token, UUID userId, UUID sessionId) {
        return Jwt.withTokenValue(token).header("alg", "HS256")
                .subject(userId.toString()).claim("sid", sessionId.toString())
                .issuedAt(NOW.minusSeconds(60)).expiresAt(NOW.plusSeconds(600)).build();
    }

    private User userWithRole(String roleCode) {
        User user = mock(User.class);
        Role role = mock(Role.class);
        when(user.getId()).thenReturn(roleCode.equals("ADMIN") ? ADMIN_ID : USER_ID);
        when(user.getEmail()).thenReturn(roleCode.toLowerCase() + "@example.test");
        when(user.getStatus()).thenReturn(UserStatus.ACTIVE);
        when(user.getRoles()).thenReturn(Set.of(role));
        when(role.getCode()).thenReturn(roleCode);
        return user;
    }
}
