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
    private var sessionGeneration = 0L
    private val mutableState = MutableStateFlow(
        if (tokens == null) SessionState.Guest else SessionState.Authenticated,
    )

    val state: StateFlow<SessionState> = mutableState.asStateFlow()

    fun currentTokens(): SessionTokens? = synchronized(lock) { tokens }

    fun generation(): Long = synchronized(lock) { sessionGeneration }

    fun saveIfCurrent(
        expectedRefreshToken: String,
        expectedGeneration: Long,
        session: AuthSessionResponse,
    ): SessionTokens? = synchronized(lock) {
        if (sessionGeneration != expectedGeneration || tokens?.refreshToken != expectedRefreshToken) {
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

    fun save(session: AuthSessionResponse) = synchronized(lock) {
        val updated = SessionTokens(
            session.accessToken,
            session.accessTokenExpiresIn,
            session.refreshToken,
            session.refreshTokenExpiresIn,
        )
        tokenStore.write(updated)
        tokens = updated
        mutableState.value = SessionState.Authenticated
    }

    fun update(tokens: SessionTokens) = synchronized(lock) {
        tokenStore.write(tokens)
        this.tokens = tokens
        mutableState.value = SessionState.Authenticated
    }

    fun clearForLogout() = synchronized(lock) {
        tokenStore.clear()
        tokens = null
        sessionGeneration++
        mutableState.value = SessionState.Guest
    }

    fun expire() = synchronized(lock) {
        tokenStore.clear()
        tokens = null
        sessionGeneration++
        mutableState.value = SessionState.SessionExpired
    }
}
