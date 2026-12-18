package com.supmti.sos_application.features.profile

import com.google.gson.JsonObject
import com.supmti.sos_application.core.network.*
import kotlinx.coroutines.CancellationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.http.Body
import retrofit2.http.PATCH
import retrofit2.http.Tag

internal interface ProfileApi {
    @PATCH("users/me")
    suspend fun update(@Tag session: SessionBinding, @Body changes: RequestBody): UserProfileDto
}

internal data class ProfileEdit(val name: String, val phone: String) {
    val valid get() = name.length <= 120 && phone.length <= 32

    fun changes(profile: UserProfileDto) = JsonObject().apply {
        // Missing keys preserve the server value. Explicit JSON null clears it.
        if (name != profile.displayName.orEmpty()) addProperty("displayName", name.trim().ifBlank { null })
        if (phone != profile.phone.orEmpty()) addProperty("phone", phone.trim().ifBlank { null })
    }
}

internal class ProfileRepository(client: ApiClient) {
    private val auth = client.authRepository
    private val api = client.createService(ProfileApi::class.java)

    suspend fun load() = auth.currentProfile()

    suspend fun update(generation: Long, changes: JsonObject): NetworkResult<UserProfileDto> = try {
        // Gson's default Retrofit converter omits nulls. Preserve them only for this PATCH.
        val body = changes.toString().toRequestBody("application/json".toMediaType())
        NetworkResult.Success(api.update(SessionBinding(generation), body))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        NetworkResult.Failure(ApiErrorMapper.fromThrowable(failure))
    }
}
