package com.supmti.sos_application.features.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.supmti.sos_application.core.network.AuthRepository
import com.supmti.sos_application.core.network.AuthSessionResponse
import com.supmti.sos_application.core.network.HealthResponse
import com.supmti.sos_application.core.network.LoginRequest
import com.supmti.sos_application.core.network.NetworkError
import com.supmti.sos_application.core.network.NetworkResult
import com.supmti.sos_application.core.network.RegisterRequest
import com.supmti.sos_application.core.network.SessionManager
import com.supmti.sos_application.core.network.SessionState
import com.supmti.sos_application.core.network.SessionTokens
import com.supmti.sos_application.core.network.UiState
import com.supmti.sos_application.core.network.UserProfileDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(
    private val repository: AuthRepository,
    sessions: SessionManager,
) : ViewModel() {
    val sessionState: StateFlow<SessionState> = sessions.state
    private val mutableResult = MutableStateFlow<UiState<String>>(UiState.Success("Prêt à tester le backend."))
    val result: StateFlow<UiState<String>> = mutableResult.asStateFlow()

    fun checkHealth() = runRequest { repository.health() }

    fun register(email: String, password: String) = runRequest {
        repository.register(RegisterRequest(email, password, preferredLocale = "fr-MA"))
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
                is NetworkResult.Success -> UiState.Success(
                    describe(response.value),
                )
                is NetworkResult.Failure -> UiState.Error(response.error)
            }
        }
    }

    private fun describe(value: Any?): String = when (value) {
        is HealthResponse -> "Backend disponible : ${value.status}."
        is AuthSessionResponse -> "Authentifié : ${value.user.email ?: "compte anonymisé"}."
        is UserProfileDto -> "Profil chargé : ${value.email ?: "compte anonymisé"}."
        is SessionTokens -> "Session renouvelée."
        Unit, null -> "Opération terminée."
        else -> "Opération terminée."
    }

    companion object {
        fun messageFor(error: NetworkError): String = when (error) {
            NetworkError.NoConnection -> "Pas de connexion au backend. Vérifiez l'adresse et le réseau."
            NetworkError.ServerUnavailable -> "Le serveur est indisponible. Réessayez plus tard."
            NetworkError.SessionExpired -> "Session expirée. Reconnectez-vous."
            NetworkError.AccessForbidden -> "Accès interdit pour ce compte."
            NetworkError.InvalidCredentials -> "Adresse e-mail ou mot de passe incorrect."
            is NetworkError.Validation -> error.fields.entries.joinToString(" · ") { "${it.key}: ${it.value}" }
                .ifBlank { error.message }
            is NetworkError.Http -> "Erreur HTTP ${error.status}: ${error.message}"
            is NetworkError.Unknown -> error.message
        }
    }
}
