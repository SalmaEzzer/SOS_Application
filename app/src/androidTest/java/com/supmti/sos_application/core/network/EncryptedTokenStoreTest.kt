package com.supmti.sos_application.core.network

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EncryptedTokenStoreTest {
    @Test
    fun tokensRoundTripEncryptedAndCanBeCleared() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = EncryptedTokenStore(context)
        store.clear()
        val tokens = SessionTokens("private-access-value", 900, "private-refresh-value", 604_800)

        store.write(tokens)
        assertEquals(tokens, store.read())
        val rawPreference = context.getSharedPreferences("sos_secure_session_v1", 0)
            .getString("encrypted_tokens", "")
        assertFalse(rawPreference.orEmpty().contains(tokens.accessToken))
        assertFalse(rawPreference.orEmpty().contains(tokens.refreshToken))

        store.clear()
        assertEquals(null, store.read())
    }
}
