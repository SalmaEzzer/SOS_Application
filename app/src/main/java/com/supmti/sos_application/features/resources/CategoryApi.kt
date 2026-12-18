package com.supmti.sos_application.features.resources

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface CategoryApi {
    @GET("categories")
    suspend fun listCategories(
        @Query("parentId") parentId: String? = null,
        @Query("locale") locale: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
        @Query("sort") sort: String? = "sortOrder,asc",
    ): PageResponseDto<CategoryViewDto>

    @GET("categories/{categoryId}")
    suspend fun getCategory(
        @Path("categoryId") categoryId: String,
        @Query("locale") locale: String? = null,
    ): CategoryViewDto
}
