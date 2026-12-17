package com.supmti.sos_application.core.network

import com.google.gson.Gson
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class TokenRefreshConcurrencyTest {
    @Test
    fun logoutDuringRefreshCannotRestoreTheSession() {
        val server = MockWebServer()
        val refreshStarted = CountDownLatch(1)
        val finishRefresh = CountDownLatch(1)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                refreshStarted.countDown()
                if (!finishRefresh.await(5, TimeUnit.SECONDS)) return MockResponse.Builder().code(500).build()
                return json(
                    200,
                    """{"user":{"id":"id","email":"user@example.test","displayName":"Test","phoneNumber":null,"preferredLocale":"fr-MA","status":"ACTIVE","createdAt":"2026-01-01T00:00:00Z"},"accessToken":"new-access","accessTokenExpiresIn":900,"refreshToken":"new-refresh","refreshTokenExpiresIn":604800}""",
                )
            }
        }
        server.start()
        try {
            val sessions = SessionManager(MemoryTokenStore(SessionManagerTest.TEST_TOKENS))
            val refreshApi = Retrofit.Builder()
                .baseUrl(server.url("/api/v1/"))
                .client(OkHttpClient())
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(TokenRefreshApi::class.java)
            val refresher = TokenRefresher(refreshApi, sessions)
            val outcome = AtomicReference<RefreshOutcome>()
            val executor = Executors.newSingleThreadExecutor()
            try {
                val refresh = executor.submit { outcome.set(refresher.refresh("refresh-test")) }
                assertEquals(true, refreshStarted.await(5, TimeUnit.SECONDS))
                sessions.clearForLogout()
                finishRefresh.countDown()
                refresh.get(5, TimeUnit.SECONDS)
            } finally {
                finishRefresh.countDown()
                executor.shutdownNow()
            }
            assertEquals(RefreshOutcome.Expired, outcome.get())
            assertNull(sessions.currentTokens())
            assertEquals(SessionState.Guest, sessions.state.value)
        } finally {
            server.close()
        }
    }

    @Test
    fun simultaneousUnauthorizedRequestsShareOneRotatedRefreshToken() {
        val server = MockWebServer()
        val unauthorizedRequests = CountDownLatch(2)
        var refreshCalls = 0
        val gson = Gson()
        val updatedSession = AuthSessionResponse(
            UserProfileDto("user-id", "user@example.test", "Test", null, "fr-MA", "ACTIVE", "2026-01-01T00:00:00Z"),
            "new-access-token", 900, "new-refresh-token", 604_800,
        )
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.url.encodedPath.endsWith("/auth/refresh")) {
                    synchronized(this) { refreshCalls++ }
                    return json(200, gson.toJson(updatedSession))
                }
                if (request.headers["Authorization"] == "Bearer new-access-token") {
                    return json(200, "{\"ok\":true}")
                }
                unauthorizedRequests.countDown()
                if (!unauthorizedRequests.await(5, TimeUnit.SECONDS)) {
                    return json(500, "{}")
                }
                return json(401, "{}")
            }
        }
        server.start()
        try {
            val sessions = SessionManager(MemoryTokenStore(SessionManagerTest.TEST_TOKENS))
            val refreshApi = Retrofit.Builder()
                .baseUrl(server.url("/api/v1/"))
                .client(OkHttpClient())
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(TokenRefreshApi::class.java)
            val refresher = TokenRefresher(refreshApi, sessions)
            val client = OkHttpClient.Builder()
                .addInterceptor(AuthInterceptor(sessions))
                .authenticator(SessionAuthenticator(sessions, refresher))
                .build()
            val executor = Executors.newFixedThreadPool(2)
            try {
                val calls = (1..2).map {
                    executor.submit<Int> {
                        client.newCall(Request.Builder().url(server.url("/api/v1/users/me")).build())
                            .execute().use { it.code }
                    }
                }
                assertEquals(listOf(200, 200), calls.map { it.get(10, TimeUnit.SECONDS) }.sorted())
            } finally {
                executor.shutdownNow()
            }
            assertEquals(1, refreshCalls)
            assertEquals("new-refresh-token", sessions.currentTokens()?.refreshToken)
        } finally {
            server.close()
        }
    }

    private fun json(code: Int, body: String) = MockResponse.Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()

    private class MemoryTokenStore(initial: SessionTokens? = null) : TokenStore {
        private var tokens = initial
        override fun read(): SessionTokens? = tokens
        override fun write(tokens: SessionTokens) { this.tokens = tokens }
        override fun clear() { tokens = null }
    }
}
