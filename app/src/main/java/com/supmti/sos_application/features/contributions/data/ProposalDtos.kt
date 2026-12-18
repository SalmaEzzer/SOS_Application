package com.supmti.sos_application.features.contributions.data

import com.google.gson.JsonObject

/** Operations accepted by the Backend ProposalCreateRequest DTO. */
enum class ProposalOperationDto {
    CREATE,
    UPDATE,
}

/** All statuses returned by the Backend ProposalResponse DTO. */
enum class ProposalStatusDto {
    SUBMITTED,
    IN_REVIEW,
    ACCEPTED,
    REJECTED,
    WITHDRAWN,
}

/** Request body for POST /api/v1/proposals. */
data class ProposalCreateRequestDto(
    val operation: ProposalOperationDto,
    val targetResourceId: String? = null,
    val baseResourceVersion: Int? = null,
    val schemaVersion: Short = 1,
    /** Opaque JSON object. Its business fields have not been defined yet. */
    val proposedData: JsonObject,
)

/** Public proposal response used by create, detail, and list endpoints. */
data class ProposalResponseDto(
    val id: String,
    val operation: ProposalOperationDto,
    val targetResourceId: String?,
    val baseResourceVersion: Int?,
    val proposedData: JsonObject,
    val schemaVersion: Short,
    val moderationStatus: ProposalStatusDto,
    /** ISO-8601 date-time text returned by the API. */
    val submittedAt: String,
    /** Null until the proposal is reviewed. */
    val reviewedAt: String?,
    val reviewNote: String?,
)
