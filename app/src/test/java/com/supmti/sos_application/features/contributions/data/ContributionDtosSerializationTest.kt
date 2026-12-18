package com.supmti.sos_application.features.contributions.data

import com.google.gson.Gson
import com.google.gson.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContributionDtosSerializationTest {
    private val gson = Gson()

    @Test
    fun proposalCreateRequestUsesContractNamesAndKeepsProposedDataAnObject() {
        val proposedData = JsonObject()
        val request = ProposalCreateRequestDto(
            operation = ProposalOperationDto.CREATE,
            proposedData = proposedData,
        )

        val json = gson.toJsonTree(request).asJsonObject

        assertEquals("CREATE", json.get("operation").asString)
        assertEquals(1, json.get("schemaVersion").asInt)
        assertTrue(json.get("proposedData").isJsonObject)
        assertEquals(0, json.getAsJsonObject("proposedData").size())
        assertFalse(json.has("targetResourceId"))
        assertFalse(json.has("baseResourceVersion"))
    }

    @Test
    fun proposalResponseReadsNullableFieldsAndDoesNotExpectPrivateUserIds() {
        val json = """{
            "id":"proposal-id",
            "operation":"CREATE",
            "targetResourceId":null,
            "baseResourceVersion":null,
            "proposedData":{},
            "schemaVersion":1,
            "moderationStatus":"SUBMITTED",
            "submittedAt":"2026-12-17T12:00:00Z",
            "reviewedAt":null,
            "reviewNote":null
        }""".trimIndent()

        val response = gson.fromJson(json, ProposalResponseDto::class.java)

        assertEquals(ProposalOperationDto.CREATE, response.operation)
        assertEquals(ProposalStatusDto.SUBMITTED, response.moderationStatus)
        assertNull(response.targetResourceId)
        assertNull(response.baseResourceVersion)
        assertNull(response.reviewedAt)
        assertNull(response.reviewNote)
    }

    @Test
    fun reportCreateRequestUsesNestedTargetShapeAndEnumValues() {
        val request = ReportCreateRequestDto(
            target = ReportTargetDto(ReportTargetTypeDto.EMERGENCY_CONTACT, "contact-id"),
            reportType = ReportTypeDto.SAFETY_CONCERN,
        )

        val json = gson.toJsonTree(request).asJsonObject

        assertEquals("EMERGENCY_CONTACT", json.getAsJsonObject("target").get("targetType").asString)
        assertEquals("contact-id", json.getAsJsonObject("target").get("id").asString)
        assertEquals("SAFETY_CONCERN", json.get("reportType").asString)
        assertFalse(json.has("description"))
    }

    @Test
    fun reportViewAndPageUseBackendFieldNamesAndNestedMetadata() {
        val json = """{
            "content":[{
                "id":"report-id",
                "status":"OPEN",
                "createdAt":"2026-12-17T12:00:00Z",
                "resourceId":"resource-id",
                "emergencyContactId":null,
                "reportType":"OTHER",
                "description":null,
                "resolutionNote":null
            }],
            "page":{"page":0,"size":20,"totalElements":1,"totalPages":1,"hasNext":false}
        }""".trimIndent()

        val page = gson.fromJson(
            json,
            object : com.google.gson.reflect.TypeToken<ContributionPageDto<ReportViewDto>>() {}.type,
        ) as ContributionPageDto<ReportViewDto>

        assertEquals(1, page.content.size)
        assertEquals(ReportStatusDto.OPEN, page.content.single().status)
        assertEquals("resource-id", page.content.single().resourceId)
        assertNull(page.content.single().emergencyContactId)
        assertEquals(1L, page.page.totalElements)
        assertFalse(page.page.hasNext)
    }
}
