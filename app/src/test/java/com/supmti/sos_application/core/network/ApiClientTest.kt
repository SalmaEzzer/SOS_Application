package com.supmti.sos_application.core.network

import java.io.IOException
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Url

class ApiClientTest {
    private interface Probe {
        @GET("probe") fun fetch(): Call<Unit>
        @GET fun dynamic(@Url url: String): Call<Unit>
        @GET("https://external.invalid/probe") fun absolute(): Call<Unit>
    }

    private val server = MockWebServer()
    private lateinit var client: ApiClient
    private lateinit var probe: Probe

    @Before
    fun setup() {
        server.start()
        val store = object : TokenStore {
            private var value: SessionTokens? = null
            override fun read() = value
            override fun write(tokens: SessionTokens) { value = tokens }
            override fun clear() { value = null }
        }
        client = ApiClient.createWithBaseUrl(store, server.url("/api/v1/").toString())
        probe = client.createService(Probe::class.java)
    }

    @After
    fun close() = server.close()

    private fun fetchAuthorization(): String? {
        server.enqueue(MockResponse.Builder().code(204).build())
        assertTrue(probe.fetch().execute().isSuccessful)
        val request = server.takeRequest()
        assertEquals("/api/v1/probe", request.url.encodedPath)
        return request.headers["Authorization"]
    }

    @Test
    fun existingServiceTracksGuestSessionAndRepositoryLogout() = runBlocking {
        assertNull(fetchAuthorization())
        client.sessionManager.update(SessionManagerTest.TEST_TOKENS)
        assertEquals("Bearer access-test", fetchAuthorization())
        server.enqueue(MockResponse.Builder().code(204).build())
        assertTrue(client.authRepository.logout() is NetworkResult.Success)
        assertEquals("/api/v1/auth/logout", server.takeRequest().url.encodedPath)
        assertEquals(SessionState.Guest, client.sessionManager.state.value)
        assertNull(fetchAuthorization())
    }

    private fun rotation(id: Int) = MockResponse.Builder().body(
        """{"accessToken":"a$id","refreshToken":"r$id","accessTokenExpiresIn":900,"refreshTokenExpiresIn":3600}"""
    ).build()

    @Test
    fun automaticAndExplicitRefreshShareSessionWithSosApi() = runBlocking {
        client.sessionManager.update(SessionManagerTest.TEST_TOKENS)
        server.enqueue(MockResponse.Builder().code(401).build())
        server.enqueue(rotation(1))
        server.enqueue(MockResponse.Builder().code(204).build())
        assertTrue(probe.fetch().execute().isSuccessful)
        assertEquals("Bearer access-test", server.takeRequest().headers["Authorization"])
        val refresh = server.takeRequest()
        assertEquals("/api/v1/auth/refresh", refresh.url.encodedPath)
        assertNull(refresh.headers["Authorization"])
        assertEquals("Bearer a1", server.takeRequest().headers["Authorization"])
        server.enqueue(MockResponse.Builder().body("""{"status":"UP","service":"SOS"}""").build())
        assertEquals("UP", client.api.health().status)
        assertEquals("Bearer a1", server.takeRequest().headers["Authorization"])
        server.enqueue(rotation(2))
        assertTrue(client.authRepository.refreshSession() is NetworkResult.Success)
        assertEquals("/api/v1/auth/refresh", server.takeRequest().url.encodedPath)
        assertEquals("Bearer a2", fetchAuthorization())
    }

    @Test
    fun rejectsAbsoluteAndDynamicForeignOriginsBeforeSending() {
        client.sessionManager.update(SessionManagerTest.TEST_TOKENS)
        MockWebServer().use { external ->
            external.start()
            external.enqueue(MockResponse.Builder().code(204).build())
            val base = server.url("/")
            for (call in listOf(
                probe.absolute(),
                probe.dynamic(external.url("/").toString()),
                probe.dynamic(base.newBuilder().scheme("https").build().toString()),
                probe.dynamic(base.newBuilder().host("external.invalid").build().toString()),
            )) {
                val failure = runCatching { call.execute() }.exceptionOrNull()
                assertTrue(failure is IOException && failure.message == "Requête hors de l'origine SOS interdite.")
            }
            assertEquals(0, external.requestCount)
            assertEquals(0, server.requestCount)
        }
    }

    @Test
    fun neitherServiceNorRefreshFollowsExternalRedirects() = runBlocking {
        client.sessionManager.update(SessionManagerTest.TEST_TOKENS)
        MockWebServer().use { external ->
            external.start()
            repeat(2) {
                external.enqueue(MockResponse.Builder().code(204).build())
                server.enqueue(MockResponse.Builder().code(307)
                    .addHeader("Location", external.url("/").toString()).build())
            }
            val response = probe.fetch().execute()
            response.errorBody()?.close()
            assertEquals(307, response.code())
            assertTrue(client.authRepository.refreshSession() is NetworkResult.Failure)
            assertEquals(2, server.requestCount)
            assertEquals(0, external.requestCount)
            assertEquals(SessionManagerTest.TEST_TOKENS, client.sessionManager.currentTokens())
        }
    }
}
