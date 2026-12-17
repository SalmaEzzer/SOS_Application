package com.supmti.sos_application.core.network

import org.junit.Assert.assertEquals
import org.junit.Test

class ApiErrorMapperTest {
    @Test
    fun mapsOfflineAndServerErrors() {
        assertEquals(NetworkError.NoConnection, ApiErrorMapper.fromThrowable(java.io.IOException("offline")))
        assertEquals(NetworkError.ServerUnavailable, ApiErrorMapper.fromHttp(503, null))
        assertEquals(NetworkError.ServerUnavailable, ApiErrorMapper.fromHttp(500, null))
    }

    @Test
    fun distinguishesLoginRejectionFromExpiredSession() {
        assertEquals(NetworkError.InvalidCredentials, ApiErrorMapper.fromHttp(401, null, authenticationRequest = true))
        assertEquals(NetworkError.SessionExpired, ApiErrorMapper.fromHttp(401, null))
        assertEquals(NetworkError.SessionExpired, ApiErrorMapper.fromHttp(410, null))
        assertEquals(NetworkError.AccessForbidden, ApiErrorMapper.fromHttp(403, null))
    }

    @Test
    fun parsesValidationErrorsWithoutLosingFieldNames() {
        val mapped = ApiErrorMapper.fromHttp(
            400,
            """{"status":400,"message":"Entrée invalide","fieldErrors":{"email":"format invalide"}}""",
        )
        assertEquals(NetworkError.Validation("Entrée invalide", mapOf("email" to "format invalide")), mapped)
    }
}
