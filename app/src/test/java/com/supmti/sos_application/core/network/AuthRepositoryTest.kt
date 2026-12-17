package com.supmti.sos_application.core.network

import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class AuthRepositoryTest {
    @Test
    fun logoutRevokesServerSessionAndAlwaysClearsLocalTokens() = runBlocking {
        val server = MockWebServer()
        server.enqueue(MockResponse.Builder().code(204).build())
        server.start()
        try {
            val manager = SessionManager(MemoryTokenStore(SessionManagerTest.TEST_TOKENS))
            val (api, refresher) = createDependencies(server, manager)
            val result = AuthRepository(api, manager, refresher).logout()
            val request = server.takeRequest()
            assertTrue(result is NetworkResult.Success)
            assertEquals("/api/v1/auth/logout", request.url.encodedPath)
            assertEquals("refresh-test", com.google.gson.Gson()
                .fromJson(request.body?.utf8().orEmpty(), RefreshRequest::class.java).refreshToken)
            assertEquals(SessionState.Guest, manager.state.value)
            assertEquals(null, manager.currentTokens())
        } finally {
            server.close()
        }
    }

    @Test
    fun temporaryRefreshFailureKeepsSessionForNetworkRecovery() {
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                MockResponse.Builder().code(503).build()
        }
        server.start()
        try {
            val manager = SessionManager(MemoryTokenStore(SessionManagerTest.TEST_TOKENS))
            val (_, refresher) = createDependencies(server, manager)
            val result = refresher.refresh("refresh-test")
            assertTrue(result is RefreshOutcome.TemporaryFailure)
            assertEquals(SessionState.Authenticated, manager.state.value)
            assertEquals("refresh-test", manager.currentTokens()?.refreshToken)
        } finally {
            server.close()
        }
    }

    private fun createDependencies(server: MockWebServer, manager: SessionManager): Pair<SosApi, TokenRefresher> {
        val retrofit = Retrofit.Builder()
            .baseUrl(server.url("/api/v1/"))
            .client(OkHttpClient())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        val refresher = TokenRefresher(retrofit.create(TokenRefreshApi::class.java), manager)
        return retrofit.create(SosApi::class.java) to refresher
    }

    private class MemoryTokenStore(initial: SessionTokens? = null) : TokenStore {
        private var tokens = initial
        override fun read(): SessionTokens? = tokens
        override fun write(tokens: SessionTokens) { this.tokens = tokens }
        override fun clear() { tokens = null }
    }
}
