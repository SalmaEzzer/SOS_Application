package com.supmti.sos_application.features.contributions.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import com.supmti.sos_application.R
import com.supmti.sos_application.core.network.UiState
import com.supmti.sos_application.core.ui.components.SOSFilterChip
import com.supmti.sos_application.core.ui.components.SOSPrimaryButton
import com.supmti.sos_application.core.ui.components.SOSTopBar
import com.supmti.sos_application.core.ui.theme.SOSSpacing
import com.supmti.sos_application.features.contributions.ReportViewModel
import com.supmti.sos_application.features.contributions.data.ReportCreateRequestDto
import com.supmti.sos_application.features.contributions.data.ReportReceiptDto
import com.supmti.sos_application.features.contributions.data.ReportTargetDto
import com.supmti.sos_application.features.contributions.data.ReportTargetTypeDto
import com.supmti.sos_application.features.contributions.data.ReportTypeDto

@Composable
internal fun ReportFormScreen(
    viewModel: ReportViewModel,
    modifier: Modifier = Modifier,
    onSubmitted: (ReportReceiptDto) -> Unit = {},
    onBack: (() -> Unit)? = null,
    initialResourceId: String? = null,
    emergency: Boolean = false,
) {
    var targetType by remember { mutableStateOf(if (emergency) ReportTargetTypeDto.EMERGENCY_CONTACT else ReportTargetTypeDto.RESOURCE) }
    var targetId by remember(initialResourceId) { mutableStateOf(initialResourceId.orEmpty()) }
    var reportType by remember { mutableStateOf(ReportTypeDto.OTHER) }
    var description by remember { mutableStateOf("") }
    var validationMessage by remember { mutableStateOf<String?>(null) }
    val createState by viewModel.createState.collectAsState()
    val busy = createState is UiState.Loading
    val invalidTargetMessage = stringResource(R.string.report_validation_uuid)
    val invalidDescriptionMessage = stringResource(R.string.report_validation_description)
    val currentOnSubmitted by rememberUpdatedState(onSubmitted)
    LaunchedEffect(viewModel) {
        viewModel.submissionEvents.collect { event ->
            if (viewModel.isCurrentSession(event.sessionGeneration)) {
                currentOnSubmitted(event.receipt)
            }
        }
    }
    DisposableEffect(viewModel) {
        onDispose { viewModel.resetCreateState() }
    }

    Column(
        modifier = modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = SOSSpacing.ScreenHorizontal, vertical = SOSSpacing.Small),
        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Default),
    ) {
        SOSTopBar(stringResource(R.string.report_form_title), onBack = onBack)
        Text(stringResource(R.string.report_target_type_title), style = MaterialTheme.typography.titleMedium)
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
            ReportTargetTypeDto.entries.forEach { value ->
                SOSFilterChip(value.label(), targetType == value, { if (initialResourceId == null) targetType = value }, enabled = initialResourceId == null)
            }
        }
        OutlinedTextField(
            value = targetId,
            onValueChange = { targetId = it; validationMessage = null },
            label = { Text(stringResource(R.string.report_target_id)) },
            readOnly = initialResourceId != null,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
        )
        Text(stringResource(R.string.report_type_title), style = MaterialTheme.typography.titleMedium)
        ReportTypeDto.entries.forEach { value ->
            SOSFilterChip(value.label(), reportType == value, { reportType = value })
        }
        OutlinedTextField(
            value = description,
            onValueChange = { description = it.take(4000); validationMessage = null },
            label = { Text(stringResource(R.string.report_description_label)) },
            supportingText = { Text(stringResource(R.string.report_description_count, description.length)) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 4,
        )
        validationMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        when (val state = createState) {
            is UiState.Error -> Text(contributionErrorMessage(state.error), color = MaterialTheme.colorScheme.error)
            is UiState.Success -> {
                Text(stringResource(R.string.report_submit_success, state.value.id, state.value.status.label()))
            }
            UiState.Loading -> Text(stringResource(R.string.report_submit_loading))
            null -> Unit
        }
        SOSPrimaryButton(
            text = if (busy) stringResource(R.string.report_submit_loading) else stringResource(R.string.report_submit),
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                validationMessage = when {
                    !UUID_PATTERN.matches(targetId.trim()) -> invalidTargetMessage
                    description.length > 4000 -> invalidDescriptionMessage
                    else -> null
                }
                if (validationMessage == null) {
                    viewModel.createReport(
                        ReportCreateRequestDto(
                            target = ReportTargetDto(targetType, targetId.trim()),
                            reportType = reportType,
                            description = description.trim().takeIf(String::isNotEmpty),
                        ),
                    )
                }
            },
        )
    }
}

@Composable
internal fun ReportTargetTypeDto.label(): String = when (this) {
    ReportTargetTypeDto.RESOURCE -> stringResource(R.string.report_target_resource)
    ReportTargetTypeDto.EMERGENCY_CONTACT -> stringResource(R.string.report_target_emergency_contact)
}

@Composable
internal fun ReportTypeDto.label(): String = when (this) {
    ReportTypeDto.INCORRECT_INFORMATION -> stringResource(R.string.report_type_incorrect_information)
    ReportTypeDto.CLOSED -> stringResource(R.string.report_type_closed)
    ReportTypeDto.DUPLICATE -> stringResource(R.string.report_type_duplicate)
    ReportTypeDto.SAFETY_CONCERN -> stringResource(R.string.report_type_safety_concern)
    ReportTypeDto.OTHER -> stringResource(R.string.report_type_other)
}
