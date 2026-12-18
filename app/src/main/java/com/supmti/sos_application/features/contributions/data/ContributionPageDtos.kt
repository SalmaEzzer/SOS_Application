package com.supmti.sos_application.features.contributions.data

/** Matches the Backend PageResponse<T> envelope: {content, page}. */
data class ContributionPageDto<T>(
    val content: List<T>,
    val page: ContributionPageMetadataDto,
)

/** Matches Backend PageMetadata and the OpenAPI PageMeta schema. */
data class ContributionPageMetadataDto(
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean,
)
