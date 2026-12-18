package com.supmti.sos_application.features.contributions.data

/** Target types accepted by the Backend ReportTarget DTO. */
enum class ReportTargetTypeDto {
    RESOURCE,
    EMERGENCY_CONTACT,
}

/** Report categories accepted by the Backend ReportType enum. */
enum class ReportTypeDto {
    INCORRECT_INFORMATION,
    CLOSED,
    DUPLICATE,
    SAFETY_CONCERN,
    OTHER,
}

/** All statuses returned by the Backend ReportView DTO. */
enum class ReportStatusDto {
    OPEN,
    IN_REVIEW,
    RESOLVED,
    DISMISSED,
}

/** Exactly one target object is sent in ReportCreateRequest. */
data class ReportTargetDto(
    val targetType: ReportTargetTypeDto,
    val id: String,
)

/** Request body for POST /api/v1/reports. */
data class ReportCreateRequestDto(
    val target: ReportTargetDto,
    val reportType: ReportTypeDto,
    val description: String? = null,
)

/** Response returned when a report is created. Its status starts as OPEN. */
data class ReportReceiptDto(
    val id: String,
    val status: ReportStatusDto,
    /** ISO-8601 date-time text returned by the API. */
    val createdAt: String,
)

/** Public report response used by detail and list endpoints. */
data class ReportViewDto(
    val id: String,
    val status: ReportStatusDto,
    /** ISO-8601 date-time text returned by the API. */
    val createdAt: String,
    val resourceId: String?,
    val emergencyContactId: String?,
    val reportType: ReportTypeDto,
    val description: String?,
    val resolutionNote: String?,
)
