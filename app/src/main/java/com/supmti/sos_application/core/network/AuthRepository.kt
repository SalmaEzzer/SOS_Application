package com.supmti.sos_application.core.network

import kotlinx.coroutines.Dispatchers
import com.supmti.sos_application.core.Language
import com.supmti.sos_application.core.LanguageStore
import kotlinx.coroutines.withContext

class AuthRepository(
    private val api: SosApi,
    private val sessions: SessionManager,
    private val tokenRefresher: TokenRefresher,
    private val languages: LanguageStore? = null,
) {
    suspend fun health(): NetworkResult<HealthResponse> = request { api.health() }

    suspend fun register(request: RegisterRequest): NetworkResult<AuthSessionResponse> =
        authenticate { api.register(request.copy(preferredLocale = request.preferredLocale ?: languages?.language?.value?.tag)) }

    suspend fun login(request: LoginRequest): NetworkResult<AuthSessionResponse> =
        authenticate(authenticationRequest = true) { api.login(request) }

    suspend fun currentProfile(): NetworkResult<UserProfileDto> = request {
        api.currentProfile()
    }

    suspend fun refreshSession(): NetworkResult<SessionTokens> {
        val generation = sessions.generation()
        val current = sessions.currentTokens()
            ?: return NetworkResult.Failure(NetworkError.SessionExpired)
        val result = withContext(Dispatchers.IO) {
            tokenRefresher.refresh(current.refreshToken, generation)
        }
        if (generation != sessions.generation()) return NetworkResult.Failure(NetworkError.SessionExpired)
        return when (result) {
            is RefreshOutcome.Updated -> NetworkResult.Success(result.tokens)
            RefreshOutcome.Expired -> NetworkResult.Failure(NetworkError.SessionExpired)
            is RefreshOutcome.TemporaryFailure -> NetworkResult.Failure(result.error)
        }
    }

    suspend fun logout(): NetworkResult<Unit> {
        val generation = sessions.generation()
        val refreshToken = sessions.currentTokens()?.refreshToken
            ?: return NetworkResult.Success(Unit)
        if (generation != sessions.generation()) return NetworkResult.Failure(NetworkError.SessionExpired)
        return try {
            val response = api.logout(RefreshRequest(refreshToken))
            if (response.isSuccessful) {
                NetworkResult.Success(Unit)
            } else {
                NetworkResult.Failure(
                    ApiErrorMapper.fromHttp(response.code(), response.errorBody()?.string()),
                )
            }
        } catch (exception: Exception) {
            NetworkResult.Failure(ApiErrorMapper.fromThrowable(exception))
        } finally {
            sessions.clearForLogout(generation)
        }
    }

    private suspend fun authenticate(
        authenticationRequest: Boolean = false,
        block: suspend () -> AuthSessionResponse,
    ): NetworkResult<AuthSessionResponse> {
        val generation = sessions.generation()
        val result = request(authenticationRequest, block)
        if (result is NetworkResult.Success && !sessions.save(result.value, generation)) {
            return NetworkResult.Failure(NetworkError.SessionExpired)
        }
        if (result is NetworkResult.Success && sessions.generation() == generation + 1) {
            languages?.select(Language.from(result.value.user.preferredLocale))
        }
        return result
    }

    private suspend fun <T> request(
        authenticationRequest: Boolean = false,
        block: suspend () -> T,
    ): NetworkResult<T> = try {
        NetworkResult.Success(block())
    } catch (exception: Exception) {
        NetworkResult.Failure(ApiErrorMapper.fromThrowable(exception, authenticationRequest))
    }
}
