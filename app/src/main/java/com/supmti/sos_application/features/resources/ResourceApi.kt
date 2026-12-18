package com.supmti.sos_application.features.resources

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface ResourceApi {
    @GET("resources")
    suspend fun searchResources(
        @Query("q") q: String? = null,
        @Query("categoryId") categoryId: String? = null,
        @Query("cityId") cityId: String? = null,
        @Query("regionId") regionId: String? = null,
        @Query("openNow") openNow: Boolean? = null,
        @Query("feeStatus") feeStatus: String? = null,
        @Query("verified") verified: Boolean? = null,
        @Query("nearLatitude") nearLatitude: Double? = null,
        @Query("nearLongitude") nearLongitude: Double? = null,
        @Query("radiusKm") radiusKm: Double? = null,
        @Query("locale") locale: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20,
        @Query("sort") sort: String? = "updatedAt,desc",
    ): PageResponseDto<ResourceSummaryDto>

    @GET("resources/{resourceId}")
    suspend fun getResourceDetail(
        @Path("resourceId") resourceId: String,
        @Query("locale") locale: String? = null,
    ): ResourceDetailDto
}
