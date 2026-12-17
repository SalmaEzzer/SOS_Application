package com.supmti.sos_application.features.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.supmti.sos_application.R
import com.supmti.sos_application.core.network.*
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal fun SessionState.canOpenPrivateArea() = this == SessionState.Authenticated

internal enum class Field { Name, Email, Password, Confirmation }

internal data class AccountState(
    val loading: Boolean = false,
    val errors: Map<Field, Int> = emptyMap(),
    val message: Int? = null,
)

internal class AccountViewModel(
    private val repository: AuthRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModel() {
    private val mutable = MutableStateFlow(AccountState())
    val state = mutable.asStateFlow()

    fun reset() {
        if (!mutable.value.loading) mutable.value = AccountState()
    }

    fun edit(field: Field) {
        val old = mutable.value
        mutable.value = old.copy(errors = old.errors - field, message = null)
    }

    fun submit(register: Boolean, email: String, password: String, name: String = "", confirmation: String = "") {
        if (mutable.value.loading) return
        val address = email.trim()
        val displayName = name.trim().ifBlank { null }
        val errors = buildMap {
            if (address.length > 320 || !EMAIL.matches(address)) put(Field.Email, R.string.auth_bad_email)
            if (password.isBlank() || password.length > 128 || (register && password.length < 12)) {
                put(Field.Password, if (register) R.string.auth_rules else R.string.auth_bad_password)
            }
            if (register && (displayName?.length ?: 0) > 120) put(Field.Name, R.string.auth_bad_name)
            if (register && confirmation != password) put(Field.Confirmation, R.string.auth_mismatch)
        }
        if (errors.isNotEmpty()) {
            mutable.value = AccountState(errors = errors)
            return
        }
        mutable.value = AccountState(loading = true)
        viewModelScope.launch(dispatcher) {
            val result = if (register) {
                repository.register(RegisterRequest(address, password, displayName))
            } else {
                repository.login(LoginRequest(address, password))
            }
            // SessionManager drives navigation on success. Never retain the response in UI state.
            mutable.value = when (result) {
                is NetworkResult.Success -> AccountState()
                is NetworkResult.Failure -> AccountState(message = messageFor(result.error))
            }
        }
    }

    private fun messageFor(error: NetworkError) = when (error) {
        NetworkError.InvalidCredentials -> R.string.auth_invalid
        NetworkError.NoConnection -> R.string.auth_offline
        NetworkError.ServerUnavailable -> R.string.auth_server
        NetworkError.SessionExpired -> R.string.auth_expired
        is NetworkError.Validation -> R.string.auth_validation
        is NetworkError.Http -> when (error.status) {
            409 -> R.string.auth_conflict
            429 -> R.string.auth_limit
            else -> R.string.auth_failure
        }
        else -> R.string.auth_failure
    }

    private companion object {
        val EMAIL = Regex("""[^\s@]+@[^\s@.]+(?:\.[^\s@.]+)+""")
    }
}
