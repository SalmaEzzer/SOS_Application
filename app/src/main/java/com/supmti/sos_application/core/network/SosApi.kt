package com.supmti.sos_application.core.network

import retrofit2.Call
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface SosApi {
    @GET("health")
    suspend fun health(): HealthResponse

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): AuthSessionResponse

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): AuthSessionResponse

    @POST("auth/refresh")
    suspend fun refresh(@Body request: RefreshRequest): AuthSessionResponse

    @POST("auth/logout")
    suspend fun logout(@Body request: RefreshRequest): Response<Unit>

    @GET("users/me")
    suspend fun currentProfile(): UserProfileDto
}

/** Plain, synchronous refresh endpoint for OkHttp's blocking Authenticator callback. */
interface TokenRefreshApi {
    @POST("auth/refresh")
    fun refresh(@Body request: RefreshRequest): Call<AuthSessionResponse>
}
