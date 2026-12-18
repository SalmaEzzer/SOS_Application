package com.supmti.sos_application.features.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.supmti.sos_application.R
import com.supmti.sos_application.core.network.UiState
import com.supmti.sos_application.core.ui.components.SOSEmptyState
import com.supmti.sos_application.core.ui.components.SOSErrorState
import com.supmti.sos_application.core.ui.components.SOSFilterChip
import com.supmti.sos_application.core.ui.components.SOSLoadingState
import com.supmti.sos_application.core.ui.components.SOSSearchBar
import com.supmti.sos_application.core.ui.components.SOSSectionHeader
import com.supmti.sos_application.core.ui.components.SOSStatusBadge
import com.supmti.sos_application.core.ui.components.SOSTopBar
import com.supmti.sos_application.core.ui.components.SOSVerifiedBadge
import com.supmti.sos_application.core.ui.theme.SOSColors
import com.supmti.sos_application.core.ui.theme.SOSDimensions
import com.supmti.sos_application.core.ui.theme.SOSSpacing
import com.supmti.sos_application.features.resources.ResourceViewModel

@Composable
fun SearchScreen(
    viewModel: ResourceViewModel,
    onResourceClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(viewModel.pendingQuery) }
    val resourcesState by viewModel.resourcesState.collectAsState()
    val categoriesState by viewModel.categoriesState.collectAsState()
    var selectedCategory by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(viewModel.pendingCategory) }

    LaunchedEffect(Unit) {
        viewModel.pendingCategory = null
        viewModel.pendingQuery = ""
        viewModel.loadCategories()
        viewModel.searchResources(q = query, categoryId = selectedCategory)
    }

    Column(
        modifier = modifier.fillMaxSize().statusBarsPadding().padding(horizontal = SOSSpacing.ScreenHorizontal, vertical = SOSSpacing.Small),
        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Default),
    ) {
        SOSTopBar(stringResource(R.string.find_help))
        SOSSearchBar(
            value = query,
            onValueChange = {
                query = it
                viewModel.searchResources(q = it, categoryId = selectedCategory)
            },
            placeholder = stringResource(R.string.search_prompt),
            onFilterClick = {
                viewModel.searchResources(q = query, categoryId = selectedCategory)
            }
        )

        when (val catState = categoriesState) {
            is UiState.Success -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
                    SOSFilterChip(
                        label = stringResource(R.string.all_filters),
                        selected = selectedCategory == null,
                        onClick = {
                            selectedCategory = null
                            viewModel.searchResources(q = query, categoryId = null)
                        }
                    )
                    catState.value.take(3).forEach { cat ->
                        SOSFilterChip(
                            label = cat.name,
                            selected = selectedCategory == cat.id,
                            onClick = {
                                selectedCategory = cat.id
                                viewModel.searchResources(q = query, categoryId = cat.id)
                            }
                        )
                    }
                }
            }
            else -> {}
        }

        SOSSectionHeader(stringResource(R.string.results))
        when (val resState = resourcesState) {
            is UiState.Loading -> SOSLoadingState(message = stringResource(R.string.loading_resources))
            is UiState.Error -> SOSErrorState(message = stringResource(R.string.error_search), onRetry = { viewModel.searchResources(q = query, categoryId = selectedCategory) })
            is UiState.Success -> {
                val list = resState.value
                if (list.isEmpty()) {
                    SOSEmptyState(
                        title = stringResource(R.string.no_results_title),
                        message = stringResource(R.string.no_results_message),
                        icon = Icons.Outlined.Search,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small)
                    ) {
                        items(list) { resource ->
                            ElevatedButton(
                                onClick = { onResourceClick(resource.id) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.elevatedButtonColors(containerColor = SOSColors.White),
                                shape = RoundedCornerShape(SOSDimensions.CardRadius),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(SOSSpacing.Default), verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
                                    Text(resource.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = SOSColors.TextPrimary)
                                    if (!resource.description.isNullOrBlank()) {
                                        Text(resource.description, style = MaterialTheme.typography.bodyMedium, color = SOSColors.TextSecondary, maxLines = 2)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
                                        SOSStatusBadge(text = resource.publicationStatus)
                                        SOSVerifiedBadge(verified = resource.verificationStatus == "VERIFIED")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
