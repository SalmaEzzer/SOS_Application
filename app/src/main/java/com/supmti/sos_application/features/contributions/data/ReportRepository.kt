package com.supmti.sos_application.features.contributions.data

import com.supmti.sos_application.core.network.ApiErrorMapper
import com.supmti.sos_application.core.network.NetworkResult
import com.supmti.sos_application.core.network.SessionBinding
import kotlinx.coroutines.CancellationException

/** Wraps the user-facing report endpoints and translates transport failures. */
internal class ReportRepository(
    private val api: ContributionsApi,
) {
    suspend fun createReport(
        request: ReportCreateRequestDto,
        sessionGeneration: Long,
    ): NetworkResult<ReportReceiptDto> = execute {
        api.createReport(request, SessionBinding(sessionGeneration))
    }

    suspend fun listReports(
        status: ReportStatusDto? = null,
        page: Int = 0,
        size: Int = 20,
        sort: String? = null,
        sessionGeneration: Long,
    ): NetworkResult<ContributionPageDto<ReportViewDto>> = execute {
        api.listReports(status = status, page = page, size = size, sort = sort,
            sessionBinding = SessionBinding(sessionGeneration))
    }

    suspend fun getReport(reportId: String, sessionGeneration: Long): NetworkResult<ReportViewDto> = execute {
        api.getReport(reportId, SessionBinding(sessionGeneration))
    }

    private suspend fun <T> execute(block: suspend () -> T): NetworkResult<T> = try {
        NetworkResult.Success(block())
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        NetworkResult.Failure(ApiErrorMapper.fromThrowable(exception))
    }
}
