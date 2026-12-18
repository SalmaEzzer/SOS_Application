package com.supmti.sos_application.features.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonObject
import com.supmti.sos_application.core.Language
import com.supmti.sos_application.core.LanguageStore
import com.supmti.sos_application.core.network.*
import com.supmti.sos_application.features.profile.ProfileRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class Sync { Idle, Pending, Failed, Saved }

internal class LanguageViewModel(
    private val store: LanguageStore,
    client: ApiClient,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModel() {
    private val sessions = client.sessionManager
    private val repository = ProfileRepository(client)
    val language = store.language
    private val mutable = MutableStateFlow(Sync.Idle)
    val sync = mutable.asStateFlow()

    init {
        viewModelScope.launch(dispatcher) { sessions.generations.collect { mutable.value = Sync.Idle } }
    }

    fun select(choice: Language) {
        if (mutable.value == Sync.Pending) return
        val generation = sessions.generation()
        store.select(choice)
        if (sessions.currentTokens() == null) return
        mutable.value = Sync.Pending
        viewModelScope.launch(dispatcher) {
            val changes = JsonObject().apply { addProperty("preferredLocale", choice.tag) }
            val result = repository.update(generation, changes)
            if (sessions.generation() == generation) {
                mutable.value = if (result is NetworkResult.Success && result.value.preferredLocale == choice.tag)
                    Sync.Saved else Sync.Failed
            }
        }
    }
}
