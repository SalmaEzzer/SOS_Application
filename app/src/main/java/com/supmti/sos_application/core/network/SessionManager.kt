package com.supmti.sos_application.core.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface SessionState {
    data object Guest : SessionState
    data object Authenticated : SessionState
    data object SessionExpired : SessionState
}

class SessionManager(private val tokenStore: TokenStore) {
    private val lock = Any()
    private var tokens: SessionTokens? = tokenStore.read()
    // A login replaces the account, a token refresh keeps the same account.
    private val sessionGeneration = MutableStateFlow(0L)
    val generations = sessionGeneration.asStateFlow()
    private val mutableState = MutableStateFlow(
        if (tokens == null) SessionState.Guest else SessionState.Authenticated,
    )

    val state: StateFlow<SessionState> = mutableState.asStateFlow()

    fun currentTokens(): SessionTokens? = synchronized(lock) { tokens }

    fun generation(): Long = synchronized(lock) { sessionGeneration.value }

    fun saveIfCurrent(
        expectedRefreshToken: String,
        expectedGeneration: Long,
        session: AuthSessionResponse,
    ): SessionTokens? = synchronized(lock) {
        if (sessionGeneration.value != expectedGeneration || tokens?.refreshToken != expectedRefreshToken) {
            return@synchronized null
        }
        val updated = SessionTokens(
            session.accessToken,
            session.accessTokenExpiresIn,
            session.refreshToken,
            session.refreshTokenExpiresIn,
        )
        tokenStore.write(updated)
        tokens = updated
        mutableState.value = SessionState.Authenticated
        updated
    }

    fun save(session: AuthSessionResponse, expectedGeneration: Long = generation()): Boolean = synchronized(lock) {
        if (sessionGeneration.value != expectedGeneration) return@synchronized false
        val updated = SessionTokens(
            session.accessToken,
            session.accessTokenExpiresIn,
            session.refreshToken,
            session.refreshTokenExpiresIn,
        )
        tokenStore.write(updated)
        tokens = updated
        sessionGeneration.value++
        mutableState.value = SessionState.Authenticated
        true
    }

    fun update(tokens: SessionTokens) = synchronized(lock) {
        tokenStore.write(tokens)
        this.tokens = tokens
        sessionGeneration.value++
        mutableState.value = SessionState.Authenticated
    }

    fun clearForLogout(expectedGeneration: Long? = null) = synchronized(lock) {
        if (expectedGeneration != null && expectedGeneration != sessionGeneration.value) return@synchronized
        tokenStore.clear()
        tokens = null
        sessionGeneration.value++
        mutableState.value = SessionState.Guest
    }

    fun expire(expectedGeneration: Long? = null) = synchronized(lock) {
        if (expectedGeneration != null && expectedGeneration != sessionGeneration.value) return@synchronized
        tokenStore.clear()
        tokens = null
        sessionGeneration.value++
        mutableState.value = SessionState.SessionExpired
    }
}
