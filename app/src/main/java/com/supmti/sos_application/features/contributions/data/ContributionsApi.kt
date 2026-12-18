package com.supmti.sos_application.features.contributions.data

import com.supmti.sos_application.core.network.SessionBinding
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Tag

/** User-facing Proposal and Report endpoints. Uses the shared ApiClient when instantiated. */
internal interface ContributionsApi {
    @POST("proposals")
    suspend fun createProposal(
        @Body request: ProposalCreateRequestDto,
        @Tag sessionBinding: SessionBinding? = null,
    ): ProposalResponseDto

    @GET("proposals")
    suspend fun listProposals(
        @Query("status") status: ProposalStatusDto? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20,
        @Query("sort") sort: String? = null,
        @Tag sessionBinding: SessionBinding? = null,
    ): ContributionPageDto<ProposalResponseDto>

    @GET("proposals/{proposalId}")
    suspend fun getProposal(
        @Path("proposalId") proposalId: String,
        @Tag sessionBinding: SessionBinding? = null,
    ): ProposalResponseDto

    @DELETE("proposals/{proposalId}")
    suspend fun withdrawProposal(
        @Path("proposalId") proposalId: String,
        @Query("reason") reason: String? = null,
        @Tag sessionBinding: SessionBinding? = null,
    ): Response<Unit>

    @POST("reports")
    suspend fun createReport(
        @Body request: ReportCreateRequestDto,
        @Tag sessionBinding: SessionBinding? = null,
    ): ReportReceiptDto

    @GET("reports")
    suspend fun listReports(
        @Query("status") status: ReportStatusDto? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20,
        @Query("sort") sort: String? = null,
        @Tag sessionBinding: SessionBinding? = null,
    ): ContributionPageDto<ReportViewDto>

    @GET("reports/{reportId}")
    suspend fun getReport(
        @Path("reportId") reportId: String,
        @Tag sessionBinding: SessionBinding? = null,
    ): ReportViewDto
}
