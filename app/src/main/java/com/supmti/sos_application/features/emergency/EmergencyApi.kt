package com.supmti.sos_application.features.emergency

import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Query

data class RegionDto(val id: String, val code: String, val name: String)
data class CityDto(val id: String, val code: String, val name: String, val region: RegionDto)
data class ServiceDto(val id: String, val code: String, val name: String, val description: String? = null)
data class SourceDto(val name: String?, val authority: String?, val url: String? = null)
data class PageInfo(val page: Int, val size: Int, val totalElements: Long, val totalPages: Int, val hasNext: Boolean)
data class EmergencyPage<T>(val content: List<T>, val page: PageInfo)
data class ContactDto(
    val id: String,
    val service: ServiceDto,
    val region: RegionDto,
    val city: CityDto?,
    val phoneNumber: String?,
    val publicationStatus: String?,
    val verificationStatus: String?,
    val verifiedAt: String?,
    val validUntil: String?,
    val source: SourceDto?,
)

interface EmergencyApi {
    @GET("locations/regions")
    suspend fun regions(@Query("locale") locale: String): List<RegionDto>

    @GET("locations/regions/{regionId}/cities")
    suspend fun cities(
        @Path("regionId") regionId: String, @Query("locale") locale: String,
        @Query("page") page: Int, @Query("size") size: Int = 50,
    ): EmergencyPage<CityDto>

    @GET("emergency/services")
    suspend fun services(@Query("locale") locale: String): List<ServiceDto>

    @GET("emergency/contacts")
    suspend fun contacts(
        @Query("regionId") regionId: String, @Query("cityId") cityId: String?,
        @Query("serviceId") serviceId: String?, @Query("locale") locale: String,
        @Query("page") page: Int, @Query("size") size: Int = 20,
    ): EmergencyPage<ContactDto>

    @Headers("Cache-Control: no-cache, no-store")
    @GET("emergency/contacts/{contactId}")
    suspend fun contact(@Path("contactId") contactId: String, @Query("locale") locale: String): ContactDto
}
