package com.supmti.sos_application.core.network

import okhttp3.Interceptor
import okhttp3.Response

internal data class SessionBinding(val generation: Long, val verifiesPassword: Boolean = false)

class AuthInterceptor(private val sessions: SessionManager) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.encodedPath.contains("/auth/")) return chain.proceed(request)
        val binding = request.tag(SessionBinding::class.java) ?: SessionBinding(sessions.generation())
        val token = sessions.currentTokens()?.accessToken
        if (binding.generation != sessions.generation()) throw java.io.IOException("Session modifiée")
        if (token == null) return chain.proceed(request)
        return chain.proceed(
            request.newBuilder()
                .tag(SessionBinding::class.java, binding)
                .header("Authorization", "Bearer $token")
                .build(),
        )
    }
}
