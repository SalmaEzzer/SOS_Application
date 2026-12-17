package com.sos.backend.exception;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {
    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() { return status; }
    public static ApiException unauthorized() { return new ApiException(HttpStatus.UNAUTHORIZED, "Authentification invalide."); }
    public static ApiException forbidden() { return new ApiException(HttpStatus.FORBIDDEN, "L'accès à cette ressource est interdit."); }
    public static ApiException conflict(String message) { return new ApiException(HttpStatus.CONFLICT, message); }
    public static ApiException gone(String message) { return new ApiException(HttpStatus.GONE, message); }
    public static ApiException rateLimited() { return new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Trop de tentatives. Réessayez plus tard."); }
    public static ApiException unavailable() { return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Le service de réinitialisation est indisponible."); }
}
