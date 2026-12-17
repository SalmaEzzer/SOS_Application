package com.supmti.sos_application.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.supmti.sos_application.core.network.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal enum class LogoutState { Idle, Pending, Confirmed, LocalOnly, Failed }

// Owned by the navigation host so rotation or leaving Profile cannot swallow a local-only logout.
internal class LogoutViewModel(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModel() {
    private val mutable = MutableStateFlow(LogoutState.Idle)
    val state = mutable.asStateFlow()

    fun consume() { mutable.value = LogoutState.Idle }

    fun logout(client: ApiClient) {
        if (!mutable.compareAndSet(LogoutState.Idle, LogoutState.Pending)) return
        val generation = client.sessionManager.generation()
        viewModelScope.launch(dispatcher) {
            if (generation != client.sessionManager.generation()) {
                mutable.value = LogoutState.Idle
                return@launch
            }
            val result = try {
                client.authRepository.logout()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            mutable.value = when {
                client.sessionManager.generation() != generation &&
                    client.sessionManager.state.value == SessionState.Authenticated -> LogoutState.Idle
                client.sessionManager.currentTokens() != null ||
                    client.sessionManager.state.value != SessionState.Guest -> LogoutState.Failed
                result is NetworkResult.Success -> LogoutState.Confirmed
                else -> LogoutState.LocalOnly
            }
        }
    }
}
