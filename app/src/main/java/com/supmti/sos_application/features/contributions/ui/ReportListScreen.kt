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
import androidx.compose.ui.unit.dp
import com.supmti.sos_application.R
import com.supmti.sos_application.core.network.UiState
import com.supmti.sos_application.core.ui.components.SOSEmptyState
import com.supmti.sos_application.core.ui.components.SOSFilterChip
import com.supmti.sos_application.core.ui.components.SOSLoadingState
import com.supmti.sos_application.core.ui.components.SOSSecondaryButton
import com.supmti.sos_application.core.ui.components.SOSTopBar
import com.supmti.sos_application.core.ui.theme.SOSSpacing
import com.supmti.sos_application.features.contributions.ReportViewModel
import com.supmti.sos_application.features.contributions.data.ReportStatusDto
import com.supmti.sos_application.features.contributions.data.ReportViewDto

@Composable
internal fun ReportListScreen(
    viewModel: ReportViewModel,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onCreateReport: () -> Unit = {},
) {
    val reportsState by viewModel.reportsState.collectAsState()
    val detailState by viewModel.reportState.collectAsState()
    val selectedFilter by viewModel.statusFilter.collectAsState()
    val selectedSort by viewModel.sort.collectAsState()
    val loadingMore by viewModel.isLoadingMore.collectAsState()
    val paginationError by viewModel.paginationError.collectAsState()
    var selectedReportId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(viewModel) { viewModel.loadReports() }

    Column(
        modifier = modifier.fillMaxSize().statusBarsPadding()
            .padding(horizontal = SOSSpacing.ScreenHorizontal, vertical = SOSSpacing.Small),
        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small),
    ) {
        SOSTopBar(stringResource(R.string.report_list_title), onBack = onBack, actions = {
            TextButton(onClick = onCreateReport) { Text(stringResource(R.string.report_list_new)) }
            TextButton(onClick = viewModel::refreshReports) { Text(stringResource(R.string.report_list_refresh)) }
        })
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Small),
        ) {
            SOSFilterChip(
                stringResource(R.string.contributions_filter_all_reports),
                selectedFilter == null,
                onClick = { viewModel.filterReports(null) },
            )
            ReportStatusDto.entries.forEach { status ->
                SOSFilterChip(status.label(), selectedFilter == status, onClick = { viewModel.filterReports(status) })
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Small),
        ) {
            Text(stringResource(R.string.contributions_sort_title), modifier = Modifier.padding(vertical = 8.dp))
            reportSortOptions.forEach { (sort, labelId) ->
                SOSFilterChip(stringResource(labelId), selectedSort == sort, onClick = { viewModel.sortReports(sort) })
            }
        }

        when (val state = reportsState) {
            null, UiState.Loading -> SOSLoadingState(
                stringResource(R.string.report_list_loading),
                Modifier.fillMaxWidth(),
            )
            is UiState.Error -> Column(verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
                Text(contributionErrorMessage(state.error), color = MaterialTheme.colorScheme.error)
                SOSSecondaryButton(stringResource(R.string.contributions_error_retry), viewModel::refreshReports)
            }
            is UiState.Success -> {
                if (state.value.content.isEmpty()) {
                    SOSEmptyState(
                        stringResource(R.string.report_list_empty_title),
                        stringResource(R.string.report_list_empty_message),
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small),
                    ) {
                        items(state.value.content, key = { it.id }) { item ->
                            ReportCard(item) {
                                selectedReportId = item.id
                                viewModel.loadReport(item.id)
                            }
                        }
                        if (state.value.page.hasNext) {
                            item(key = "report-pagination") {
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

    if (selectedReportId != null) {
        when (val state = detailState) {
            is UiState.Success -> if (state.value.id == selectedReportId) {
                ReportDetailDialog(state.value) { selectedReportId = null }
            }
            is UiState.Error -> AlertDialog(
                onDismissRequest = { selectedReportId = null },
                title = { Text(stringResource(R.string.report_detail_unavailable)) },
                text = { Text(contributionErrorMessage(state.error)) },
                confirmButton = {
                    TextButton(onClick = { selectedReportId = null }) {
                        Text(stringResource(R.string.contributions_close))
                    }
                },
            )
            else -> AlertDialog(
                onDismissRequest = { selectedReportId = null },
                title = { Text(stringResource(R.string.report_detail_unavailable)) },
                text = { Text(stringResource(R.string.report_detail_loading)) },
                confirmButton = {
                    TextButton(onClick = { selectedReportId = null }) {
                        Text(stringResource(R.string.contributions_close))
                    }
                },
            )
        }
    }
}

@Composable
private fun ReportCard(item: ReportViewDto, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), colors = CardDefaults.cardColors()) {
        Column(Modifier.padding(SOSSpacing.Default), verticalArrangement = Arrangement.spacedBy(SOSSpacing.XSmall)) {
            Text(
                stringResource(R.string.report_list_item_title, item.reportType.label(), item.status.label()),
                style = MaterialTheme.typography.titleMedium,
            )
            val target = item.resourceId?.let { stringResource(R.string.report_detail_resource, bidiIsolate(it)) }
                ?: item.emergencyContactId?.let { stringResource(R.string.report_detail_contact, bidiIsolate(it)) }.orEmpty()
            Text(target, style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.report_detail_created, item.createdAt), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ReportDetailDialog(item: ReportViewDto, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.report_detail_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
                Text(stringResource(R.string.report_detail_status, item.status.label()))
                Text(stringResource(R.string.report_detail_type, item.reportType.label()))
                item.resourceId?.let {
                    Text(stringResource(R.string.report_detail_resource, bidiIsolate(it)))
                }
                item.emergencyContactId?.let {
                    Text(stringResource(R.string.report_detail_contact, bidiIsolate(it)))
                }
                item.description?.let { Text(stringResource(R.string.report_detail_description, it)) }
                item.resolutionNote?.let { Text(stringResource(R.string.report_detail_resolution_note, it)) }
                Text(stringResource(R.string.report_detail_created, item.createdAt))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.contributions_close)) }
        },
    )
}

@Composable
internal fun ReportStatusDto.label(): String = when (this) {
    ReportStatusDto.OPEN -> stringResource(R.string.report_status_open)
    ReportStatusDto.IN_REVIEW -> stringResource(R.string.report_status_in_review)
    ReportStatusDto.RESOLVED -> stringResource(R.string.report_status_resolved)
    ReportStatusDto.DISMISSED -> stringResource(R.string.report_status_dismissed)
}

private val reportSortOptions = listOf(
    "createdAt,desc" to R.string.contributions_sort_newest,
    "createdAt,asc" to R.string.contributions_sort_oldest,
    "updatedAt,desc" to R.string.contributions_sort_updated_newest,
    "updatedAt,asc" to R.string.contributions_sort_updated_oldest,
)
