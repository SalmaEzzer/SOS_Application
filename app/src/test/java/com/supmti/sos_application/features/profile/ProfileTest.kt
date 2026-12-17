package com.supmti.sos_application.features.profile

import com.google.gson.JsonParser
import com.supmti.sos_application.R
import com.supmti.sos_application.core.network.*
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.Dispatcher
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ProfileTest {
    private val server = MockWebServer()
    private lateinit var client: ApiClient
    private val sessions get() = client.sessionManager
    private var stored: SessionTokens? = null
    private val profile = """{"id":"1","displayName":"Alpha","phone":"123","email":"a@example.test",
        "preferredLocale":"fr-MA","status":"ACTIVE","createdAt":"2026-01-01T00:00:00Z"}"""

    @Before fun start() {
        server.start()
        client = ApiClient.createWithBaseUrl(object : TokenStore {
            override fun read() = stored
            override fun write(tokens: SessionTokens) { stored = tokens }
            override fun clear() { stored = null }
        }, server.url("/api/v1/").toString())
        sessions.update(SessionManagerTest.TEST_TOKENS)
    }

    @After fun stop() = server.close()

    private fun model() = ProfileViewModel(client, sessions.generation(), Dispatchers.Unconfined)
    private fun ProfileViewModel.finish() = runBlocking {
        withTimeout(5000) { state.first { !it.loading } }
    }
    private fun reply(code: Int) = server.enqueue(MockResponse.Builder().code(code).build())
    private fun loaded(body: String = profile): ProfileViewModel {
        server.enqueue(MockResponse.Builder().body(body).build())
        val vm = model()
        assertNotNull(vm.finish().profile)
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/users/me", request.url.encodedPath)
        return vm
    }

    @Test fun loadProfile() {
        assertEquals("Alpha", loaded().finish().profile?.displayName)
    }

    @Test fun optionalFieldsCanBeAbsent() {
        val user = loaded("""{"id":"1","status":"ACTIVE","preferredLocale":"ar-MA","createdAt":"2026-01-01T00:00:00Z"}""")
            .finish().profile!!
        assertNull(user.displayName)
        assertNull(user.phone)
        assertNull(user.email)
    }

    @Test fun patchOnlyModifiedFieldsAndUseServerResponse() {
        val vm = loaded()
        vm.edit(true)
        server.enqueue(MockResponse.Builder().body(profile.replace("Alpha", "Bravo"))
            .bodyDelay(200, TimeUnit.MILLISECONDS).build())
        repeat(2) { vm.save(ProfileEdit("bravo", "123")) }
        val state = vm.finish()
        assertTrue(state.saved)
        assertFalse(state.editing)
        assertEquals("Bravo", state.profile?.displayName)
        val request = server.takeRequest()
        assertEquals("PATCH", request.method)
        assertEquals("/api/v1/users/me", request.url.encodedPath)
        assertEquals("""{"displayName":"bravo"}""", request.body!!.utf8())
        assertEquals(2, server.requestCount)
    }

    @Test fun validationAndNoChanges() {
        assertTrue(ProfileEdit("a".repeat(120), "2".repeat(32)).valid)
        val vm = loaded()
        vm.edit(true)
        vm.save(ProfileEdit("a".repeat(121), ""))
        vm.save(ProfileEdit("", "2".repeat(33)))
        vm.save(ProfileEdit("Alpha", "123"))
        assertFalse(vm.state.value.loading)
        assertEquals(1, server.requestCount)
    }

    @Test fun explicitClearSendsNull() {
        val vm = loaded()
        vm.edit(true)
        server.enqueue(MockResponse.Builder().body(profile.replace("\"123\"", "null")).build())
        vm.save(ProfileEdit("Alpha", ""))
        assertNull(vm.finish().profile?.phone)
        val body = JsonParser.parseString(server.takeRequest().body!!.utf8()).asJsonObject
        assertTrue(body["phone"].isJsonNull)
        assertFalse(body.has("displayName"))
    }

    @Test fun failedPatchKeepsOriginalAndEditMode() {
        val vm = loaded()
        vm.edit(true)
        reply(400)
        vm.save(ProfileEdit("B", "123"))
        val state = vm.finish()
        assertEquals("Alpha", state.profile?.displayName)
        assertTrue(state.editing)
        assertFalse(state.saved)
        assertNotNull(state.error)
    }

    @Test fun unavailable() {
        reply(503)
        assertEquals(R.string.auth_server, model().finish().error)
    }

    @Test fun offline() {
        server.close()
        assertEquals(R.string.auth_offline, model().finish().error)
    }

    @Test fun expired() {
        reply(401)
        reply(401)
        assertNull(model().finish().profile)
        assertEquals(SessionState.SessionExpired, sessions.state.value)
    }

    @Test fun guestDoesNotRequestPrivateData() {
        sessions.clearForLogout()
        assertNull(model().finish().profile)
        assertEquals(0, server.requestCount)
    }

    private fun logout(): LogoutState {
        val vm = LogoutViewModel(Dispatchers.Unconfined)
        vm.logout(client)
        val outcome = runBlocking { withTimeout(5000) { vm.state.first { it != LogoutState.Pending } } }
        assertNull(stored)
        assertNull(sessions.currentTokens())
        assertEquals(SessionState.Guest, sessions.state.value)
        return outcome
    }

    @Test fun logoutClearsVisibleAndStoredProfile() {
        val vm = loaded()
        reply(204)
        assertEquals(LogoutState.Confirmed, logout())
        assertNull(vm.state.value.profile)
    }

    @Test fun offlineLogoutDoesNotClaimRevocation() {
        server.close()
        assertEquals(LogoutState.LocalOnly, logout())
    }

    private val second = SessionManagerTest.TEST_TOKENS.copy(
        accessToken = "second", refreshToken = "second-refresh",
    )

    // Switch sessions after the server receives the original call, before releasing its response.
    private fun interceptFirst(response: MockResponse, change: () -> Unit) {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (server.requestCount > 1) return MockResponse.Builder().body(profile).build()
                change()
                return response
            }
        }
    }

    @Test fun lateUnauthorizedPatchCannotRefreshOrRetryAsNextAccount() = runBlocking {
        interceptFirst(MockResponse.Builder().code(401).build()) { sessions.update(second) }
        val changes = com.google.gson.JsonObject().apply { addProperty("displayName", "Alpha") }
        val result = ProfileRepository(client).update(sessions.generation(), changes)
        assertTrue(result is NetworkResult.Failure)
        assertEquals(1, server.requestCount)
        assertEquals("PATCH", server.takeRequest().method)
        assertEquals(second, stored)
    }

    @Test fun lateLogoutCannotClearNewLogin() = runBlocking {
        interceptFirst(MockResponse.Builder().code(204).build()) { sessions.update(second) }
        assertTrue(client.authRepository.logout() is NetworkResult.Success)
        assertEquals(second, stored)
        assertEquals(SessionState.Authenticated, sessions.state.value)
    }

    @Test fun staleLoginCannotReplaceNewSession() = runBlocking {
        val body = """{"user":$profile,"accessToken":"old","refreshToken":"old-refresh"}"""
        interceptFirst(MockResponse.Builder().body(body).build()) { sessions.update(second) }
        val result = client.authRepository.login(LoginRequest("a@example.test", "x".repeat(12)))
        assertTrue(result is NetworkResult.Failure)
        assertEquals(second, stored)
    }

    @Test fun rejectedOldRefreshCannotExpireNewLogin() = runBlocking {
        interceptFirst(MockResponse.Builder().code(401).build()) { sessions.update(second) }
        assertTrue(client.authRepository.refreshSession() is NetworkResult.Failure)
        assertEquals(second, stored)
        assertEquals(SessionState.Authenticated, sessions.state.value)
    }

    @Test fun late401AfterRotationReusesRotatedAccessWithoutSecondRefresh() = runBlocking {
        val user = com.google.gson.Gson().fromJson(profile, UserProfileDto::class.java)
        interceptFirst(MockResponse.Builder().code(401).build()) {
            sessions.saveIfCurrent(SessionManagerTest.TEST_TOKENS.refreshToken, sessions.generation(),
                AuthSessionResponse(user, "rotated", 900, "rotated-refresh", 3600))
        }
        assertTrue(client.authRepository.currentProfile() is NetworkResult.Success)
        assertEquals(2, server.requestCount)
        server.takeRequest()
        val retry = server.takeRequest()
        assertEquals("/api/v1/users/me", retry.url.encodedPath)
        assertEquals("Bearer rotated", retry.headers["Authorization"])
    }

    @Test fun refreshOutageDoesNotLogOutProfile() {
        reply(401)
        reply(503)
        assertNotNull(model().finish().error)
        assertEquals(SessionState.Authenticated, sessions.state.value)
        assertEquals(SessionManagerTest.TEST_TOKENS, stored)
    }

    private interface HostOverride {
        @retrofit2.http.GET("health")
        @retrofit2.http.Headers("Host: external.invalid")
        fun fetch(): retrofit2.Call<Unit>
    }

    @Test fun customHostBlockedBeforeSending() {
        reply(204)
        val call = client.createService(HostOverride::class.java).fetch()
        assertTrue(runCatching { call.execute() }.exceptionOrNull() is java.io.IOException)
        assertEquals(0, server.requestCount)
    }

    @Test fun oldPatchCannotBeSentWithAnotherSession() = runBlocking {
        val old = sessions.generation()
        sessions.update(SessionManagerTest.TEST_TOKENS.copy(accessToken = "second"))
        val changes = com.google.gson.JsonObject().apply { addProperty("phone", "123") }
        assertTrue(ProfileRepository(client).update(old, changes) is NetworkResult.Failure)
        assertEquals(0, server.requestCount)
    }

    @Test fun lateResponseCannotRestorePreviousProfile() {
        server.enqueue(MockResponse.Builder().body(profile).bodyDelay(300, TimeUnit.MILLISECONDS).build())
        val vm = model()
        assertNotNull(server.takeRequest(3, TimeUnit.SECONDS))
        sessions.clearForLogout()
        sessions.update(SessionManagerTest.TEST_TOKENS.copy(accessToken = "second"))
        Thread.sleep(550)
        assertNull(vm.state.value.profile)
        assertFalse(vm.state.value.loading)
    }
}
