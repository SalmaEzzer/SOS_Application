package com.supmti.sos_application.features.settings

import com.google.gson.JsonParser
import com.supmti.sos_application.R
import com.supmti.sos_application.core.Language
import com.supmti.sos_application.core.LanguageStore
import com.supmti.sos_application.core.network.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SettingsTest {
    private val server = MockWebServer()
    private var preference: String? = null
    private fun reopen() = LanguageStore(preference) { preference = it }
    private val languages = reopen()
    private lateinit var client: ApiClient
    private val sessions get() = client.sessionManager
    private val security by lazy { SecurityViewModel(client, Dispatchers.Unconfined) }
    private val choice by lazy { LanguageViewModel(languages, client, Dispatchers.Unconfined) }
    private val next = "n".repeat(12)
    private val user = """{"id":"1","preferredLocale":"ar-MA","status":"ACTIVE","createdAt":"2026-01-01T00:00:00Z"}"""
    private val rotated = """{"user":$user,"accessToken":"rotated","refreshToken":"new-fixture"}"""

    @Before fun start() {
        server.start()
        client = ApiClient.createWithBaseUrl(object : TokenStore {
            override fun read() = SessionManagerTest.TEST_TOKENS
            override fun write(tokens: SessionTokens) = Unit
            override fun clear() = Unit
        }, server.url("/api/v1/").toString(), languages)
    }

    @After fun close() = server.close()
    private fun reply(code: Int, body: String = "") {
        server.enqueue(MockResponse.Builder().code(code).body(body).build())
    }

    private fun submit(op: Operation, generation: Long = sessions.generation()): SecurityState = runBlocking {
        security.submit(generation, op, "fixture", next, next, true)
        withTimeout(5000) { security.state.first { !it.busy } }
    }

    @Test fun passwordBoundsAndConfirmation() {
        for (n in listOf(11, 12, 128, 129)) {
            val value = "n".repeat(n)
            assertEquals(n in 12..128, validate(Operation.Password, "old", value, value, false) == null)
        }
        assertEquals(R.string.auth_mismatch, validate(Operation.Password, "old", next, "", false))
        assertNotNull(validate(Operation.Password, " ", next, next, false))
    }

    @Test fun deletionNeedsConfirmation() {
        security.submit(sessions.generation(), Operation.Delete, "old", "", "", false)
        assertEquals(R.string.delete_check, security.state.value.error)
        assertEquals(0, server.requestCount)
    }

    @Test fun wrongPasswordDoesNotRefreshOrExpire() {
        for (op in Operation.entries) {
            reply(401)
            reply(200, user)
            assertEquals(R.string.wrong_current, submit(op).error)
            assertEquals(if (op == Operation.Delete) "DELETE" else "PUT", server.takeRequest().method)
            assertEquals("GET", server.takeRequest().method)
            assertEquals(SessionState.Authenticated, sessions.state.value)
        }
        assertEquals(4, server.requestCount)
    }

    @Test fun expiredJwtUsesSafeProbeWithoutReplayingDeletion() {
        reply(401)
        reply(401)
        reply(200, rotated)
        reply(200, user)
        assertEquals(R.string.security_retry, submit(Operation.Delete).error)
        assertEquals(listOf("DELETE", "GET", "POST", "GET"), List(4) { server.takeRequest().method })
        assertEquals(SessionState.Authenticated, sessions.state.value)
    }

    @Test fun serverFailurePreservesSession() {
        reply(503)
        assertEquals(R.string.auth_server, submit(Operation.Password).error)
        assertNotNull(sessions.currentTokens())
    }

    @Test fun successClearsOnlyCurrentSession() {
        reply(204)
        assertEquals(Operation.Password, submit(Operation.Password).completed)
        assertNull(sessions.currentTokens())
        assertEquals("/api/v1/users/me/password", server.takeRequest().url.encodedPath)
    }

    @Test fun deleteSendsExactConfirmation() {
        reply(200, """{"status":"ANONYMIZED"}""")
        assertEquals(Operation.Delete, submit(Operation.Delete).completed)
        val sent = server.takeRequest()
        assertEquals("ANONYMIZE", JsonParser.parseString(sent.body!!.utf8()).asJsonObject["confirmation"].asString)
        assertNull(sessions.currentTokens())
    }

    @Test fun oldActionsCannotReachNewAccount() {
        val generation = sessions.generation()
        sessions.update(SessionManagerTest.TEST_TOKENS.copy(accessToken = "second"))
        for (op in Operation.entries) assertNull(submit(op, generation).completed)
        assertEquals(0, server.requestCount)
    }

    @Test fun lateSuccessCannotClearNewSession() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                sessions.update(SessionManagerTest.TEST_TOKENS.copy(accessToken = "second"))
                return if (request.method == "PUT") MockResponse.Builder().code(204).build()
                    else MockResponse.Builder().body("""{"status":"ANONYMIZED"}""").build()
            }
        }
        for (op in Operation.entries) {
            assertNull(submit(op).completed)
            assertEquals("second", sessions.currentTokens()?.accessToken)
        }
    }

    @Test fun guestLanguagePersistsWithoutNetwork() {
        sessions.clearForLogout()
        assertEquals(Language.French, languages.language.value)
        choice.select(Language.Arabic)
        assertEquals(Language.Arabic, reopen().language.value)
        assertEquals(0, server.requestCount)
    }

    private interface Probe {
        @retrofit2.http.GET("resources?locale=fr-MA")
        fun get(): retrofit2.Call<Unit>
    }

    @Test fun sameRetrofitServiceUsesLiveHeaderAndPreservesQuery() {
        sessions.clearForLogout()
        val probe = client.createService(Probe::class.java)
        for (language in Language.entries) {
            languages.select(language)
            reply(204)
            assertTrue(probe.get().execute().isSuccessful)
            val request = server.takeRequest()
            assertEquals(language.tag, request.headers["Accept-Language"])
            assertEquals("fr-MA", request.url.queryParameter("locale"))
            assertNull(request.headers["Authorization"])
        }
    }

    @Test fun accountLanguageWinsAtLogin() = runBlocking {
        sessions.clearForLogout()
        reply(200, rotated)
        assertTrue(client.authRepository.login(LoginRequest("demo@example.test", next)) is NetworkResult.Success)
        assertEquals(Language.Arabic, reopen().language.value)
    }

    @Test fun patchLocaleOnly() = runBlocking {
        reply(200, user)
        choice.select(Language.Arabic)
        assertEquals(Sync.Saved, withTimeout(5000) { choice.sync.first { it != Sync.Pending } })
        val sent = server.takeRequest()
        assertEquals("ar-MA", sent.headers["Accept-Language"])
        assertEquals("""{"preferredLocale":"ar-MA"}""", sent.body!!.utf8())
    }

    @Test fun syncFailureKeepsLocalChoice() = runBlocking {
        reply(503)
        choice.select(Language.Arabic)
        assertEquals(Sync.Failed, withTimeout(5000) { choice.sync.first { it != Sync.Pending } })
        assertEquals(Language.Arabic, reopen().language.value)
        assertNotNull(sessions.currentTokens())
    }
}
