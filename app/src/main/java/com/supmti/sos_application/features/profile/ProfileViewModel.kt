package com.supmti.sos_application.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.supmti.sos_application.R
import com.supmti.sos_application.core.network.*
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class ProfileState(
    val profile: UserProfileDto? = null,
    val loading: Boolean = false,
    val editing: Boolean = false,
    val saved: Boolean = false,
    val error: Int? = null,
)

internal class ProfileViewModel(
    client: ApiClient,
    private val generation: Long,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModel() {
    private val sessions = client.sessionManager
    private val repository = ProfileRepository(client)
    private val mutable = MutableStateFlow(ProfileState())
    val state = mutable.asStateFlow()

    private fun active() = sessions.generation() == generation &&
        sessions.state.value == SessionState.Authenticated

    init {
        viewModelScope.launch(dispatcher) {
            sessions.generations.collect {
                if (!active()) mutable.value = ProfileState()
            }
        }
        load()
    }

    fun load() = request(false) { repository.load() }

    fun edit(enabled: Boolean) {
        if (active() && !mutable.value.loading && mutable.value.profile != null) {
            mutable.value = mutable.value.copy(editing = enabled, error = null, saved = false)
        }
    }

    fun save(edit: ProfileEdit) {
        val current = mutable.value
        if (!current.editing || !edit.valid || current.profile == null) return
        val changes = edit.changes(current.profile)
        if (changes.size() == 0) return
        request(true) { repository.update(generation, changes) }
    }

    private fun request(saving: Boolean, block: suspend () -> NetworkResult<UserProfileDto>) {
        if (!active() || mutable.value.loading) return
        mutable.value = mutable.value.copy(loading = true, error = null, saved = false)
        viewModelScope.launch(dispatcher) {
            val response = block()
            if (!active()) return@launch
            when (response) {
                is NetworkResult.Success -> mutable.value = ProfileState(profile = response.value, saved = saving)
                is NetworkResult.Failure -> {
                    if (response.error == NetworkError.SessionExpired) {
                        sessions.expire(generation)
                        return@launch
                    }
                    val message = when (response.error) {
                        NetworkError.NoConnection -> R.string.auth_offline
                        NetworkError.ServerUnavailable -> R.string.auth_server
                        is NetworkError.Validation -> R.string.auth_validation
                        else -> R.string.auth_failure
                    }
                    mutable.value = mutable.value.copy(loading = false, error = message)
                }
            }
        }
    }
}
