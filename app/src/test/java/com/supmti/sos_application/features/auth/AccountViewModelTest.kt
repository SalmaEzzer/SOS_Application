package com.supmti.sos_application.features.auth

import com.supmti.sos_application.R
import com.supmti.sos_application.core.network.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class AccountViewModelTest {
    private val server = MockWebServer()
    private lateinit var model: AccountViewModel
    private lateinit var sessions: SessionManager
    private val email = "test@example.test"
    private val password = "x".repeat(12)

    @Before fun setup() {
        server.start()
        val client = ApiClient.createWithBaseUrl(object : TokenStore {
            override fun read(): SessionTokens? = null
            override fun write(tokens: SessionTokens) = Unit
            override fun clear() = Unit
        }, server.url("/api/v1/").toString())
        sessions = client.sessionManager
        model = AccountViewModel(client.authRepository, Dispatchers.Unconfined)
    }

    @After fun close() = server.close()

    private fun finish() = runBlocking {
        withTimeout(5000) { model.state.first { !it.loading } }
    }

    private fun success(code: Int = 200) = MockResponse.Builder().code(code).body(
        """{"user":{},"accessToken":"test","accessTokenExpiresIn":900,"refreshToken":"fixture","refreshTokenExpiresIn":60}"""
    )

    @Test fun loginFields() {
        model.submit(false, "invalid", " ")
        assertEquals(setOf(Field.Email, Field.Password), finish().errors.keys)
        assertEquals(0, server.requestCount)
    }

    @Test fun login() {
        server.enqueue(success().build())
        model.submit(false, email, password)
        finish()
        assertTrue(sessions.state.value.canOpenPrivateArea())
        assertEquals("/api/v1/auth/login", server.takeRequest().url.encodedPath)
    }

    @Test fun rejectedCredentials() {
        server.enqueue(MockResponse.Builder().code(401).build())
        model.submit(false, email, password)
        assertEquals(R.string.auth_invalid, finish().message)
        assertFalse(sessions.state.value.canOpenPrivateArea())
    }

    @Test fun offline() {
        server.close()
        model.submit(false, email, password)
        assertEquals(R.string.auth_offline, finish().message)
    }

    @Test fun registrationLimits() {
        for (size in listOf(11, 129)) {
            val value = "a".repeat(size)
            model.submit(true, email, value, "n".repeat(121), value)
            assertEquals(setOf(Field.Name, Field.Password), finish().errors.keys)
        }
        assertEquals(0, server.requestCount)
    }

    @Test fun mismatch() {
        model.submit(true, email, password, confirmation = "other")
        assertEquals(R.string.auth_mismatch, finish().errors[Field.Confirmation])
        assertEquals(0, server.requestCount)
    }

    @Test fun registrationCreatesSession() {
        server.enqueue(success(201).build())
        model.submit(true, email, password, confirmation = password)
        finish()
        assertTrue(sessions.state.value.canOpenPrivateArea())
        assertEquals("/api/v1/auth/register", server.takeRequest().url.encodedPath)
    }

    @Test fun doubleSubmit() {
        server.enqueue(success().bodyDelay(300, TimeUnit.MILLISECONDS).build())
        repeat(2) { model.submit(false, email, password) }
        assertTrue(model.state.value.loading)
        finish()
        assertEquals(1, server.requestCount)
    }

    @Test fun guestCannotOpenFavorites() {
        assertFalse(sessions.state.value.canOpenPrivateArea())
        assertEquals(0, server.requestCount)
    }

    @Test fun expiredSessionClosesPrivateAccess() {
        sessions.update(SessionManagerTest.TEST_TOKENS)
        assertTrue(sessions.state.value.canOpenPrivateArea())
        sessions.expire()
        assertFalse(sessions.state.value.canOpenPrivateArea())
    }

    @Test fun serviceUnavailable() {
        server.enqueue(MockResponse.Builder().code(503).build())
        model.submit(false, email, password)
        assertEquals(R.string.auth_server, finish().message)
    }
}
