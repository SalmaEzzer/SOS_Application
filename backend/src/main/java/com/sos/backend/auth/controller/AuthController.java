package com.sos.backend.auth.controller;

import com.sos.backend.auth.dto.AuthSessionResponse;
import com.sos.backend.auth.dto.LoginRequest;
import com.sos.backend.auth.dto.PasswordResetConfirmRequest;
import com.sos.backend.auth.dto.PasswordResetAcceptedResponse;
import com.sos.backend.auth.dto.PasswordResetRequest;
import com.sos.backend.auth.dto.RefreshRequest;
import com.sos.backend.auth.dto.RegisterRequest;
import com.sos.backend.auth.service.AuthService;
import com.sos.backend.auth.service.PasswordResetService;
import com.sos.backend.auth.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService auth;
    private final SessionService sessions;
    private final PasswordResetService passwordReset;

    public AuthController(AuthService auth, SessionService sessions, PasswordResetService passwordReset) {
        this.auth = auth;
        this.sessions = sessions;
        this.passwordReset = passwordReset;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthSessionResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthSessionResponse result = auth.register(request);
        return ResponseEntity.created(URI.create("/api/v1/users/me")).body(result);
    }

    @PostMapping("/login")
    public AuthSessionResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest servletRequest) {
        return auth.login(request, servletRequest.getRemoteAddr());
    }

    @PostMapping("/refresh")
    public AuthSessionResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return sessions.rotate(request.refreshToken());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request) {
        sessions.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/password-reset-requests")
    public ResponseEntity<PasswordResetAcceptedResponse> requestReset(@Valid @RequestBody PasswordResetRequest request,
            HttpServletRequest servletRequest) {
        passwordReset.request(request.email(), servletRequest.getRemoteAddr());
        return ResponseEntity.accepted().body(new PasswordResetAcceptedResponse(
                "Si le compte existe, des instructions seront envoyées si le service est disponible."));
    }

    @PostMapping("/password-resets")
    public ResponseEntity<Void> reset(@Valid @RequestBody PasswordResetConfirmRequest request) {
        passwordReset.reset(request.token(), request.newPassword());
        return ResponseEntity.noContent().build();
    }
}
