package com.sos.backend.auth.service;

import org.springframework.stereotype.Component;

@Component
public class UnavailablePasswordResetEmailSender implements PasswordResetEmailSender {
    @Override public boolean isConfigured() { return false; }

    @Override
    public void sendResetLink(String email, String rawToken) {
        throw new IllegalStateException("Aucun fournisseur email n'est configuré.");
    }
}
