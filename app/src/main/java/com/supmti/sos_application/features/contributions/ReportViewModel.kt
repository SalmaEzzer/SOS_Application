package com.supmti.sos_application.features.contributions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.supmti.sos_application.core.network.NetworkResult
import com.supmti.sos_application.core.network.NetworkError
import com.supmti.sos_application.core.network.SessionManager
import com.supmti.sos_application.core.network.UiState
import com.supmti.sos_application.features.contributions.data.ContributionPageDto
import com.supmti.sos_application.features.contributions.data.ReportCreateRequestDto
import com.supmti.sos_application.features.contributions.data.ReportReceiptDto
import com.supmti.sos_application.features.contributions.data.ReportRepository
import com.supmti.sos_application.features.contributions.data.ReportStatusDto
import com.supmti.sos_application.features.contributions.data.ReportViewDto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

internal class ReportSubmissionEvent(
    val sessionGeneration: Long,
    val receipt: ReportReceiptDto,
)

internal class ReportViewModel(
    private val repository: ReportRepository,
    private val sessions: SessionManager,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModel() {
    private val mutableCreateState = MutableStateFlow<UiState<ReportReceiptDto>?>(null)
    val createState: StateFlow<UiState<ReportReceiptDto>?> = mutableCreateState.asStateFlow()

    private val mutableReportsState =
        MutableStateFlow<UiState<ContributionPageDto<ReportViewDto>>?>(null)
    val reportsState: StateFlow<UiState<ContributionPageDto<ReportViewDto>>?> = mutableReportsState.asStateFlow()

    private val mutableReportState = MutableStateFlow<UiState<ReportViewDto>?>(null)
    val reportState: StateFlow<UiState<ReportViewDto>?> = mutableReportState.asStateFlow()

    private val mutableStatusFilter = MutableStateFlow<ReportStatusDto?>(null)
    val statusFilter: StateFlow<ReportStatusDto?> = mutableStatusFilter.asStateFlow()

    private val mutableSort = MutableStateFlow("createdAt,desc")
    val sort: StateFlow<String> = mutableSort.asStateFlow()

    private val mutableIsLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = mutableIsLoadingMore.asStateFlow()

    private val mutablePaginationError = MutableStateFlow<NetworkError?>(null)
    val paginationError: StateFlow<NetworkError?> = mutablePaginationError.asStateFlow()

    private val mutableSubmissionEvents = Channel<ReportSubmissionEvent>(Channel.BUFFERED)
    /** A successful submission is delivered to one collector and is not replayed on recomposition. */
    val submissionEvents = mutableSubmissionEvents.receiveAsFlow()

    // The navigation entry owns one session. A stale click must not write as the next account.
    private val ownerGeneration = sessions.generation()
    @Volatile
    private var observedGeneration = ownerGeneration

    private var createJob: Job? = null
    private var reportsJob: Job? = null
    private var nextPageJob: Job? = null
    private var reportJob: Job? = null
    private var pageSize = 20
    private var queryGeneration = 0L

    init {
        viewModelScope.launch(dispatcher) {
            sessions.generations.collect(::resetForGeneration)
        }
    }

    fun isCurrentSession(generation: Long): Boolean =
        generation == sessions.generation() && generation == observedGeneration

    fun createReport(request: ReportCreateRequestDto) {
        if (sessions.generation() != ownerGeneration) return
        if (createJob?.isActive == true || mutableCreateState.value is UiState.Success) return
        val generation = ownerGeneration
        mutableCreateState.value = UiState.Loading
        createJob = viewModelScope.launch(dispatcher) {
            if (!isCurrentSession(generation)) return@launch
            val result = repository.createReport(request, generation)
            if (!isCurrentSession(generation)) return@launch
            when (result) {
                is NetworkResult.Success -> {
                    mutableCreateState.value = UiState.Success(result.value)
                    if (isCurrentSession(generation)) {
                        mutableSubmissionEvents.trySend(ReportSubmissionEvent(generation, result.value))
                    }
                }
                is NetworkResult.Failure -> mutableCreateState.value = UiState.Error(result.error)
            }
        }
    }

    /** Allows a new submission after the form explicitly resets or leaves composition. */
    fun resetCreateState() {
        createJob?.cancel()
        createJob = null
        mutableCreateState.value = null
        while (mutableSubmissionEvents.tryReceive().isSuccess) { }
    }

    fun loadReports(
        status: ReportStatusDto? = null,
        page: Int = 0,
        size: Int = 20,
        sort: String? = null,
    ) {
        val generation = currentGeneration()
        val selectedSort = sort ?: mutableSort.value
        queryGeneration++
        nextPageJob?.cancel()
        nextPageJob = null
        mutableIsLoadingMore.value = false
        mutablePaginationError.value = null
        mutableStatusFilter.value = status
        mutableSort.value = selectedSort
        pageSize = size.coerceIn(1, 50)
        reportsJob?.cancel()
        mutableReportsState.value = UiState.Loading
        reportsJob = viewModelScope.launch(dispatcher) {
            if (!isCurrentSession(generation)) return@launch
            val result = repository.listReports(status, page, pageSize, selectedSort, generation)
            if (isCurrentSession(generation)) mutableReportsState.value = result.toUiState()
        }
    }

    /** Reloads the first page with the selected status; pass null to clear the filter. */
    fun filterReports(status: ReportStatusDto?) {
        loadReports(status = status, page = 0, size = pageSize, sort = mutableSort.value)
    }

    fun sortReports(sort: String) {
        if (sort !in REPORT_SORTS) return
        loadReports(status = mutableStatusFilter.value, page = 0, size = pageSize, sort = sort)
    }

    fun refreshReports() {
        loadReports(
            status = mutableStatusFilter.value,
            page = 0,
            size = pageSize,
            sort = mutableSort.value,
        )
    }

    fun loadNextPage() {
        val currentPage = (mutableReportsState.value as? UiState.Success)?.value ?: return
        if (!currentPage.page.hasNext || nextPageJob?.isActive == true || mutableIsLoadingMore.value) return
        val sessionGeneration = currentGeneration()
        val requestGeneration = queryGeneration
        val nextPage = currentPage.page.page + 1
        val status = mutableStatusFilter.value
        val selectedSort = mutableSort.value
        mutableIsLoadingMore.value = true
        mutablePaginationError.value = null
        nextPageJob = viewModelScope.launch(dispatcher) {
            try {
                if (!isCurrentSession(sessionGeneration) || queryGeneration != requestGeneration) return@launch
                when (val result = repository.listReports(status, nextPage, pageSize, selectedSort, sessionGeneration)) {
                    is NetworkResult.Success -> {
                        if (!isCurrentSession(sessionGeneration) || queryGeneration != requestGeneration) return@launch
                        val latestPage = (mutableReportsState.value as? UiState.Success)?.value ?: return@launch
                        val merged = (latestPage.content + result.value.content).distinctBy { it.id }
                        mutableReportsState.value = UiState.Success(
                            result.value.copy(content = merged),
                        )
                    }
                    is NetworkResult.Failure -> {
                        if (isCurrentSession(sessionGeneration) && queryGeneration == requestGeneration) {
                            mutablePaginationError.value = result.error
                        }
                    }
                }
            } finally {
                if (isCurrentSession(sessionGeneration) && queryGeneration == requestGeneration) {
                    mutableIsLoadingMore.value = false
                }
            }
        }
    }

    fun loadReport(reportId: String) {
        val generation = currentGeneration()
        reportJob?.cancel()
        mutableReportState.value = UiState.Loading
        reportJob = viewModelScope.launch(dispatcher) {
            if (!isCurrentSession(generation)) return@launch
            val result = repository.getReport(reportId, generation)
            if (isCurrentSession(generation)) mutableReportState.value = result.toUiState()
        }
    }

    private fun currentGeneration(): Long = sessions.generation().also(::resetForGeneration)

    private fun resetForGeneration(generation: Long) {
        if (generation == observedGeneration) return
        observedGeneration = generation
        createJob?.cancel()
        reportsJob?.cancel()
        nextPageJob?.cancel()
        reportJob?.cancel()
        createJob = null
        reportsJob = null
        nextPageJob = null
        reportJob = null
        mutableCreateState.value = null
        mutableReportsState.value = null
        mutableReportState.value = null
        mutableStatusFilter.value = null
        mutableSort.value = "createdAt,desc"
        queryGeneration++
        mutableIsLoadingMore.value = false
        mutablePaginationError.value = null
        while (mutableSubmissionEvents.tryReceive().isSuccess) { }
    }

    override fun onCleared() {
        createJob?.cancel()
        reportsJob?.cancel()
        nextPageJob?.cancel()
        reportJob?.cancel()
        mutableSubmissionEvents.close()
        super.onCleared()
    }
}

private val REPORT_SORTS = setOf(
    "createdAt,desc",
    "createdAt,asc",
    "updatedAt,desc",
    "updatedAt,asc",
)

private fun <T> NetworkResult<T>.toUiState(): UiState<T> = when (this) {
    is NetworkResult.Success -> UiState.Success(value)
    is NetworkResult.Failure -> UiState.Error(error)
}
