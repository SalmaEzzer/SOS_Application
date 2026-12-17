package com.supmti.sos_application.core.network

import com.google.gson.Gson
import retrofit2.HttpException
import java.io.IOException

object ApiErrorMapper {
    private val gson = Gson()

    fun fromHttp(status: Int, errorBody: String?, authenticationRequest: Boolean = false): NetworkError {
        val apiError = errorBody?.let {
            runCatching { gson.fromJson(it, ApiErrorDto::class.java) }.getOrNull()
        }
        val message = apiError?.message?.takeIf(String::isNotBlank) ?: "La requête n'a pas abouti."
        return when {
            status == 400 && apiError?.fieldErrors?.isNotEmpty() == true ->
                NetworkError.Validation(message, apiError.fieldErrors)
            status == 401 && authenticationRequest -> NetworkError.InvalidCredentials
            status == 401 || status == 410 -> NetworkError.SessionExpired
            status == 403 -> NetworkError.AccessForbidden
            status == 503 || status >= 500 -> NetworkError.ServerUnavailable
            else -> NetworkError.Http(status, message)
        }
    }

    fun fromThrowable(throwable: Throwable, authenticationRequest: Boolean = false): NetworkError =
        when (throwable) {
            is IOException -> NetworkError.NoConnection
            is HttpException -> fromHttp(
                throwable.code(),
                throwable.response()?.errorBody()?.string(),
                authenticationRequest,
            )
            else -> NetworkError.Unknown(throwable.message ?: "Une erreur inattendue est survenue.")
        }
}
