package com.sos.backend.user.controller;

import com.sos.backend.auth.dto.UserProfile;
import com.sos.backend.security.AuthPrincipal;
import com.sos.backend.user.dto.AnonymizeAccountRequest;
import com.sos.backend.user.dto.AnonymizedAccountResponse;
import com.sos.backend.user.dto.ChangePasswordRequest;
import com.sos.backend.user.dto.UpdateProfileRequest;
import com.sos.backend.user.service.UserAccountService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/v1/users/me")
@SecurityRequirement(name = "bearerAuth")
public class UserController {
    private final UserAccountService accounts;

    public UserController(UserAccountService accounts) { this.accounts = accounts; }

    @GetMapping
    public UserProfile profile(@AuthenticationPrincipal AuthPrincipal principal) {
        return accounts.getProfile(principal.userId());
    }

    @PatchMapping
    public UserProfile update(@AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        return accounts.updateProfile(principal.userId(), request);
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request) {
        accounts.changePassword(principal.userId(), request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public AnonymizedAccountResponse anonymize(@AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody AnonymizeAccountRequest request) {
        return accounts.anonymize(principal.userId(), request);
    }
}
