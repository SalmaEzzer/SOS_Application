package com.supmti.sos_application.core.network

import retrofit2.Response
import java.io.IOException

sealed interface RefreshOutcome {
    data class Updated(val tokens: SessionTokens) : RefreshOutcome
    data object Expired : RefreshOutcome
    data class TemporaryFailure(val error: NetworkError) : RefreshOutcome
}

/** A single process-wide critical section shared by explicit and automatic refresh calls. */
class TokenRefresher(
    private val api: TokenRefreshApi,
    private val sessions: SessionManager,
) {
    @Synchronized
    fun refresh(expectedRefreshToken: String, generation: Long = sessions.generation()): RefreshOutcome {
        val current = sessions.currentTokens() ?: return RefreshOutcome.Expired
        if (generation != sessions.generation()) return RefreshOutcome.Expired
        if (current.refreshToken != expectedRefreshToken) return RefreshOutcome.Updated(current)

        return try {
            val response = api.refresh(RefreshRequest(expectedRefreshToken)).execute()
            response.toOutcome(expectedRefreshToken, generation)
        } catch (_: IOException) {
            RefreshOutcome.TemporaryFailure(NetworkError.NoConnection)
        } catch (exception: Exception) {
            RefreshOutcome.TemporaryFailure(NetworkError.Unknown("Le renouvellement a échoué temporairement."))
        }
    }

    private fun Response<AuthSessionResponse>.toOutcome(
        expectedRefreshToken: String,
        generation: Long,
    ): RefreshOutcome {
        if (isSuccessful) {
            val session = body() ?: return RefreshOutcome.TemporaryFailure(
                NetworkError.Unknown("Le serveur a renvoyé une réponse de session vide."),
            )
            val updated = sessions.saveIfCurrent(expectedRefreshToken, generation, session)
                ?: return RefreshOutcome.Expired
            return RefreshOutcome.Updated(
                SessionTokens(
                    updated.accessToken,
                    updated.accessTokenExpiresIn,
                    updated.refreshToken,
                    updated.refreshTokenExpiresIn,
                ),
            )
        }
        if (code() == 401 || code() == 410) {
            sessions.expire(generation)
            return RefreshOutcome.Expired
        }
        return RefreshOutcome.TemporaryFailure(
            ApiErrorMapper.fromHttp(code(), errorBody()?.string()),
        )
    }
}
