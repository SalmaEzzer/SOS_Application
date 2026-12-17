package com.sos.backend.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.sos.backend.auth.dto.AuthSessionResponse;
import com.sos.backend.auth.dto.LoginRequest;
import com.sos.backend.auth.dto.RegisterRequest;
import com.sos.backend.auth.repository.UserSessionRepository;
import com.sos.backend.auth.service.TokenDigests;
import com.sos.backend.security.JwtService;
import com.sos.backend.user.entity.User;
import com.sos.backend.user.repository.UserRepository;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

/** Run against a disposable PostgreSQL database with -Dsos.integration=true. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "spring.datasource.url=jdbc:postgresql://localhost:55432/sos_auth_test",
                "spring.datasource.username=sos_test",
                "spring.datasource.password=auth-test-only"
        })
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "sos.integration", matches = "true")
class AuthFlowIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtDecoder jwtDecoder;
    @Autowired JwtService jwtService;
    @Autowired UserRepository users;
    @Autowired UserSessionRepository sessions;

    @BeforeEach
    void clearTestRows() {
        jdbc.update("delete from sos.password_reset_tokens");
        jdbc.update("delete from sos.refresh_tokens");
        jdbc.update("delete from sos.user_sessions");
        jdbc.update("delete from sos.user_roles");
        jdbc.update("delete from sos.users");
    }

    @Test
    void registerLoginDuplicateAndPublicAccessRules() throws Exception {
        String email = email();
        AuthSessionResponse created = register(email, "Correct-Horse-Battery-12");
        assertNotNull(created.user().id());
        assertEquals("USER", jdbc.queryForObject(
                "select r.code from sos.user_roles ur join sos.roles r on r.id=ur.role_id where ur.user_id=?",
                String.class, created.user().id()));
        assertEquals(1, jdbc.queryForObject("select count(*) from sos.user_roles where user_id=?", Integer.class,
                created.user().id()));

        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(new RegisterRequest(email.toUpperCase(),
                                "Correct-Horse-Battery-12", null, null))))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(new LoginRequest(email, "wrong-password-123"))))
                .andExpect(status().isUnauthorized());

        AuthSessionResponse loggedIn = login(email, "Correct-Horse-Battery-12");
        mvc.perform(get("/api/v1/users/me").header("Authorization", bearer(loggedIn.accessToken())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/v1/users/me")
                        .header("Authorization", bearer(loggedIn.accessToken())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Changed Name\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.displayName").value("Changed Name"))
                .andExpect(jsonPath("$.preferredLocale").value("fr-MA"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/v1/users/me")
                        .header("Authorization", bearer(loggedIn.accessToken())).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/health")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/anything").header("Authorization", bearer(loggedIn.accessToken())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/session").header("Authorization", bearer(loggedIn.accessToken())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/anything")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/session")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());

        String sid = jwtDecoder.decode(loggedIn.accessToken()).getClaimAsString("sid");
        UUID userId = loggedIn.user().id();
        String expired = jwtService.issue(userId, UUID.fromString(sid), Instant.now().minusSeconds(2_000));
        mvc.perform(get("/api/v1/users/me").header("Authorization", bearer(expired)))
                .andExpect(status().isUnauthorized());

        jdbc.update("insert into sos.user_roles(user_id,role_id) select ?,id from sos.roles where code='ADMIN'",
                loggedIn.user().id());
        mvc.perform(get("/api/v1/admin/session").header("Authorization", bearer(loggedIn.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(loggedIn.user().id().toString()))
                .andExpect(jsonPath("$.roles").isArray())
                .andExpect(jsonPath("$.roles").value(org.hamcrest.Matchers.hasItem("ADMIN")));
        mvc.perform(get("/api/v1/admin/anything").header("Authorization", bearer(loggedIn.accessToken())))
                .andExpect(status().isNotFound());
    }

    @Test
    void bcryptPrehashPreservesPasswordsLongerThanBcryptByteLimit() throws Exception {
        String longPassword = "LongPassword-".repeat(8);
        AuthSessionResponse created = register(email(), longPassword);
        login(created.user().email(), longPassword);
        assertEquals(1, jdbc.queryForObject("select count(*) from sos.users where id=? and password_hash like '$2%'",
                Integer.class, created.user().id()));
    }

    @Test
    void databaseEnforcesSessionRefreshAndResetExpiryCaps() throws Exception {
        AuthSessionResponse account = register(email(), "Correct-Horse-Battery-12");
        UUID userId = account.user().id();
        assertEquals(1, jdbc.queryForObject("select count(*) from sos.user_sessions where user_id=? and expires_at <= created_at + interval '30 days'",
                Integer.class, userId));
        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> jdbc.update("insert into sos.user_sessions(user_id,created_at,expires_at) values (?, now(), now() + interval '30 days 1 second')",
                        userId));
        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> jdbc.update("insert into sos.password_reset_tokens(user_id,token_hash,created_at,expires_at) values (?, ?, now(), now() + interval '30 minutes 1 second')",
                        userId, "a".repeat(64)));
        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> jdbc.update("insert into sos.refresh_tokens(session_id,token_hash,created_at,expires_at) "
                                + "select id, ?, now(), now() + interval '7 days 1 second' from sos.user_sessions where user_id=?",
                        "b".repeat(64), userId));
    }

    @Test
    void rotatingAndReusingRefreshTokenRevokesTheWholeSessionImmediately() throws Exception {
        AuthSessionResponse first = register(email(), "Correct-Horse-Battery-12");
        AuthSessionResponse rotated = refresh(first.refreshToken());
        org.junit.jupiter.api.Assertions.assertNotEquals(first.refreshToken(), rotated.refreshToken());
        assertEquals(TokenDigests.sha256(rotated.refreshToken()), jdbc.queryForObject(
                "select token_hash from sos.refresh_tokens where session_id=? and used_at is null",
                String.class, UUID.fromString(jwtDecoder.decode(first.accessToken()).getClaimAsString("sid"))));
        assertEquals(2_592_000L, jdbc.queryForObject("select extract(epoch from (expires_at-created_at))::bigint from sos.user_sessions limit 1", Long.class));

        mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(new com.sos.backend.auth.dto.RefreshRequest(first.refreshToken()))))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users/me").header("Authorization", bearer(rotated.accessToken())))
                .andExpect(status().isUnauthorized());
        assertNotNull(sessions.findById(UUID.fromString(jwtDecoder.decode(first.accessToken()).getClaimAsString("sid")))
                .orElseThrow());
        assertEquals(1, jdbc.queryForObject("select count(*) from sos.user_sessions where revoked_at is not null", Integer.class));
    }

    @Test
    void concurrentRefreshRequestsCannotBothConsumeTheSameToken() throws Exception {
        AuthSessionResponse first = register(email(), "Correct-Horse-Battery-12");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var request = (java.util.concurrent.Callable<Integer>) () -> {
                ready.countDown();
                if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Start barrier timed out");
                return mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                                .content(mapper.writeValueAsString(
                                        new com.sos.backend.auth.dto.RefreshRequest(first.refreshToken()))))
                        .andReturn().getResponse().getStatus();
            };
            var firstRequest = executor.submit(request);
            var secondRequest = executor.submit(request);
            org.junit.jupiter.api.Assertions.assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            int statusA = firstRequest.get(15, TimeUnit.SECONDS);
            int statusB = secondRequest.get(15, TimeUnit.SECONDS);
            assertEquals(1, java.util.stream.Stream.of(statusA, statusB).filter(status -> status == 200).count());
            assertEquals(1, java.util.stream.Stream.of(statusA, statusB).filter(status -> status == 401).count());
        }
        UUID sessionId = UUID.fromString(jwtDecoder.decode(first.accessToken()).getClaimAsString("sid"));
        assertEquals(1, jdbc.queryForObject("select count(*) from sos.user_sessions where id=? and revoked_at is not null",
                Integer.class, sessionId));
        assertEquals(2, jdbc.queryForObject("select count(*) from sos.refresh_tokens where session_id=?",
                Integer.class, sessionId));
    }

    @Test
    void logoutAndSensitivePasswordChangeRevokePreviouslyIssuedAccessTokens() throws Exception {
        AuthSessionResponse session = register(email(), "Correct-Horse-Battery-12");
        mvc.perform(post("/api/v1/auth/logout").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(new com.sos.backend.auth.dto.RefreshRequest(session.refreshToken()))))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/users/me").header("Authorization", bearer(session.accessToken())))
                .andExpect(status().isUnauthorized());

        AuthSessionResponse second = register(email(), "Correct-Horse-Battery-12");
        mvc.perform(put("/api/v1/users/me/password").header("Authorization", bearer(second.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Correct-Horse-Battery-12\",\"newPassword\":\"New-Correct-Horse-Password-13\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/users/me").header("Authorization", bearer(second.accessToken())))
                .andExpect(status().isUnauthorized());
        login(second.user().email(), "New-Correct-Horse-Password-13");
    }

    @Test
    void resetEmailIsUnavailableWithoutDisclosingWhetherAnAccountExists() throws Exception {
        String registeredEmail = email();
        register(registeredEmail, "Correct-Horse-Battery-12");
        var known = mvc.perform(post("/api/v1/auth/password-reset-requests").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + registeredEmail + "\"}"))
                .andExpect(status().isServiceUnavailable()).andReturn().getResponse().getContentAsString();
        var unknown = mvc.perform(post("/api/v1/auth/password-reset-requests").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"unknown@example.test\"}"))
                .andExpect(status().isServiceUnavailable()).andReturn().getResponse().getContentAsString();
        assertEquals(mapper.readTree(known).get("message").toString(), mapper.readTree(unknown).get("message").toString());
    }

    @Test
    void resetTokensAreSingleUseAndExpiredTokensAreRejected() throws Exception {
        AuthSessionResponse session = register(email(), "Correct-Horse-Battery-12");
        String raw = "known-test-reset-token";
        jdbc.update("insert into sos.password_reset_tokens(user_id,token_hash,created_at,expires_at) values (?, ?, now(), now() + interval '30 minutes')",
                session.user().id(), TokenDigests.sha256(raw));
        mvc.perform(post("/api/v1/auth/password-resets").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + raw + "\",\"newPassword\":\"Reset-Correct-Password-14\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/password-resets").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + raw + "\",\"newPassword\":\"Reset-Correct-Password-14\"}"))
                .andExpect(status().isGone());
        login(session.user().email(), "Reset-Correct-Password-14");

        String expired = "known-test-expired-token";
        jdbc.update("insert into sos.password_reset_tokens(user_id,token_hash,created_at,expires_at) values (?, ?, now() - interval '1 hour', now() - interval '30 minutes')",
                session.user().id(), TokenDigests.sha256(expired));
        mvc.perform(post("/api/v1/auth/password-resets").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + expired + "\",\"newPassword\":\"Reset-Correct-Password-15\"}"))
                .andExpect(status().isGone());
    }

    @Test
    void suspendedAndAnonymizedAccountsCannotUseExistingAccessOrRefreshTokens() throws Exception {
        AuthSessionResponse suspended = register(email(), "Correct-Horse-Battery-12");
        jdbc.update("update sos.users set status='SUSPENDED' where id=?", suspended.user().id());
        mvc.perform(get("/api/v1/users/me").header("Authorization", bearer(suspended.accessToken())))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(new com.sos.backend.auth.dto.RefreshRequest(suspended.refreshToken()))))
                .andExpect(status().isUnauthorized());

        AuthSessionResponse active = register(email(), "Correct-Horse-Battery-12");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/users/me")
                        .header("Authorization", bearer(active.accessToken())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"Correct-Horse-Battery-12\",\"confirmation\":\"ANONYMIZE\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ANONYMIZED"));
        mvc.perform(get("/api/v1/users/me").header("Authorization", bearer(active.accessToken())))
                .andExpect(status().isUnauthorized());
        assertEquals(1, jdbc.queryForObject("select count(*) from sos.users where id=? and email is null and password_hash is null", Integer.class,
                active.user().id()));
    }

    private AuthSessionResponse register(String email, String password) throws Exception {
        var response = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(new RegisterRequest(email, password, "Test Account", "fr-MA"))))
                .andExpect(status().isCreated()).andReturn().getResponse();
        return mapper.readValue(response.getContentAsString(), AuthSessionResponse.class);
    }

    private AuthSessionResponse login(String email, String password) throws Exception {
        var response = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk()).andReturn().getResponse();
        return mapper.readValue(response.getContentAsString(), AuthSessionResponse.class);
    }

    private AuthSessionResponse refresh(String refreshToken) throws Exception {
        var response = mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(new com.sos.backend.auth.dto.RefreshRequest(refreshToken))))
                .andExpect(status().isOk()).andReturn().getResponse();
        return mapper.readValue(response.getContentAsString(), AuthSessionResponse.class);
    }

    private static String email() { return "user-" + UUID.randomUUID() + "@example.test"; }
    private static String bearer(String token) { return "Bearer " + token; }
}
