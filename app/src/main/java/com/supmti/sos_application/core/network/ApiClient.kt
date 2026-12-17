package com.supmti.sos_application.core.network

import com.google.gson.GsonBuilder
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

data class ApiClient(
    val api: SosApi,
    val authRepository: AuthRepository,
    val sessionManager: SessionManager,
) {
    companion object {
        fun create(tokenStore: TokenStore): ApiClient = createWithBaseUrl(tokenStore, ApiEnvironment.baseUrl())

        internal fun createWithBaseUrl(tokenStore: TokenStore, baseUrl: String): ApiClient {
            val gson = GsonBuilder().create()
            val converter = GsonConverterFactory.create(gson)
            val refreshHttpClient = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .build()
            val refreshApi = Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(refreshHttpClient)
                .addConverterFactory(converter)
                .build()
                .create(TokenRefreshApi::class.java)

            val sessions = SessionManager(tokenStore)
            val refresher = TokenRefresher(refreshApi, sessions)
            val authenticatedHttpClient = refreshHttpClient.newBuilder()
                .addInterceptor(AuthInterceptor(sessions))
                .authenticator(SessionAuthenticator(sessions, refresher))
                .build()
            val api = Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(authenticatedHttpClient)
                .addConverterFactory(converter)
                .build()
                .create(SosApi::class.java)

            return ApiClient(api, AuthRepository(api, sessions, refresher), sessions)
        }
    }
}
