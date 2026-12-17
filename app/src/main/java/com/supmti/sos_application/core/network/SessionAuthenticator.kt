package com.supmti.sos_application.core.network

import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

class SessionAuthenticator(
    private val sessions: SessionManager,
    private val refresher: TokenRefresher,
) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        val request = response.request
        if (request.url.encodedPath.contains("/auth/") || request.header("Authorization").isNullOrBlank()) {
            return null
        }
        if (responseCount(response) >= MAX_AUTH_ATTEMPTS) {
            sessions.expire()
            return null
        }
        val current = sessions.currentTokens() ?: return null
        return when (val result = refresher.refresh(current.refreshToken)) {
            is RefreshOutcome.Updated -> request.newBuilder()
                .header("Authorization", "Bearer ${result.tokens.accessToken}")
                .build()
            RefreshOutcome.Expired,
            is RefreshOutcome.TemporaryFailure -> null
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    private companion object {
        const val MAX_AUTH_ATTEMPTS = 2
    }
}
