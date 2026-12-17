package com.supmti.sos_application.core.network

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class BackendAuthSmokeTest {
    @Test
    fun emulatorCanReachBackendAndCompleteAuthSessionLifecycle() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = EncryptedTokenStore(context)
        store.clear()
        val client = ApiClient.create(store)

        val health = client.authRepository.health()
        assertTrue("GET /health failed: $health", health is NetworkResult.Success)
        assertEquals("UP", (health as NetworkResult.Success).value.status)

        val email = "android-${UUID.randomUUID()}@example.test"
        val password = "Temporary-Android-Test-42"
        val registered = client.authRepository.register(RegisterRequest(email, password, "Android test", "fr-MA"))
        assertTrue("Registration failed: $registered", registered is NetworkResult.Success)
        assertEquals(SessionState.Authenticated, client.sessionManager.state.value)

        assertTrue(client.authRepository.logout() is NetworkResult.Success)
        assertEquals(SessionState.Guest, client.sessionManager.state.value)

        val login = client.authRepository.login(LoginRequest(email, password))
        assertTrue("Login failed: $login", login is NetworkResult.Success)
        val profile = client.authRepository.currentProfile()
        assertTrue("Profile request failed: $profile", profile is NetworkResult.Success)
        assertEquals(email, (profile as NetworkResult.Success).value.email)

        val beforeRefresh = client.sessionManager.currentTokens()?.refreshToken
        val refresh = client.authRepository.refreshSession()
        assertTrue("Refresh failed: $refresh", refresh is NetworkResult.Success)
        assertTrue(beforeRefresh != client.sessionManager.currentTokens()?.refreshToken)

        assertTrue(client.authRepository.logout() is NetworkResult.Success)
        assertEquals(SessionState.Guest, client.sessionManager.state.value)
        assertEquals(null, store.read())
    }

    @Test
    fun unavailableBackendDoesNotEraseAnAuthenticatedSession() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = EncryptedTokenStore(context)
        store.clear()
        val client = ApiClient.createWithBaseUrl(store, "http://10.0.2.2:18081/api/v1/")
        val existing = SessionTokens("access-test", 900, "refresh-test", 604_800)
        client.sessionManager.update(existing)

        val result = client.authRepository.health()

        assertEquals(NetworkResult.Failure(NetworkError.NoConnection), result)
        assertEquals(SessionState.Authenticated, client.sessionManager.state.value)
        assertEquals(existing, client.sessionManager.currentTokens())
        client.sessionManager.clearForLogout()
    }
}
