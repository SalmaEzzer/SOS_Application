package com.supmti.sos_application.features.contributions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.supmti.sos_application.core.network.ApiClient
import com.supmti.sos_application.features.contributions.data.ContributionsApi
import com.supmti.sos_application.features.contributions.data.ProposalRepository
import com.supmti.sos_application.features.contributions.data.ReportRepository

/** Creates Contributions ViewModels using services from the application's authenticated ApiClient. */
class ContributionsViewModelFactory(
    apiClient: ApiClient,
) : ViewModelProvider.Factory {
    private val contributionsApi = apiClient.createService(ContributionsApi::class.java)
    private val sessions = apiClient.sessionManager

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when (modelClass) {
        ProposalViewModel::class.java -> ProposalViewModel(
            ProposalRepository(contributionsApi),
            sessions,
        ) as T
        ReportViewModel::class.java -> ReportViewModel(
            ReportRepository(contributionsApi),
            sessions,
        ) as T
        else -> throw IllegalArgumentException("Unknown Contributions ViewModel: ${modelClass.name}")
    }
}
