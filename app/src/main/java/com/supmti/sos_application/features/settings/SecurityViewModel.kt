package com.supmti.sos_application.features.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.annotations.SerializedName
import com.supmti.sos_application.R
import com.supmti.sos_application.core.network.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import retrofit2.Response
import retrofit2.http.*

internal class PasswordChange(
    @SerializedName("currentPassword") val current: String,
    @SerializedName("newPassword") val replacement: String,
)
internal class Deletion(@SerializedName("password") val password: String) {
    @SerializedName("confirmation") val confirmation = "ANONYMIZE"
}
internal class Deleted(@SerializedName("status") val status: String)

internal interface SecurityApi {
    @PUT("users/me/password")
    suspend fun change(@Tag session: SessionBinding, @Body body: PasswordChange): Response<Unit>

    @HTTP(method = "DELETE", path = "users/me", hasBody = true)
    suspend fun delete(@Tag session: SessionBinding, @Body body: Deletion): Response<Deleted>
}

internal enum class Operation { Password, Delete }

internal fun validate(operation: Operation, current: String, next: String, repeat: String, confirmed: Boolean): Int? =
    when {
        current.isBlank() || current.length > 128 -> R.string.auth_bad_password
        operation == Operation.Delete -> if (confirmed) null else R.string.delete_check
        next.isBlank() || next.length !in 12..128 -> R.string.auth_rules
        next != repeat -> R.string.auth_mismatch
        else -> null
    }

internal data class SecurityState(
    val busy: Boolean = false, val error: Int? = null, val completed: Operation? = null,
)

internal class SecurityViewModel(
    private val client: ApiClient,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModel() {
    private val sessions = client.sessionManager
    private val service = client.createService(SecurityApi::class.java)
    private val mutable = MutableStateFlow(SecurityState())
    val state = mutable.asStateFlow()

    fun reset() {
        if (!mutable.value.busy) mutable.value = SecurityState()
    }

    fun submit(generation: Long, operation: Operation, current: String, next: String, repeat: String, confirmed: Boolean) {
        if (mutable.value.busy || generation != sessions.generation() || sessions.currentTokens() == null) return
        validate(operation, current, next, repeat, confirmed)?.let {
            mutable.value = SecurityState(error = it)
            return
        }
        mutable.value = SecurityState(busy = true)
        viewModelScope.launch(dispatcher) {
            val binding = SessionBinding(generation, verifiesPassword = true)
            val error = try {
                when (operation) {
                    Operation.Password -> {
                        val response = service.change(binding, PasswordChange(current, next))
                        if (response.code() == 204) null else failure(response, generation)
                    }
                    Operation.Delete -> {
                        val response = service.delete(binding, Deletion(current))
                        if (response.isSuccessful && response.body()?.status == "ANONYMIZED") null
                        else failure(response, generation)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                message(ApiErrorMapper.fromThrowable(e))
            }
            mutable.value = when {
                sessions.generation() != generation -> SecurityState()
                error != null -> SecurityState(error = error)
                else -> {
                    sessions.clearForLogout(generation)
                    if (sessions.generation() == generation + 1 && sessions.currentTokens() == null)
                        SecurityState(completed = operation) else SecurityState()
                }
            }
        }
    }

    private suspend fun failure(response: Response<*>, generation: Long): Int {
        response.errorBody()?.close()
        if (response.code() != 401) return message(ApiErrorMapper.fromHttp(response.code(), null))
        if (sessions.generation() != generation) return R.string.auth_expired
        // A safe GET can refresh an expired JWT. Never retry a destructive request automatically.
        val bearer = response.raw().request.header("Authorization")
        return when (val probe = client.authRepository.currentProfile()) {
            is NetworkResult.Failure -> message(probe.error)
            is NetworkResult.Success -> if (bearer == "Bearer ${sessions.currentTokens()?.accessToken}")
                R.string.wrong_current else R.string.security_retry
        }
    }

    private fun message(error: NetworkError) = when (error) {
        NetworkError.NoConnection -> R.string.auth_offline
        NetworkError.ServerUnavailable -> R.string.auth_server
        NetworkError.SessionExpired -> R.string.auth_expired
        else -> R.string.auth_failure
    }
}
