package com.supmti.sos_application.features.resources

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.supmti.sos_application.R
import com.supmti.sos_application.core.network.UiState
import com.supmti.sos_application.core.ui.components.*
import com.supmti.sos_application.core.ui.theme.SOSColors
import com.supmti.sos_application.core.ui.theme.SOSSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourceDetailScreen(
    resourceId: String,
    viewModel: ResourceViewModel,
    onBack: () -> Unit,
    report: () -> Unit = {},
    login: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val state by viewModel.detailState.collectAsState()

    LaunchedEffect(resourceId) {
        viewModel.loadResourceDetail(resourceId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.resource_detail_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SOSColors.White)
            )
        },
        containerColor = SOSColors.Background,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (val currentState = state) {
                is UiState.Loading -> {
                    SOSLoadingState(message = stringResource(R.string.loading_details), modifier = Modifier.align(Alignment.Center))
                }
                is UiState.Error -> {
                    SOSErrorState(message = stringResource(R.string.error_connection), onRetry = { viewModel.loadResourceDetail(resourceId) }, modifier = Modifier.align(Alignment.Center))
                }
                is UiState.Success -> {
                    val detail = currentState.value
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(SOSSpacing.ScreenHorizontal),
                        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Default)
                    ) {
                        com.supmti.sos_application.features.favorites.FavoriteActions(detail.id, report, login)
                        Text(detail.name, style = MaterialTheme.typography.headlineSmall)
                        if (!detail.description.isNullOrBlank()) {
                            Text(detail.description, style = MaterialTheme.typography.bodyLarge, color = SOSColors.TextSecondary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
                            SOSStatusBadge(text = detail.publicationStatus)
                            SOSVerifiedBadge(verified = detail.verificationStatus == "VERIFIED")
                        }
                        HorizontalDivider()
                        Text(stringResource(R.string.localization), style = MaterialTheme.typography.titleMedium)
                        Text(listOfNotNull(detail.city?.name, detail.region?.name).joinToString(", "))
                        if (!detail.addressText.isNullOrBlank()) {
                            Text(stringResource(R.string.address_label, detail.addressText))
                        }
                        HorizontalDivider()
                        Text(stringResource(R.string.contacts), style = MaterialTheme.typography.titleMedium)
                        if (detail.contacts.isEmpty()) {
                            Text(stringResource(R.string.no_contacts), color = SOSColors.TextSecondary)
                        } else {
                            detail.contacts.forEach { contact ->
                                Surface(color = SOSColors.LightBlue, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(SOSSpacing.Medium)) {
                                        Text("${contact.type} : ${contact.value}", style = MaterialTheme.typography.bodyLarge)
                                        if (!contact.label.isNullOrBlank()) {
                                            Text(contact.label, style = MaterialTheme.typography.bodySmall, color = SOSColors.TextSecondary)
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider()
                        Text(stringResource(R.string.opening_hours), style = MaterialTheme.typography.titleMedium)
                        if (detail.openingHours.isEmpty()) {
                            Text(stringResource(R.string.no_hours), color = SOSColors.TextSecondary)
                        } else {
                            detail.openingHours.forEach { hours ->
                                Text(stringResource(R.string.day_format, hours.dayOfWeek, hours.opensAt, hours.closesAt))
                            }
                        }
                        Spacer(Modifier.height(SOSSpacing.Large))
                    }
                }
            }
        }
    }
}
