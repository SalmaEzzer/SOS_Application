package com.sos.backend.auth.dto;

public record AuthSessionResponse(UserProfile user, String accessToken, long accessTokenExpiresIn,
                                  String refreshToken, long refreshTokenExpiresIn) { }
