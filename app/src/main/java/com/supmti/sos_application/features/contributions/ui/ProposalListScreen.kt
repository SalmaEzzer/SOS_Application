package com.supmti.sos_application.features.contributions.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.supmti.sos_application.R
import com.supmti.sos_application.core.network.UiState
import com.supmti.sos_application.core.ui.components.SOSEmptyState
import com.supmti.sos_application.core.ui.components.SOSFilterChip
import com.supmti.sos_application.core.ui.components.SOSLoadingState
import com.supmti.sos_application.core.ui.components.SOSSecondaryButton
import com.supmti.sos_application.core.ui.components.SOSTopBar
import com.supmti.sos_application.core.ui.theme.SOSSpacing
import com.supmti.sos_application.features.contributions.ProposalViewModel
import com.supmti.sos_application.features.contributions.data.ProposalResponseDto
import com.supmti.sos_application.features.contributions.data.ProposalStatusDto

@Composable
internal fun ProposalListScreen(
    viewModel: ProposalViewModel,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onCreateProposal: () -> Unit = {},
) {
    val proposalsState by viewModel.proposalsState.collectAsState()
    val detailState by viewModel.proposalState.collectAsState()
    val selectedFilter by viewModel.statusFilter.collectAsState()
    val selectedSort by viewModel.sort.collectAsState()
    val loadingMore by viewModel.isLoadingMore.collectAsState()
    val paginationError by viewModel.paginationError.collectAsState()
    val withdrawState by viewModel.withdrawState.collectAsState()
    var selectedProposalId by remember { mutableStateOf<String?>(null) }
    var proposalToWithdraw by remember { mutableStateOf<ProposalResponseDto?>(null) }
    var withdrawalSucceeded by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) { viewModel.loadProposals() }
    LaunchedEffect(withdrawState) {
        if (withdrawState is UiState.Success) {
            viewModel.clearWithdrawState()
            proposalToWithdraw = null
            selectedProposalId = null
            withdrawalSucceeded = true
            viewModel.refreshProposals()
        }
    }

    Column(
        modifier = modifier.fillMaxSize().statusBarsPadding()
            .padding(horizontal = SOSSpacing.ScreenHorizontal, vertical = SOSSpacing.Small),
        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small),
    ) {
        SOSTopBar(stringResource(R.string.proposal_list_title), onBack = onBack, actions = {
            TextButton(onClick = onCreateProposal) { Text(stringResource(R.string.proposal_list_new)) }
            TextButton(onClick = viewModel::refreshProposals) { Text(stringResource(R.string.proposal_list_refresh)) }
        })
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Small),
        ) {
            SOSFilterChip(stringResource(R.string.contributions_filter_all), selectedFilter == null, onClick = {
                viewModel.filterProposals(null)
                withdrawalSucceeded = false
            })
            ProposalStatusDto.entries.forEach { status ->
                SOSFilterChip(status.label(), selectedFilter == status, onClick = {
                    viewModel.filterProposals(status)
                    withdrawalSucceeded = false
                })
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Small),
        ) {
            Text(stringResource(R.string.contributions_sort_title), modifier = Modifier.padding(vertical = 8.dp))
            proposalSortOptions.forEach { (sort, labelId) ->
                SOSFilterChip(stringResource(labelId), selectedSort == sort, onClick = { viewModel.sortProposals(sort) })
            }
        }
        if (withdrawalSucceeded) Text(stringResource(R.string.proposal_withdraw_success))

        when (val state = proposalsState) {
            null, UiState.Loading -> SOSLoadingState(
                stringResource(R.string.proposal_list_loading),
                Modifier.fillMaxWidth(),
            )
            is UiState.Error -> Column(verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
                Text(contributionErrorMessage(state.error), color = MaterialTheme.colorScheme.error)
                SOSSecondaryButton(stringResource(R.string.contributions_error_retry), viewModel::refreshProposals)
            }
            is UiState.Success -> {
                if (state.value.content.isEmpty()) {
                    SOSEmptyState(
                        stringResource(R.string.proposal_list_empty_title),
                        stringResource(R.string.proposal_list_empty_message),
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small),
                    ) {
                        items(state.value.content, key = { it.id }) { item ->
                            ProposalCard(item) {
                                selectedProposalId = item.id
                                viewModel.loadProposal(item.id)
                            }
                        }
                        if (state.value.page.hasNext) {
                            item(key = "proposal-pagination") {
                                PaginationFooter(
                                    loading = loadingMore,
                                    error = paginationError,
                                    onLoadMore = viewModel::loadNextPage,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedProposalId != null) {
        when (val state = detailState) {
            is UiState.Success -> if (state.value.id == selectedProposalId) {
                ProposalDetailDialog(
                    item = state.value,
                    onDismiss = { selectedProposalId = null },
                    onWithdraw = {
                        viewModel.clearWithdrawState()
                        proposalToWithdraw = state.value
                        selectedProposalId = null
                    },
                )
            }
            is UiState.Error -> AlertDialog(
                onDismissRequest = { selectedProposalId = null },
                title = { Text(stringResource(R.string.proposal_detail_unavailable)) },
                text = { Text(contributionErrorMessage(state.error)) },
                confirmButton = {
                    TextButton(onClick = { selectedProposalId = null }) {
                        Text(stringResource(R.string.contributions_close))
                    }
                },
            )
            else -> AlertDialog(
                onDismissRequest = { selectedProposalId = null },
                title = { Text(stringResource(R.string.proposal_detail_unavailable)) },
                text = { Text(stringResource(R.string.proposal_detail_loading)) },
                confirmButton = {
                    TextButton(onClick = { selectedProposalId = null }) {
                        Text(stringResource(R.string.contributions_close))
                    }
                },
            )
        }
    }

    proposalToWithdraw?.let { item ->
        val withdrawalLoading = withdrawState is UiState.Loading
        AlertDialog(
            onDismissRequest = {
                if (!withdrawalLoading) {
                    proposalToWithdraw = null
                    viewModel.clearWithdrawState()
                }
            },
            title = { Text(stringResource(R.string.proposal_withdraw_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
                    Text(stringResource(R.string.proposal_withdraw_message))
                    if (withdrawalLoading) Text(stringResource(R.string.proposal_withdraw_loading))
                    if (withdrawState is UiState.Error) {
                        Text(
                            contributionErrorMessage((withdrawState as UiState.Error).error),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(enabled = !withdrawalLoading, onClick = {
                    proposalToWithdraw = null
                    viewModel.clearWithdrawState()
                }) {
                    Text(stringResource(R.string.proposal_withdraw_cancel))
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !withdrawalLoading,
                    onClick = { viewModel.withdrawProposal(item.id) },
                ) { Text(stringResource(R.string.proposal_withdraw_confirm)) }
            },
        )
    }
}

@Composable
private fun ProposalCard(item: ProposalResponseDto, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), colors = CardDefaults.cardColors()) {
        Column(Modifier.padding(SOSSpacing.Default), verticalArrangement = Arrangement.spacedBy(SOSSpacing.XSmall)) {
            Text(
                stringResource(R.string.proposal_list_item_title, item.operation.label(), item.moderationStatus.label()),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(stringResource(R.string.proposal_detail_submitted, item.submittedAt), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ProposalDetailDialog(
    item: ProposalResponseDto,
    onDismiss: () -> Unit,
    onWithdraw: () -> Unit,
) {
    val canWithdraw = item.moderationStatus == ProposalStatusDto.SUBMITTED ||
        item.moderationStatus == ProposalStatusDto.IN_REVIEW
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.proposal_detail_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
                Text(stringResource(R.string.proposal_detail_status, item.moderationStatus.label()))
                Text(stringResource(R.string.proposal_detail_operation, item.operation.label()))
                item.targetResourceId?.let {
                    Text(stringResource(R.string.proposal_detail_resource, bidiIsolate(it)))
                }
                item.baseResourceVersion?.let {
                    Text(stringResource(R.string.proposal_detail_base_version, it))
                }
                Text(
                    stringResource(R.string.proposal_detail_data, item.proposedData),
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                )
                item.reviewNote?.let { Text(stringResource(R.string.proposal_detail_review_note, it)) }
                Text(stringResource(R.string.proposal_detail_submitted, item.submittedAt))
                item.reviewedAt?.let { Text(stringResource(R.string.proposal_detail_reviewed, it)) }
            }
        },
        confirmButton = {
            Row {
                if (canWithdraw) {
                    TextButton(onClick = onWithdraw) { Text(stringResource(R.string.proposal_withdraw_action)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.contributions_close)) }
            }
        },
    )
}

@Composable
internal fun PaginationFooter(
    loading: Boolean,
    error: com.supmti.sos_application.core.network.NetworkError?,
    onLoadMore: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(SOSSpacing.Default),
        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small),
    ) {
        if (loading) Text(stringResource(R.string.contributions_page_loading))
        error?.let { Text(contributionErrorMessage(it), color = MaterialTheme.colorScheme.error) }
        if (!loading) {
            SOSSecondaryButton(
                text = stringResource(if (error == null) R.string.contributions_page_load_more else R.string.contributions_error_retry),
                onClick = onLoadMore,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

internal fun bidiIsolate(value: String) = "\u2068$value\u2069"

@Composable
internal fun ProposalStatusDto.label(): String = when (this) {
    ProposalStatusDto.SUBMITTED -> stringResource(R.string.proposal_status_submitted)
    ProposalStatusDto.IN_REVIEW -> stringResource(R.string.proposal_status_in_review)
    ProposalStatusDto.ACCEPTED -> stringResource(R.string.proposal_status_accepted)
    ProposalStatusDto.REJECTED -> stringResource(R.string.proposal_status_rejected)
    ProposalStatusDto.WITHDRAWN -> stringResource(R.string.proposal_status_withdrawn)
}

private val proposalSortOptions = listOf(
    "submittedAt,desc" to R.string.contributions_sort_newest,
    "submittedAt,asc" to R.string.contributions_sort_oldest,
    "updatedAt,desc" to R.string.contributions_sort_updated_newest,
    "updatedAt,asc" to R.string.contributions_sort_updated_oldest,
)
