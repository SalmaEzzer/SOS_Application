package com.supmti.sos_application.core.network

data class SessionTokens(
    val accessToken: String,
    val accessTokenExpiresIn: Long,
    val refreshToken: String,
    val refreshTokenExpiresIn: Long,
)

interface TokenStore {
    fun read(): SessionTokens?
    fun write(tokens: SessionTokens)
    fun clear()
}
