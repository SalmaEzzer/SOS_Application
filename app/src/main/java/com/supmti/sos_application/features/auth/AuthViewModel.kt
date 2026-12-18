package com.supmti.sos_application.features.auth

import androidx.lifecycle.ViewModel
import com.supmti.sos_application.R
import androidx.lifecycle.viewModelScope
import com.supmti.sos_application.core.network.AuthRepository
import com.supmti.sos_application.core.network.LoginRequest
import com.supmti.sos_application.core.network.NetworkError
import com.supmti.sos_application.core.network.NetworkResult
import com.supmti.sos_application.core.network.RegisterRequest
import com.supmti.sos_application.core.network.SessionManager
import com.supmti.sos_application.core.network.SessionState
import com.supmti.sos_application.core.network.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(
    private val repository: AuthRepository,
    sessions: SessionManager,
) : ViewModel() {
    val sessionState: StateFlow<SessionState> = sessions.state
    private val mutableResult = MutableStateFlow<UiState<Int>>(UiState.Success(R.string.debug_ready))
    val result: StateFlow<UiState<Int>> = mutableResult.asStateFlow()

    fun checkHealth() = runRequest { repository.health() }

    fun register(email: String, password: String) = runRequest {
        repository.register(RegisterRequest(email, password))
    }

    fun login(email: String, password: String) = runRequest {
        repository.login(LoginRequest(email, password))
    }

    fun loadProfile() = runRequest { repository.currentProfile() }
    fun refresh() = runRequest { repository.refreshSession() }
    fun logout() = runRequest { repository.logout() }

    private fun runRequest(block: suspend () -> NetworkResult<*>) {
        viewModelScope.launch {
            mutableResult.value = UiState.Loading
            mutableResult.value = when (val response = block()) {
                is NetworkResult.Success -> UiState.Success(R.string.debug_success)
                is NetworkResult.Failure -> UiState.Error(response.error)
            }
        }
    }

    companion object {
        fun messageFor(error: NetworkError): Int = when (error) {
            NetworkError.NoConnection -> R.string.auth_offline
            NetworkError.ServerUnavailable -> R.string.auth_server
            NetworkError.SessionExpired -> R.string.auth_expired
            NetworkError.AccessForbidden -> R.string.debug_access_denied
            NetworkError.InvalidCredentials -> R.string.auth_invalid
            is NetworkError.Validation -> R.string.auth_validation
            else -> R.string.auth_failure
        }
    }
}
