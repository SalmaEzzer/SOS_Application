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
        // These endpoints also return 401 for a wrong current password. Never replay them here.
        if (request.tag(SessionBinding::class.java)?.verifiesPassword == true) return null
        val generation = request.tag(SessionBinding::class.java)?.generation ?: sessions.generation()
        if (generation != sessions.generation()) return null
        if (request.url.encodedPath.contains("/auth/") || request.header("Authorization").isNullOrBlank()) {
            return null
        }
        if (responseCount(response) >= MAX_AUTH_ATTEMPTS) {
            sessions.expire(generation)
            return null
        }
        val current = sessions.currentTokens() ?: return null
        if (generation != sessions.generation()) return null
        // A concurrent refresh may have completed before this 401 arrived.
        val result = if (request.header("Authorization") != "Bearer ${current.accessToken}") {
            RefreshOutcome.Updated(current)
        } else {
            refresher.refresh(current.refreshToken, generation)
        }
        return when (result) {
            is RefreshOutcome.Updated -> if (sessions.generation() != generation) null else request.newBuilder()
                .header("Authorization", "Bearer ${result.tokens.accessToken}")
                .build()
            RefreshOutcome.Expired -> null
            // Do not let a temporary refresh outage look like a definitive 401 to the caller.
            is RefreshOutcome.TemporaryFailure -> throw java.io.IOException("Renouvellement temporairement indisponible")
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
