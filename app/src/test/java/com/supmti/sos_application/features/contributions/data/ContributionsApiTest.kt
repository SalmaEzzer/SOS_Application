package com.supmti.sos_application.features.contributions.data

import com.google.gson.JsonObject
import com.supmti.sos_application.core.network.ApiClient
import com.supmti.sos_application.core.network.SessionBinding
import com.supmti.sos_application.core.network.SessionTokens
import com.supmti.sos_application.core.network.TokenStore
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException

class ContributionsApiTest {
    private val server = MockWebServer()
    private lateinit var api: ContributionsApi
    private lateinit var client: ApiClient

    @Before
    fun setup() {
        server.start()
        val tokenStore = object : TokenStore {
            override fun read(): SessionTokens? = null
            override fun write(tokens: SessionTokens) = Unit
            override fun clear() = Unit
        }
        client = ApiClient.createWithBaseUrl(tokenStore, server.url("/api/v1/").toString())
        api = client.createService(ContributionsApi::class.java)
    }

    @After
    fun close() = server.close()

    @Test
    fun createProposalPostsRequestToUserEndpoint() = runBlocking {
        server.enqueue(jsonResponse(proposalResponse()))

        val response = api.createProposal(
            ProposalCreateRequestDto(ProposalOperationDto.CREATE, proposedData = JsonObject()),
        )

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/proposals", request.url.encodedPath)
        val body = requireNotNull(request.body).utf8()
        assertEquals("CREATE", com.google.gson.JsonParser.parseString(body).asJsonObject.get("operation").asString)
        assertEquals(ProposalStatusDto.SUBMITTED, response.moderationStatus)
    }

    @Test
    fun listProposalsSendsStatusAndPaginationAndReadsPageResponse() = runBlocking {
        server.enqueue(jsonResponse("""{"content":[],"page":{"page":2,"size":10,"totalElements":0,"totalPages":0,"hasNext":false}}"""))

        val response = api.listProposals(ProposalStatusDto.IN_REVIEW, page = 2, size = 10, sort = "submittedAt,desc")

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/proposals", request.url.encodedPath)
        assertEquals("IN_REVIEW", request.url.queryParameter("status"))
        assertEquals("2", request.url.queryParameter("page"))
        assertEquals("10", request.url.queryParameter("size"))
        assertEquals("submittedAt,desc", request.url.queryParameter("sort"))
        assertEquals(2, response.page.page)
    }

    @Test
    fun getProposalUsesItsUuidPath() = runBlocking {
        server.enqueue(jsonResponse(proposalResponse()))

        api.getProposal("proposal-id")

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/proposals/proposal-id", request.url.encodedPath)
    }

    @Test
    fun withdrawProposalUsesOptionalQueryAndHasNoJsonBodyOn204() = runBlocking {
        server.enqueue(MockResponse.Builder().code(204).build())

        val response = api.withdrawProposal("proposal-id", reason = "Retrait demandé")

        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals("/api/v1/proposals/proposal-id", request.url.encodedPath)
        assertEquals("Retrait demandé", request.url.queryParameter("reason"))
        assertEquals(204, response.code())
        assertNull(response.body())
        assertNull(request.body)
    }

    @Test
    fun createReportPostsNestedTargetAndReadsReceipt() = runBlocking {
        server.enqueue(jsonResponse("""{"id":"report-id","status":"OPEN","createdAt":"2026-12-17T12:00:00Z"}"""))

        val response = api.createReport(
            ReportCreateRequestDto(
                target = ReportTargetDto(ReportTargetTypeDto.RESOURCE, "resource-id"),
                reportType = ReportTypeDto.OTHER,
            ),
        )

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/reports", request.url.encodedPath)
        val body = com.google.gson.JsonParser.parseString(requireNotNull(request.body).utf8()).asJsonObject
        assertEquals("RESOURCE", body.getAsJsonObject("target").get("targetType").asString)
        assertEquals("resource-id", body.getAsJsonObject("target").get("id").asString)
        assertEquals(ReportStatusDto.OPEN, response.status)
    }

    @Test
    fun listReportsSendsFilterAndReadsPageResponse() = runBlocking {
        server.enqueue(jsonResponse("""{"content":[],"page":{"page":0,"size":20,"totalElements":0,"totalPages":0,"hasNext":false}}"""))

        api.listReports(ReportStatusDto.OPEN, size = 20)

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/reports", request.url.encodedPath)
        assertEquals("OPEN", request.url.queryParameter("status"))
        assertEquals("0", request.url.queryParameter("page"))
        assertEquals("20", request.url.queryParameter("size"))
    }

    @Test
    fun getReportUsesItsUuidPath() = runBlocking {
        server.enqueue(jsonResponse(reportView()))

        val response = api.getReport("report-id")

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/reports/report-id", request.url.encodedPath)
        assertEquals(ReportStatusDto.OPEN, response.status)
    }

    @Test
    fun requestBoundToPreviousSessionGenerationIsRejectedBeforeNetwork() {
        val oldGeneration = client.sessionManager.generation()
        client.sessionManager.update(SessionTokens("new-access", 900, "new-refresh", 60))
        val request = ProposalCreateRequestDto(ProposalOperationDto.CREATE, proposedData = JsonObject())

        assertThrows(IOException::class.java) {
            runBlocking { api.createProposal(request, SessionBinding(oldGeneration)) }
        }
        assertEquals(0, server.requestCount)
    }

    private fun jsonResponse(body: String) = MockResponse.Builder()
        .code(200)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()

    private fun proposalResponse() = """{
        "id":"proposal-id","operation":"CREATE","targetResourceId":null,
        "baseResourceVersion":null,"proposedData":{},"schemaVersion":1,
        "moderationStatus":"SUBMITTED","submittedAt":"2026-12-17T12:00:00Z",
        "reviewedAt":null,"reviewNote":null
    }"""

    private fun reportView() = """{
        "id":"report-id","status":"OPEN","createdAt":"2026-12-17T12:00:00Z",
        "resourceId":"resource-id","emergencyContactId":null,"reportType":"OTHER",
        "description":null,"resolutionNote":null
    }"""
}
