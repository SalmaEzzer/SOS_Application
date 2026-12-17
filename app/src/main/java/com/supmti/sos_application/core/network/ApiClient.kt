package com.supmti.sos_application.core.network

import com.google.gson.GsonBuilder
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiClient private constructor(
    private val retrofit: Retrofit,
    val sessionManager: SessionManager,
    refresher: TokenRefresher,
) {
    val api: SosApi = createService(SosApi::class.java)
    val authRepository = AuthRepository(api, sessionManager, refresher)

    /** Services du backend SOS uniquement, avec la session de l'application. */
    fun <T : Any> createService(serviceClass: Class<T>): T = retrofit.create(serviceClass)

    companion object {
        fun create(tokenStore: TokenStore): ApiClient = createWithBaseUrl(tokenStore, ApiEnvironment.baseUrl())

        internal fun createWithBaseUrl(tokenStore: TokenStore, baseUrl: String): ApiClient {
            val gson = GsonBuilder().create()
            val converter = GsonConverterFactory.create(gson)
            val origin = baseUrl.toHttpUrl()
            val refreshHttpClient = OkHttpClient.Builder()
                // Both clients inherit this check before authentication. Redirects would bypass it.
                .followRedirects(false)
                .addInterceptor { chain ->
                    val request = chain.request()
                    val url = request.url
                    if (url.scheme != origin.scheme || url.host != origin.host ||
                        url.port != origin.port || request.header("Host") != null
                    ) {
                        throw IOException("Requête hors de l'origine SOS interdite.")
                    }
                    chain.proceed(request)
                }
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
            val retrofit = Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(authenticatedHttpClient)
                .addConverterFactory(converter)
                .build()

            return ApiClient(retrofit, sessions, refresher)
        }
    }
}
