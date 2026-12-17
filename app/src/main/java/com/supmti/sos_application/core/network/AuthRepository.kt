package com.supmti.sos_application.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AuthRepository(
    private val api: SosApi,
    private val sessions: SessionManager,
    private val tokenRefresher: TokenRefresher,
) {
    suspend fun health(): NetworkResult<HealthResponse> = request { api.health() }

    suspend fun register(request: RegisterRequest): NetworkResult<AuthSessionResponse> =
        authenticate { api.register(request) }

    suspend fun login(request: LoginRequest): NetworkResult<AuthSessionResponse> =
        authenticate(authenticationRequest = true) { api.login(request) }

    suspend fun currentProfile(): NetworkResult<UserProfileDto> = request {
        api.currentProfile()
    }

    suspend fun refreshSession(): NetworkResult<SessionTokens> = withContext(Dispatchers.IO) {
        val current = sessions.currentTokens()
            ?: return@withContext NetworkResult.Failure(NetworkError.SessionExpired)
        when (val result = tokenRefresher.refresh(current.refreshToken)) {
            is RefreshOutcome.Updated -> NetworkResult.Success(result.tokens)
            RefreshOutcome.Expired -> NetworkResult.Failure(NetworkError.SessionExpired)
            is RefreshOutcome.TemporaryFailure -> NetworkResult.Failure(result.error)
        }
    }

    suspend fun logout(): NetworkResult<Unit> {
        val refreshToken = sessions.currentTokens()?.refreshToken
            ?: return NetworkResult.Success(Unit)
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
            sessions.clearForLogout()
        }
    }

    private suspend fun authenticate(
        authenticationRequest: Boolean = false,
        block: suspend () -> AuthSessionResponse,
    ): NetworkResult<AuthSessionResponse> = when (val result = request(authenticationRequest, block)) {
        is NetworkResult.Success -> {
            sessions.save(result.value)
            result
        }
        is NetworkResult.Failure -> result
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
