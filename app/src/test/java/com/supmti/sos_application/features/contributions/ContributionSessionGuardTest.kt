package com.supmti.sos_application.features.contributions

import com.google.gson.JsonObject
import com.supmti.sos_application.core.network.SessionManager
import com.supmti.sos_application.core.network.SessionBinding
import com.supmti.sos_application.core.network.SessionTokens
import com.supmti.sos_application.core.network.TokenStore
import com.supmti.sos_application.core.network.UiState
import com.supmti.sos_application.features.contributions.data.ContributionPageDto
import com.supmti.sos_application.features.contributions.data.ContributionPageMetadataDto
import com.supmti.sos_application.features.contributions.data.ContributionsApi
import com.supmti.sos_application.features.contributions.data.ProposalCreateRequestDto
import com.supmti.sos_application.features.contributions.data.ProposalOperationDto
import com.supmti.sos_application.features.contributions.data.ProposalRepository
import com.supmti.sos_application.features.contributions.data.ProposalResponseDto
import com.supmti.sos_application.features.contributions.data.ProposalStatusDto
import com.supmti.sos_application.features.contributions.data.ReportCreateRequestDto
import com.supmti.sos_application.features.contributions.data.ReportReceiptDto
import com.supmti.sos_application.features.contributions.data.ReportRepository
import com.supmti.sos_application.features.contributions.data.ReportStatusDto
import com.supmti.sos_application.features.contributions.data.ReportTargetDto
import com.supmti.sos_application.features.contributions.data.ReportTargetTypeDto
import com.supmti.sos_application.features.contributions.data.ReportTypeDto
import com.supmti.sos_application.features.contributions.data.ReportViewDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import mockwebserver3.MockResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class ContributionSessionGuardTest {
    @Test
    fun staleFormCannotWriteWithNewAccountAfterSessionSwitch() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        var calls = 0
        api.createProposal = { calls++; proposalResponse() }
        api.createReport = { calls++; reportReceipt() }
        api.withdrawProposal = { _, _ -> calls++; Response.success(Unit) }
        val proposals = ProposalViewModel(ProposalRepository(api), sessions, Dispatchers.Unconfined)
        val reports = ReportViewModel(ReportRepository(api), sessions, Dispatchers.Unconfined)

        sessions.update(nextTokens())
        proposals.createProposal(proposalRequest())
        proposals.withdrawProposal("proposal-id")
        reports.createReport(reportRequest())
        assertEquals(0, calls)
    }

    @Test
    fun proposalCreateResponseFromOldSessionCannotUpdateStateOrEmitSubmission() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        val pending = Pending<ProposalResponseDto>()
        api.createProposal = { pending.await() }
        val viewModel = ProposalViewModel(ProposalRepository(api), sessions, Dispatchers.Unconfined)
        val events = mutableListOf<ProposalSubmissionEvent>()
        val eventScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val collector = eventScope.launch { viewModel.submissionEvents.collect(events::add) }

        viewModel.createProposal(proposalRequest())
        assertTrue(viewModel.createState.value is UiState.Loading)
        sessions.update(nextTokens())
        assertNull(viewModel.createState.value)

        pending.complete(proposalResponse())

        assertNull(viewModel.createState.value)
        assertTrue(events.isEmpty())
        collector.cancel()
        eventScope.cancel()
    }

    @Test
    fun rapidProposalCreateCallsOnlyStartOneRequest() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        val pending = Pending<ProposalResponseDto>()
        var calls = 0
        api.createProposal = {
            calls++
            pending.await()
        }
        val viewModel = ProposalViewModel(ProposalRepository(api), sessions, Dispatchers.Unconfined)

        viewModel.createProposal(proposalRequest())
        viewModel.createProposal(proposalRequest())

        assertEquals(1, calls)
        assertTrue(viewModel.createState.value is UiState.Loading)
        pending.complete(proposalResponse())
        assertTrue(viewModel.createState.value is UiState.Success)
    }

    @Test
    fun successfulProposalSubmissionIsBlockedUntilExplicitReset() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        var calls = 0
        api.createProposal = { calls++; proposalResponse() }
        val viewModel = ProposalViewModel(ProposalRepository(api), sessions, Dispatchers.Unconfined)

        viewModel.createProposal(proposalRequest())
        viewModel.createProposal(proposalRequest())
        assertEquals(1, calls)

        viewModel.resetCreateState()
        viewModel.createProposal(proposalRequest())
        assertEquals(2, calls)
    }

    @Test
    fun proposalSubmissionCanBeRetriedAfterFailure() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        var calls = 0
        api.createProposal = {
            calls++
            if (calls == 1) error("Temporary proposal failure")
            proposalResponse()
        }
        val viewModel = ProposalViewModel(ProposalRepository(api), sessions, Dispatchers.Unconfined)

        viewModel.createProposal(proposalRequest())
        assertTrue(viewModel.createState.value is UiState.Error)
        viewModel.createProposal(proposalRequest())

        assertEquals(2, calls)
        assertTrue(viewModel.createState.value is UiState.Success)
    }

    @Test
    fun proposalWithdrawResponseFromOldSessionCannotUpdateState() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        val pending = Pending<Response<Unit>>()
        api.withdrawProposal = { _, _ -> pending.await() }
        val viewModel = ProposalViewModel(ProposalRepository(api), sessions, Dispatchers.Unconfined)

        viewModel.withdrawProposal("proposal-id")
        assertTrue(viewModel.withdrawState.value is UiState.Loading)
        sessions.clearForLogout()
        assertNull(viewModel.withdrawState.value)

        pending.complete(Response.success(Unit))

        assertNull(viewModel.withdrawState.value)
    }

    @Test
    fun proposalWithdrawalRejectsDuplicateSubmissionWhileRequestIsRunning() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        val pending = Pending<Response<Unit>>()
        var calls = 0
        api.withdrawProposal = { _, _ ->
            calls++
            pending.await()
        }
        val viewModel = ProposalViewModel(ProposalRepository(api), sessions, Dispatchers.Unconfined)

        viewModel.withdrawProposal("proposal-id")
        viewModel.withdrawProposal("proposal-id")

        assertEquals(1, calls)
        assertTrue(viewModel.withdrawState.value is UiState.Loading)
        pending.complete(Response.success(Unit))
        assertTrue(viewModel.withdrawState.value is UiState.Success)
    }

    @Test
    fun proposalListAndDetailResponsesAreDiscardedAfterSessionChange() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        val pendingList = Pending<ContributionPageDto<ProposalResponseDto>>()
        val pendingDetail = Pending<ProposalResponseDto>()
        api.listProposals = { _, _, _, _ -> pendingList.await() }
        api.getProposal = { pendingDetail.await() }
        val viewModel = ProposalViewModel(ProposalRepository(api), sessions, Dispatchers.Unconfined)

        viewModel.loadProposals(ProposalStatusDto.IN_REVIEW)
        sessions.update(nextTokens())
        pendingList.complete(proposalPage())
        assertNull(viewModel.proposalsState.value)
        assertNull(viewModel.statusFilter.value)

        viewModel.loadProposal("proposal-id")
        sessions.expire()
        pendingDetail.complete(proposalResponse())
        assertNull(viewModel.proposalState.value)
    }

    @Test
    fun reportCreateResponseFromOldSessionCannotUpdateStateOrEmitSubmission() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        val pending = Pending<ReportReceiptDto>()
        api.createReport = { pending.await() }
        val viewModel = ReportViewModel(ReportRepository(api), sessions, Dispatchers.Unconfined)
        val events = mutableListOf<ReportSubmissionEvent>()
        val eventScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val collector = eventScope.launch { viewModel.submissionEvents.collect(events::add) }

        viewModel.createReport(reportRequest())
        assertTrue(viewModel.createState.value is UiState.Loading)
        sessions.update(nextTokens())
        assertNull(viewModel.createState.value)

        pending.complete(reportReceipt())

        assertNull(viewModel.createState.value)
        assertTrue(events.isEmpty())
        collector.cancel()
        eventScope.cancel()
    }

    @Test
    fun rapidReportCreateCallsOnlyStartOneRequest() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        val pending = Pending<ReportReceiptDto>()
        var calls = 0
        api.createReport = {
            calls++
            pending.await()
        }
        val viewModel = ReportViewModel(ReportRepository(api), sessions, Dispatchers.Unconfined)

        viewModel.createReport(reportRequest())
        viewModel.createReport(reportRequest())

        assertEquals(1, calls)
        assertTrue(viewModel.createState.value is UiState.Loading)
        pending.complete(reportReceipt())
        assertTrue(viewModel.createState.value is UiState.Success)
    }

    @Test
    fun successfulReportSubmissionIsBlockedUntilExplicitReset() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        var calls = 0
        api.createReport = { calls++; reportReceipt() }
        val viewModel = ReportViewModel(ReportRepository(api), sessions, Dispatchers.Unconfined)

        viewModel.createReport(reportRequest())
        viewModel.createReport(reportRequest())
        assertEquals(1, calls)

        viewModel.resetCreateState()
        viewModel.createReport(reportRequest())
        assertEquals(2, calls)
    }

    @Test
    fun reportSubmissionCanBeRetriedAfterFailure() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        var calls = 0
        api.createReport = {
            calls++
            if (calls == 1) error("Temporary report failure")
            reportReceipt()
        }
        val viewModel = ReportViewModel(ReportRepository(api), sessions, Dispatchers.Unconfined)

        viewModel.createReport(reportRequest())
        assertTrue(viewModel.createState.value is UiState.Error)
        viewModel.createReport(reportRequest())

        assertEquals(2, calls)
        assertTrue(viewModel.createState.value is UiState.Success)
    }

    @Test
    fun reportListAndDetailResponsesAreDiscardedAfterSessionChange() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        val pendingList = Pending<ContributionPageDto<ReportViewDto>>()
        val pendingDetail = Pending<ReportViewDto>()
        api.listReports = { _, _, _, _ -> pendingList.await() }
        api.getReport = { pendingDetail.await() }
        val viewModel = ReportViewModel(ReportRepository(api), sessions, Dispatchers.Unconfined)

        viewModel.loadReports(ReportStatusDto.OPEN)
        sessions.clearForLogout()
        pendingList.complete(reportPage())
        assertNull(viewModel.reportsState.value)
        assertNull(viewModel.statusFilter.value)

        viewModel.loadReport("report-id")
        sessions.update(nextTokens())
        pendingDetail.complete(reportView())
        assertNull(viewModel.reportState.value)
    }

    @Test
    fun proposalPaginationAppendsOnlyNewIdsAndKeepsFilterAndSort() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        val requests = mutableListOf<Triple<ProposalStatusDto?, Int, String?>>()
        api.listProposals = { status, page, _, sort ->
            requests += Triple(status, page, sort)
            if (page == 0) {
                ContributionPageDto(listOf(proposalResponse()), ContributionPageMetadataDto(0, 2, 3, 2, true))
            } else {
                ContributionPageDto(
                    listOf(proposalResponse(), proposalResponse().copy(id = "proposal-next")),
                    ContributionPageMetadataDto(1, 2, 3, 2, false),
                )
            }
        }
        val viewModel = ProposalViewModel(ProposalRepository(api), sessions, Dispatchers.Unconfined)

        viewModel.loadProposals(ProposalStatusDto.IN_REVIEW, size = 2, sort = "updatedAt,asc")
        viewModel.loadNextPage()

        val page = (viewModel.proposalsState.value as UiState.Success).value
        assertEquals(listOf("proposal-id", "proposal-next"), page.content.map { it.id })
        assertEquals(1, page.page.page)
        assertEquals(listOf(
            Triple(ProposalStatusDto.IN_REVIEW, 0, "updatedAt,asc"),
            Triple(ProposalStatusDto.IN_REVIEW, 1, "updatedAt,asc"),
        ), requests)
    }

    @Test
    fun reportPaginationAppendsOnlyNewIdsAndKeepsFilterAndSort() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        val requests = mutableListOf<Triple<ReportStatusDto?, Int, String?>>()
        api.listReports = { status, page, _, sort ->
            requests += Triple(status, page, sort)
            if (page == 0) {
                ContributionPageDto(listOf(reportView()), ContributionPageMetadataDto(0, 2, 3, 2, true))
            } else {
                ContributionPageDto(
                    listOf(reportView(), reportView().copy(id = "report-next")),
                    ContributionPageMetadataDto(1, 2, 3, 2, false),
                )
            }
        }
        val viewModel = ReportViewModel(ReportRepository(api), sessions, Dispatchers.Unconfined)

        viewModel.loadReports(ReportStatusDto.OPEN, size = 2, sort = "updatedAt,asc")
        viewModel.loadNextPage()

        val page = (viewModel.reportsState.value as UiState.Success).value
        assertEquals(listOf("report-id", "report-next"), page.content.map { it.id })
        assertEquals(1, page.page.page)
        assertEquals(listOf(
            Triple(ReportStatusDto.OPEN, 0, "updatedAt,asc"),
            Triple(ReportStatusDto.OPEN, 1, "updatedAt,asc"),
        ), requests)
    }

    @Test
    fun proposalPaginationBlocksConcurrentCallsAndCanRetryAfterFailure() {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        var nextPageCalls = 0
        val pending = Pending<ContributionPageDto<ProposalResponseDto>>()
        api.listProposals = { _, page, _, _ ->
            if (page == 0) {
                ContributionPageDto(listOf(proposalResponse()), ContributionPageMetadataDto(0, 1, 2, 2, true))
            } else {
                nextPageCalls++
                if (nextPageCalls == 1) error("Temporary paging failure")
                pending.await()
            }
        }
        val viewModel = ProposalViewModel(ProposalRepository(api), sessions, Dispatchers.Unconfined)
        viewModel.loadProposals(size = 1)

        viewModel.loadNextPage()
        assertEquals(1, nextPageCalls)
        assertTrue(viewModel.paginationError.value != null)
        assertEquals(listOf("proposal-id"), (viewModel.proposalsState.value as UiState.Success).value.content.map { it.id })

        viewModel.loadNextPage()
        viewModel.loadNextPage()
        assertEquals(2, nextPageCalls)
        assertTrue(viewModel.isLoadingMore.value)
        pending.complete(
            ContributionPageDto(
                listOf(proposalResponse().copy(id = "proposal-next")),
                ContributionPageMetadataDto(1, 1, 2, 2, false),
            ),
        )
        assertEquals(2, (viewModel.proposalsState.value as UiState.Success).value.content.size)
        assertNull(viewModel.paginationError.value)
        assertTrue(!viewModel.isLoadingMore.value)
    }

    @Test
    fun submissionEventsAreDeliveredOnceAndAreNotReplayedToANewCollector() = runBlocking {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        api.createProposal = { proposalResponse() }
        val viewModel = ProposalViewModel(ProposalRepository(api), sessions, Dispatchers.Unconfined)
        val firstEvents = mutableListOf<ProposalSubmissionEvent>()
        val eventScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val firstCollector = eventScope.launch { viewModel.submissionEvents.collect(firstEvents::add) }

        viewModel.createProposal(proposalRequest())

        assertTrue(viewModel.createState.value is UiState.Success)
        assertEquals(1, firstEvents.size)
        assertTrue(viewModel.isCurrentSession(firstEvents.single().sessionGeneration))
        firstCollector.cancel()
        val replayed = withTimeoutOrNull(50) { viewModel.submissionEvents.first() }
        assertNull(replayed)
        sessions.update(nextTokens())
        assertNull(viewModel.createState.value)
        eventScope.cancel()
    }

    @Test
    fun reportSubmissionEventIsDeliveredOnceAndIsNotReplayedToANewCollector() = runBlocking {
        val sessions = authenticatedSession()
        val api = FakeContributionsApi()
        api.createReport = { reportReceipt() }
        val viewModel = ReportViewModel(ReportRepository(api), sessions, Dispatchers.Unconfined)
        val firstEvents = mutableListOf<ReportSubmissionEvent>()
        val eventScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val firstCollector = eventScope.launch { viewModel.submissionEvents.collect(firstEvents::add) }

        viewModel.createReport(reportRequest())

        assertTrue(viewModel.createState.value is UiState.Success)
        assertEquals(1, firstEvents.size)
        assertTrue(viewModel.isCurrentSession(firstEvents.single().sessionGeneration))
        firstCollector.cancel()
        val replayed = withTimeoutOrNull(50) { viewModel.submissionEvents.first() }
        assertNull(replayed)
        sessions.expire()
        assertNull(viewModel.createState.value)
        eventScope.cancel()
    }

    private fun authenticatedSession(): SessionManager = SessionManager(MemoryTokenStore()).also {
        it.update(nextTokens())
    }

    private fun nextTokens() = SessionTokens("access-next", 900, "refresh-next", 60_000)

    private fun proposalRequest() = ProposalCreateRequestDto(
        operation = ProposalOperationDto.CREATE,
        proposedData = JsonObject(),
    )

    private fun proposalResponse() = ProposalResponseDto(
        id = "proposal-id",
        operation = ProposalOperationDto.CREATE,
        targetResourceId = null,
        baseResourceVersion = null,
        proposedData = JsonObject(),
        schemaVersion = 1,
        moderationStatus = ProposalStatusDto.SUBMITTED,
        submittedAt = "2026-12-18T10:00:00Z",
        reviewedAt = null,
        reviewNote = null,
    )

    private fun reportRequest() = ReportCreateRequestDto(
        target = ReportTargetDto(ReportTargetTypeDto.RESOURCE, "resource-id"),
        reportType = ReportTypeDto.OTHER,
    )

    private fun reportReceipt() = ReportReceiptDto(
        id = "report-id",
        status = ReportStatusDto.OPEN,
        createdAt = "2026-12-18T10:00:00Z",
    )

    private fun reportView() = ReportViewDto(
        id = "report-id",
        status = ReportStatusDto.OPEN,
        createdAt = "2026-12-18T10:00:00Z",
        resourceId = "resource-id",
        emergencyContactId = null,
        reportType = ReportTypeDto.OTHER,
        description = null,
        resolutionNote = null,
    )

    private fun proposalPage() = ContributionPageDto(
        content = listOf(proposalResponse()),
        page = ContributionPageMetadataDto(0, 20, 1, 1, false),
    )

    private fun reportPage() = ContributionPageDto(
        content = listOf(reportView()),
        page = ContributionPageMetadataDto(0, 20, 1, 1, false),
    )

    private class MemoryTokenStore : TokenStore {
        private var tokens: SessionTokens? = null
        override fun read(): SessionTokens? = tokens
        override fun write(tokens: SessionTokens) { this.tokens = tokens }
        override fun clear() { tokens = null }
    }

    private class Pending<T> {
        private lateinit var continuation: Continuation<T>
        suspend fun await(): T = suspendCoroutine { continuation = it }
        fun complete(value: T) = continuation.resume(value)
    }

    private class FakeContributionsApi : ContributionsApi {
        var createProposal: suspend (ProposalCreateRequestDto) -> ProposalResponseDto = { error("Unexpected proposal create") }
        var listProposals: suspend (ProposalStatusDto?, Int, Int, String?) -> ContributionPageDto<ProposalResponseDto> =
            { _, _, _, _ -> error("Unexpected proposal list") }
        var getProposal: suspend (String) -> ProposalResponseDto = { error("Unexpected proposal detail") }
        var withdrawProposal: suspend (String, String?) -> Response<Unit> = { _, _ -> error("Unexpected proposal withdraw") }
        var createReport: suspend (ReportCreateRequestDto) -> ReportReceiptDto = { error("Unexpected report create") }
        var listReports: suspend (ReportStatusDto?, Int, Int, String?) -> ContributionPageDto<ReportViewDto> =
            { _, _, _, _ -> error("Unexpected report list") }
        var getReport: suspend (String) -> ReportViewDto = { error("Unexpected report detail") }

        override suspend fun createProposal(request: ProposalCreateRequestDto, sessionBinding: SessionBinding?) = createProposal.invoke(request)
        override suspend fun listProposals(status: ProposalStatusDto?, page: Int, size: Int, sort: String?, sessionBinding: SessionBinding?) =
            listProposals.invoke(status, page, size, sort)
        override suspend fun getProposal(proposalId: String, sessionBinding: SessionBinding?) = getProposal.invoke(proposalId)
        override suspend fun withdrawProposal(proposalId: String, reason: String?, sessionBinding: SessionBinding?) =
            withdrawProposal.invoke(proposalId, reason)
        override suspend fun createReport(request: ReportCreateRequestDto, sessionBinding: SessionBinding?) = createReport.invoke(request)
        override suspend fun listReports(status: ReportStatusDto?, page: Int, size: Int, sort: String?, sessionBinding: SessionBinding?) =
            listReports.invoke(status, page, size, sort)
        override suspend fun getReport(reportId: String, sessionBinding: SessionBinding?) = getReport.invoke(reportId)
    }
}
