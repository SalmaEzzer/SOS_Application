package com.supmti.sos_application.features.resources

import com.supmti.sos_application.core.network.ApiErrorMapper
import com.supmti.sos_application.core.network.NetworkResult

class ResourceRepository(
    private val resourceApi: ResourceApi,
    private val categoryApi: CategoryApi,
) {
    suspend fun searchResources(
        q: String? = null,
        categoryId: String? = null,
        cityId: String? = null,
        regionId: String? = null,
        feeStatus: String? = null,
        verified: Boolean? = null,
        page: Int = 0,
        size: Int = 20,
    ): NetworkResult<PageResponseDto<ResourceSummaryDto>> {
        return try {
            val res = resourceApi.searchResources(
                q = q,
                categoryId = categoryId,
                cityId = cityId,
                regionId = regionId,
                feeStatus = feeStatus,
                verified = verified,
                page = page,
                size = size,
            )
            NetworkResult.Success(res)
        } catch (e: Exception) {
            NetworkResult.Failure(ApiErrorMapper.fromThrowable(e))
        }
    }

    suspend fun getResourceDetail(resourceId: String): NetworkResult<ResourceDetailDto> {
        return try {
            val res = resourceApi.getResourceDetail(resourceId)
            NetworkResult.Success(res)
        } catch (e: Exception) {
            NetworkResult.Failure(ApiErrorMapper.fromThrowable(e))
        }
    }

    suspend fun listCategories(parentId: String? = null): NetworkResult<PageResponseDto<CategoryViewDto>> {
        return try {
            val res = categoryApi.listCategories(parentId = parentId)
            NetworkResult.Success(res)
        } catch (e: Exception) {
            NetworkResult.Failure(ApiErrorMapper.fromThrowable(e))
        }
    }
}
