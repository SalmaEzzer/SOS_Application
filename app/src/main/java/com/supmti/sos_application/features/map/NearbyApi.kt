package com.supmti.sos_application.features.map

import com.supmti.sos_application.features.resources.PageResponseDto
import com.supmti.sos_application.features.resources.ResourceSummaryDto
import retrofit2.http.GET
import retrofit2.http.Query

internal interface NearbyApi {
    @GET("locations/nearby")
    suspend fun search(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("radiusKm") radiusKm: Double,
        @Query("categoryId") categoryId: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
        @Query("sort") sort: String = "distanceKm,asc",
    ): PageResponseDto<ResourceSummaryDto>
}
