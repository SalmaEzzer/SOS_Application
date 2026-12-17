package com.sos.backend.auth.service;

public interface PasswordResetEmailSender {
    boolean isConfigured();
    void sendResetLink(String email, String rawToken);
}
