package com.supmti.sos_application.core.network

import com.google.gson.annotations.SerializedName

data class HealthResponse(
    @SerializedName("status")
    val status: String,
    @SerializedName("service")
    val service: String,
)

data class RegisterRequest(
    @SerializedName("email")
    val email: String,
    @SerializedName("password")
    val password: String,
    @SerializedName("displayName")
    val displayName: String? = null,
    @SerializedName("preferredLocale")
    val preferredLocale: String? = null,
)

data class LoginRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
)
data class RefreshRequest(@SerializedName("refreshToken") val refreshToken: String)

data class AuthSessionResponse(
    @SerializedName("user")
    val user: UserProfileDto,
    @SerializedName("accessToken")
    val accessToken: String,
    @SerializedName("accessTokenExpiresIn")
    val accessTokenExpiresIn: Long,
    @SerializedName("refreshToken")
    val refreshToken: String,
    @SerializedName("refreshTokenExpiresIn")
    val refreshTokenExpiresIn: Long,
)

data class UserProfileDto(
    @SerializedName("id")
    val id: String,
    @SerializedName("email")
    val email: String?,
    @SerializedName("displayName")
    val displayName: String?,
    @SerializedName("phone")
    val phone: String?,
    @SerializedName("preferredLocale")
    val preferredLocale: String,
    @SerializedName("status")
    val status: String,
    @SerializedName("createdAt")
    val createdAt: String,
)

data class ApiErrorDto(
    val timestamp: String? = null,
    val status: Int? = null,
    val error: String? = null,
    val message: String? = null,
    val path: String? = null,
    @SerializedName("fieldErrors") val fieldErrors: Map<String, String> = emptyMap(),
)
