package com.sos.backend.admin.controller;

import com.sos.backend.admin.dto.AdminSessionResponse;
import com.sos.backend.security.AuthPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Confirms the backend-authorized administrator identity for the separate admin web client. */
@RestController
@RequestMapping("/api/v1/admin/session")
public class AdminSessionController {
    @GetMapping
    public AdminSessionResponse current(@AuthenticationPrincipal AuthPrincipal principal) {
        return new AdminSessionResponse(principal.userId(), principal.email(), principal.roles());
    }
}
