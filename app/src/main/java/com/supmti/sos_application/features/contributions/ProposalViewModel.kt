package com.supmti.sos_application.features.contributions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.supmti.sos_application.core.network.NetworkResult
import com.supmti.sos_application.core.network.NetworkError
import com.supmti.sos_application.core.network.SessionManager
import com.supmti.sos_application.core.network.UiState
import com.supmti.sos_application.features.contributions.data.ContributionPageDto
import com.supmti.sos_application.features.contributions.data.ProposalCreateRequestDto
import com.supmti.sos_application.features.contributions.data.ProposalRepository
import com.supmti.sos_application.features.contributions.data.ProposalResponseDto
import com.supmti.sos_application.features.contributions.data.ProposalStatusDto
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

internal class ProposalSubmissionEvent(
    val sessionGeneration: Long,
    val response: ProposalResponseDto,
)

internal class ProposalViewModel(
    private val repository: ProposalRepository,
    private val sessions: SessionManager,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModel() {
    private val mutableCreateState = MutableStateFlow<UiState<ProposalResponseDto>?>(null)
    val createState: StateFlow<UiState<ProposalResponseDto>?> = mutableCreateState.asStateFlow()

    private val mutableProposalsState =
        MutableStateFlow<UiState<ContributionPageDto<ProposalResponseDto>>?>(null)
    val proposalsState: StateFlow<UiState<ContributionPageDto<ProposalResponseDto>>?> =
        mutableProposalsState.asStateFlow()

    private val mutableProposalState = MutableStateFlow<UiState<ProposalResponseDto>?>(null)
    val proposalState: StateFlow<UiState<ProposalResponseDto>?> = mutableProposalState.asStateFlow()

    private val mutableWithdrawState = MutableStateFlow<UiState<Unit>?>(null)
    val withdrawState: StateFlow<UiState<Unit>?> = mutableWithdrawState.asStateFlow()

    private val mutableStatusFilter = MutableStateFlow<ProposalStatusDto?>(null)
    val statusFilter: StateFlow<ProposalStatusDto?> = mutableStatusFilter.asStateFlow()

    private val mutableSort = MutableStateFlow("submittedAt,desc")
    val sort: StateFlow<String> = mutableSort.asStateFlow()

    private val mutableIsLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = mutableIsLoadingMore.asStateFlow()

    private val mutablePaginationError = MutableStateFlow<NetworkError?>(null)
    val paginationError: StateFlow<NetworkError?> = mutablePaginationError.asStateFlow()

    private val mutableSubmissionEvents = Channel<ProposalSubmissionEvent>(Channel.BUFFERED)
    /** A successful submission is delivered to one collector and is not replayed on recomposition. */
    val submissionEvents = mutableSubmissionEvents.receiveAsFlow()

    // The navigation entry owns one session. A stale click must not write as the next account.
    private val ownerGeneration = sessions.generation()
    @Volatile
    private var observedGeneration = ownerGeneration

    private var createJob: Job? = null
    private var proposalsJob: Job? = null
    private var nextPageJob: Job? = null
    private var proposalJob: Job? = null
    private var withdrawJob: Job? = null
    private var pageSize = 20
    private var queryGeneration = 0L

    init {
        viewModelScope.launch(dispatcher) {
            sessions.generations.collect(::resetForGeneration)
        }
    }

    fun isCurrentSession(generation: Long): Boolean =
        generation == sessions.generation() && generation == observedGeneration

    fun createProposal(request: ProposalCreateRequestDto) {
        if (sessions.generation() != ownerGeneration) return
        if (createJob?.isActive == true || mutableCreateState.value is UiState.Success) return
        val generation = ownerGeneration
        mutableCreateState.value = UiState.Loading
        createJob = viewModelScope.launch(dispatcher) {
            if (!isCurrentSession(generation)) return@launch
            val result = repository.createProposal(request, generation)
            if (!isCurrentSession(generation)) return@launch
            when (result) {
                is NetworkResult.Success -> {
                    mutableCreateState.value = UiState.Success(result.value)
                    if (isCurrentSession(generation)) {
                        mutableSubmissionEvents.trySend(ProposalSubmissionEvent(generation, result.value))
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

    fun loadProposals(
        status: ProposalStatusDto? = null,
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
        proposalsJob?.cancel()
        mutableProposalsState.value = UiState.Loading
        proposalsJob = viewModelScope.launch(dispatcher) {
            if (!isCurrentSession(generation)) return@launch
            val result = repository.listProposals(status, page, pageSize, selectedSort, generation)
            if (isCurrentSession(generation)) mutableProposalsState.value = result.toUiState()
        }
    }

    /** Reloads the first page with the selected status; pass null to clear the filter. */
    fun filterProposals(status: ProposalStatusDto?) {
        loadProposals(status = status, page = 0, size = pageSize, sort = mutableSort.value)
    }

    fun sortProposals(sort: String) {
        if (sort !in PROPOSAL_SORTS) return
        loadProposals(
            status = mutableStatusFilter.value,
            page = 0,
            size = pageSize,
            sort = sort,
        )
    }

    fun refreshProposals() {
        loadProposals(
            status = mutableStatusFilter.value,
            page = 0,
            size = pageSize,
            sort = mutableSort.value,
        )
    }

    fun loadNextPage() {
        val currentPage = (mutableProposalsState.value as? UiState.Success)?.value ?: return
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
                when (val result = repository.listProposals(status, nextPage, pageSize, selectedSort, sessionGeneration)) {
                    is NetworkResult.Success -> {
                        if (!isCurrentSession(sessionGeneration) || queryGeneration != requestGeneration) return@launch
                        val latestPage = (mutableProposalsState.value as? UiState.Success)?.value ?: return@launch
                        val merged = (latestPage.content + result.value.content).distinctBy { it.id }
                        mutableProposalsState.value = UiState.Success(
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

    fun loadProposal(proposalId: String) {
        val generation = currentGeneration()
        proposalJob?.cancel()
        mutableProposalState.value = UiState.Loading
        proposalJob = viewModelScope.launch(dispatcher) {
            if (!isCurrentSession(generation)) return@launch
            val result = repository.getProposal(proposalId, generation)
            if (isCurrentSession(generation)) mutableProposalState.value = result.toUiState()
        }
    }

    fun withdrawProposal(proposalId: String, reason: String? = null) {
        if (sessions.generation() != ownerGeneration) return
        if (withdrawJob?.isActive == true) return
        val generation = ownerGeneration
        mutableWithdrawState.value = UiState.Loading
        withdrawJob = viewModelScope.launch(dispatcher) {
            if (!isCurrentSession(generation)) return@launch
            val result = repository.withdrawProposal(proposalId, reason, generation)
            if (isCurrentSession(generation)) mutableWithdrawState.value = result.toUiState()
        }
    }

    fun clearWithdrawState() {
        if (withdrawJob?.isActive != true) mutableWithdrawState.value = null
    }

    private fun currentGeneration(): Long = sessions.generation().also(::resetForGeneration)

    private fun resetForGeneration(generation: Long) {
        if (generation == observedGeneration) return
        observedGeneration = generation
        createJob?.cancel()
        proposalsJob?.cancel()
        nextPageJob?.cancel()
        proposalJob?.cancel()
        withdrawJob?.cancel()
        createJob = null
        proposalsJob = null
        nextPageJob = null
        proposalJob = null
        withdrawJob = null
        mutableCreateState.value = null
        mutableProposalsState.value = null
        mutableProposalState.value = null
        mutableWithdrawState.value = null
        mutableStatusFilter.value = null
        mutableSort.value = "submittedAt,desc"
        queryGeneration++
        mutableIsLoadingMore.value = false
        mutablePaginationError.value = null
        while (mutableSubmissionEvents.tryReceive().isSuccess) { }
    }

    override fun onCleared() {
        createJob?.cancel()
        proposalsJob?.cancel()
        nextPageJob?.cancel()
        proposalJob?.cancel()
        withdrawJob?.cancel()
        mutableSubmissionEvents.close()
        super.onCleared()
    }
}

private val PROPOSAL_SORTS = setOf(
    "submittedAt,desc",
    "submittedAt,asc",
    "updatedAt,desc",
    "updatedAt,asc",
)

private fun <T> NetworkResult<T>.toUiState(): UiState<T> = when (this) {
    is NetworkResult.Success -> UiState.Success(value)
    is NetworkResult.Failure -> UiState.Error(error)
}
