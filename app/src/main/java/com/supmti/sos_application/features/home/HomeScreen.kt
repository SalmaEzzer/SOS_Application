package com.supmti.sos_application.features.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.supmti.sos_application.R
import com.supmti.sos_application.core.network.UiState
import com.supmti.sos_application.core.ui.components.SOSCategoryCard
import com.supmti.sos_application.core.ui.components.SOSCitySelector
import com.supmti.sos_application.core.ui.components.SOSSecondaryButton
import com.supmti.sos_application.core.ui.components.SOSEmergencyButton
import com.supmti.sos_application.core.ui.components.SOSEmptyState
import com.supmti.sos_application.core.ui.components.SOSErrorState
import com.supmti.sos_application.core.ui.components.SOSIconButton
import com.supmti.sos_application.core.ui.components.SOSLoadingState
import com.supmti.sos_application.core.ui.components.SOSSearchBar
import com.supmti.sos_application.core.ui.components.SOSSectionHeader
import com.supmti.sos_application.core.ui.components.SOSStatusBadge
import com.supmti.sos_application.core.ui.components.SOSVerifiedBadge
import com.supmti.sos_application.core.ui.theme.SOSColors
import com.supmti.sos_application.core.ui.theme.SOSDimensions
import com.supmti.sos_application.core.ui.theme.SOSSpacing
import com.supmti.sos_application.features.resources.ResourceViewModel

@Composable
fun HomeScreen(
    onSettings: () -> Unit,
    onOpenProfile: () -> Unit,
    onSearch: () -> Unit,
    onEmergency: () -> Unit,
    viewModel: ResourceViewModel,
    onResourceClick: (String) -> Unit,
    onOpenComponents: (() -> Unit)?,
    onOpenNetworkDebug: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onPropose: (() -> Unit)? = null,

) {
    var query by remember { mutableStateOf("") }
    val categoriesState by viewModel.categoriesState.collectAsState()
    val resourcesState by viewModel.resourcesState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadHomeData()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SOSSpacing.ScreenHorizontal, vertical = SOSSpacing.Small),
        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Default),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(SOSSpacing.Default),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Surface(color = SOSColors.Primary, shape = CircleShape, modifier = Modifier.size(42.dp)) {
                    Icon(Icons.Outlined.MonitorHeart, contentDescription = stringResource(R.string.sos_title), tint = Color.White, modifier = Modifier.padding(10.dp))
                }
                Text(stringResource(R.string.sos_title), modifier = Modifier.padding(start = SOSSpacing.Small).weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                SOSIconButton(onSettings, Icons.Outlined.Settings, stringResource(R.string.settings))
                SOSIconButton(onOpenProfile, Icons.Outlined.Person, stringResource(R.string.profile_title))
                if (onOpenComponents != null) {
                    SOSIconButton(onOpenComponents, Icons.Outlined.Widgets, stringResource(R.string.gallery))
                }
                if (onOpenNetworkDebug != null) {
                    SOSIconButton(onOpenNetworkDebug, Icons.Outlined.Cloud, stringResource(R.string.debug_access))
                }
            }

            com.supmti.sos_application.features.resources.AreaFilter(viewModel) { viewModel.searchResources(feeStatus = null, verified = null) }
            Column(verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
                Text(stringResource(R.string.welcome), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.welcome_text), style = MaterialTheme.typography.bodyLarge, color = SOSColors.TextSecondary)
            }
            SOSSearchBar(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.home_search),
                onFilterClick = { viewModel.pendingQuery = query; onSearch() },
            )

            Surface(
                color = SOSColors.LightRed,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, Color(0xFFFFC7C9)),
            ) {
                Column(Modifier.padding(SOSSpacing.Default), verticalArrangement = Arrangement.spacedBy(SOSSpacing.Medium)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Medium)) {
                        Icon(Icons.Outlined.PhoneInTalk, contentDescription = null, tint = SOSColors.Emergency, modifier = Modifier.size(28.dp))
                        Column {
                            Text(stringResource(R.string.urgent_question), fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.urgent_text), color = SOSColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    SOSEmergencyButton(
                        text = stringResource(R.string.urgent_action),
                        onClick = onEmergency,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            SOSSectionHeader(stringResource(R.string.explore))
            when (val catState = categoriesState) {
                is UiState.Loading -> SOSLoadingState(message = stringResource(R.string.loading_categories))
                is UiState.Error -> SOSErrorState(message = stringResource(R.string.error_loading), onRetry = { viewModel.loadCategories() })
                is UiState.Success -> {
                    val list = catState.value
                    if (list.isEmpty()) {
                        SOSEmptyState(title = stringResource(R.string.no_categories), message = "", icon = Icons.Outlined.Category)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
                            list.chunked(2).forEach { rowCategories ->
                                Row(horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
                                    rowCategories.forEach { category ->
                                        SOSCategoryCard(
                                            title = category.name,
                                            icon = Icons.Outlined.MedicalServices,
                                            onClick = {
                                                viewModel.pendingCategory = category.id
                                                onSearch()
                                            },
                                            modifier = Modifier.weight(1f),
                                            containerColor = SOSColors.LightBlue,
                                            iconTint = SOSColors.Primary,
                                        )
                                    }
                                    if (rowCategories.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            onPropose?.let {
                SOSSecondaryButton(stringResource(R.string.proposal_form_title), it, Modifier.fillMaxWidth())
            }
            SOSSectionHeader(stringResource(R.string.nearby), actionLabel = stringResource(R.string.search_action), onAction = onSearch)
            when (val resState = resourcesState) {
                is UiState.Loading -> SOSLoadingState(message = stringResource(R.string.loading_resources))
                is UiState.Error -> SOSErrorState(message = stringResource(R.string.error_loading), onRetry = { viewModel.searchResources() })
                is UiState.Success -> {
                    val list = resState.value
                    if (list.isEmpty()) {
                        SOSEmptyState(title = stringResource(R.string.no_resources), message = "", icon = Icons.Outlined.Info)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
                            list.forEach { resource ->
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
            Spacer(Modifier.size(SOSSpacing.Medium))
        }
    }
}
