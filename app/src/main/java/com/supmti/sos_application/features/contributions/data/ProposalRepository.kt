package com.supmti.sos_application.features.contributions.data

import com.supmti.sos_application.core.network.ApiErrorMapper
import com.supmti.sos_application.core.network.NetworkResult
import com.supmti.sos_application.core.network.SessionBinding
import kotlinx.coroutines.CancellationException

/** Wraps the user-facing proposal endpoints and translates transport failures. */
internal class ProposalRepository(
    private val api: ContributionsApi,
) {
    suspend fun createProposal(
        request: ProposalCreateRequestDto,
        sessionGeneration: Long,
    ): NetworkResult<ProposalResponseDto> = execute {
        api.createProposal(request, SessionBinding(sessionGeneration))
    }

    suspend fun listProposals(
        status: ProposalStatusDto? = null,
        page: Int = 0,
        size: Int = 20,
        sort: String? = null,
        sessionGeneration: Long,
    ): NetworkResult<ContributionPageDto<ProposalResponseDto>> = execute {
        api.listProposals(status = status, page = page, size = size, sort = sort,
            sessionBinding = SessionBinding(sessionGeneration))
    }

    suspend fun getProposal(proposalId: String, sessionGeneration: Long): NetworkResult<ProposalResponseDto> = execute {
        api.getProposal(proposalId, SessionBinding(sessionGeneration))
    }

    suspend fun withdrawProposal(
        proposalId: String,
        reason: String? = null,
        sessionGeneration: Long,
    ): NetworkResult<Unit> = try {
        val response = api.withdrawProposal(proposalId, reason, SessionBinding(sessionGeneration))
        if (response.isSuccessful) {
            NetworkResult.Success(Unit)
        } else {
            NetworkResult.Failure(
                ApiErrorMapper.fromHttp(response.code(), response.errorBody()?.string()),
            )
        }
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        NetworkResult.Failure(ApiErrorMapper.fromThrowable(exception))
    }

    private suspend fun <T> execute(block: suspend () -> T): NetworkResult<T> = try {
        NetworkResult.Success(block())
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        NetworkResult.Failure(ApiErrorMapper.fromThrowable(exception))
    }
}
