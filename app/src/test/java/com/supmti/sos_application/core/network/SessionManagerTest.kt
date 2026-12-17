package com.supmti.sos_application.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionManagerTest {
    @Test
    fun storesAndClearsTokensWithoutPersistingPasswords() {
        val store = MemoryTokenStore()
        val sessions = SessionManager(store)
        assertEquals(SessionState.Guest, sessions.state.value)

        sessions.update(TEST_TOKENS)
        assertEquals(SessionState.Authenticated, sessions.state.value)
        assertEquals(TEST_TOKENS, sessions.currentTokens())

        sessions.expire()
        assertEquals(SessionState.SessionExpired, sessions.state.value)
        assertNull(sessions.currentTokens())
        assertNull(store.read())
    }

    @Test
    fun logoutReturnsToGuestRatherThanExpired() {
        val sessions = SessionManager(MemoryTokenStore(TEST_TOKENS))
        sessions.clearForLogout()
        assertEquals(SessionState.Guest, sessions.state.value)
    }

    private class MemoryTokenStore(initial: SessionTokens? = null) : TokenStore {
        private var tokens = initial
        override fun read(): SessionTokens? = tokens
        override fun write(tokens: SessionTokens) { this.tokens = tokens }
        override fun clear() { tokens = null }
    }

    companion object {
        val TEST_TOKENS = SessionTokens("access-test", 900, "refresh-test", 604_800)
    }
}
