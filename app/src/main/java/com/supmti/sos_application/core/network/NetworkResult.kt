package com.supmti.sos_application.core.network

sealed interface NetworkResult<out T> {
    data class Success<T>(val value: T) : NetworkResult<T>
    data class Failure(val error: NetworkError) : NetworkResult<Nothing>
}

sealed interface NetworkError {
    data object NoConnection : NetworkError
    data object ServerUnavailable : NetworkError
    data object SessionExpired : NetworkError
    data object AccessForbidden : NetworkError
    data object InvalidCredentials : NetworkError
    data class Validation(val message: String, val fields: Map<String, String>) : NetworkError
    data class Http(val status: Int, val message: String) : NetworkError
    data class Unknown(val message: String) : NetworkError
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val value: T) : UiState<T>
    data class Error(val error: NetworkError) : UiState<Nothing>
}
