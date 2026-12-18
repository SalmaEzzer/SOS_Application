package com.supmti.sos_application.features.resources

import com.google.gson.annotations.SerializedName

data class PageMetadataDto(
    @SerializedName("page") val page: Int,
    @SerializedName("size") val size: Int,
    @SerializedName("totalElements") val totalElements: Long,
    @SerializedName("totalPages") val totalPages: Int,
    @SerializedName("hasNext") val hasNext: Boolean,
)

data class PageResponseDto<T>(
    @SerializedName("content") val content: List<T>,
    @SerializedName("page") val page: PageMetadataDto,
)

data class CategoryViewDto(
    @SerializedName("id") val id: String,
    @SerializedName("code") val code: String,
    @SerializedName("parentId") val parentId: String?,
    @SerializedName("name") val name: String,
    @SerializedName("description") val description: String?,
    @SerializedName("sortOrder") val sortOrder: Int,
)

data class RegionViewDto(
    @SerializedName("id") val id: String,
    @SerializedName("code") val code: String,
    @SerializedName("name") val name: String,
)

data class CityViewDto(
    @SerializedName("id") val id: String,
    @SerializedName("code") val code: String,
    @SerializedName("name") val name: String,
    @SerializedName("region") val region: RegionViewDto?,
)

data class CoordinatesDto(
    @SerializedName("latitude") val latitude: Double,
    @SerializedName("longitude") val longitude: Double,
)

data class ResourceContactDto(
    @SerializedName("type") val type: String,
    @SerializedName("value") val value: String,
    @SerializedName("label") val label: String?,
    @SerializedName("verificationStatus") val verificationStatus: String,
    @SerializedName("verifiedAt") val verifiedAt: String?,
    @SerializedName("validUntil") val validUntil: String?,
)

data class OpeningHoursDto(
    @SerializedName("dayOfWeek") val dayOfWeek: Int,
    @SerializedName("opensAt") val opensAt: String,
    @SerializedName("closesAt") val closesAt: String,
)

data class ResourceSummaryDto(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("description") val description: String?,
    @SerializedName("categories") val categories: List<CategoryViewDto>,
    @SerializedName("city") val city: CityViewDto?,
    @SerializedName("region") val region: RegionViewDto?,
    @SerializedName("coordinates") val coordinates: CoordinatesDto?,
    @SerializedName("distanceKm") val distanceKm: Double?,
    @SerializedName("publicationStatus") val publicationStatus: String,
    @SerializedName("verificationStatus") val verificationStatus: String,
    @SerializedName("feeStatus") val feeStatus: String,
    @SerializedName("contacts") val contacts: List<ResourceContactDto>,
    @SerializedName("openingHours") val openingHours: List<OpeningHoursDto>,
    @SerializedName("updatedAt") val updatedAt: String,
)

data class OpeningIntervalDto(
    @SerializedName("opensAt") val opensAt: String,
    @SerializedName("closesAt") val closesAt: String,
)

data class ScheduleExceptionDto(
    @SerializedName("exceptionDate") val exceptionDate: String,
    @SerializedName("closedAllDay") val closedAllDay: Boolean,
    @SerializedName("note") val note: String?,
    @SerializedName("intervals") val intervals: List<OpeningIntervalDto>,
)

data class ResourceDetailDto(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("description") val description: String?,
    @SerializedName("addressText") val addressText: String?,
    @SerializedName("accessibilityNotes") val accessibilityNotes: String?,
    @SerializedName("timeZone") val timeZone: String,
    @SerializedName("categories") val categories: List<CategoryViewDto>,
    @SerializedName("city") val city: CityViewDto?,
    @SerializedName("region") val region: RegionViewDto?,
    @SerializedName("coordinates") val coordinates: CoordinatesDto?,
    @SerializedName("distanceKm") val distanceKm: Double?,
    @SerializedName("publicationStatus") val publicationStatus: String,
    @SerializedName("verificationStatus") val verificationStatus: String,
    @SerializedName("feeStatus") val feeStatus: String,
    @SerializedName("contacts") val contacts: List<ResourceContactDto>,
    @SerializedName("openingHours") val openingHours: List<OpeningHoursDto>,
    @SerializedName("scheduleExceptions") val scheduleExceptions: List<ScheduleExceptionDto>,
    @SerializedName("updatedAt") val updatedAt: String,
)
