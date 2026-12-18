package com.supmti.sos_application.features.contributions.ui

import com.google.gson.JsonParser
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.supmti.sos_application.R
import com.supmti.sos_application.core.network.NetworkError
import com.supmti.sos_application.core.network.UiState
import com.supmti.sos_application.core.ui.components.SOSPrimaryButton
import com.supmti.sos_application.core.ui.components.SOSSecondaryButton
import com.supmti.sos_application.core.ui.components.SOSTopBar
import com.supmti.sos_application.core.ui.theme.SOSSpacing
import com.supmti.sos_application.features.contributions.ProposalViewModel
import com.supmti.sos_application.features.contributions.data.ProposalCreateRequestDto
import com.supmti.sos_application.features.contributions.data.ProposalOperationDto
import com.supmti.sos_application.features.contributions.data.ProposalResponseDto

@Composable
internal fun ProposalFormScreen(
    viewModel: ProposalViewModel,
    modifier: Modifier = Modifier,
    onSubmitted: (ProposalResponseDto) -> Unit = {},
    onBack: (() -> Unit)? = null,
) {
    var operation by remember { mutableStateOf(ProposalOperationDto.CREATE) }
    var targetId by remember { mutableStateOf("") }
    var baseVersion by remember { mutableStateOf("") }
    var jsonText by remember { mutableStateOf("{}") }
    var validationMessage by remember { mutableStateOf<String?>(null) }
    val createState by viewModel.createState.collectAsState()
    val busy = createState is UiState.Loading
    val invalidJsonMessage = stringResource(R.string.proposal_validation_json)
    val invalidTargetMessage = stringResource(R.string.proposal_validation_uuid)
    val invalidVersionMessage = stringResource(R.string.proposal_validation_version)
    val currentOnSubmitted by rememberUpdatedState(onSubmitted)
    LaunchedEffect(viewModel) {
        viewModel.submissionEvents.collect { event ->
            if (viewModel.isCurrentSession(event.sessionGeneration)) {
                currentOnSubmitted(event.response)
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
        SOSTopBar(stringResource(R.string.proposal_form_title), onBack = onBack)
        Text(stringResource(R.string.proposal_operation_title), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
            ProposalOperationDto.entries.forEach { value ->
                if (operation == value) SOSPrimaryButton(value.label(), { operation = value })
                else SOSSecondaryButton(value.label(), { operation = value })
            }
        }
        if (operation == ProposalOperationDto.UPDATE) {
            OutlinedTextField(
                value = targetId,
                onValueChange = { targetId = it; validationMessage = null },
                label = { Text(stringResource(R.string.proposal_target_id)) },
                supportingText = { Text(stringResource(R.string.proposal_target_picker_pending)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
            )
            OutlinedTextField(
                value = baseVersion,
                onValueChange = { baseVersion = it.filter(Char::isDigit); validationMessage = null },
                label = { Text(stringResource(R.string.proposal_base_version)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
            )
        }
        OutlinedTextField(
            value = jsonText,
            onValueChange = { jsonText = it; validationMessage = null },
            label = { Text(stringResource(R.string.proposal_data_label)) },
            supportingText = {
                Text(stringResource(R.string.proposal_data_help))
            },
            modifier = Modifier.fillMaxWidth(),
            minLines = 5,
            textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
        )
        Text(
            stringResource(R.string.proposal_schema_note),
            style = MaterialTheme.typography.bodySmall,
        )
        validationMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        when (val state = createState) {
            is UiState.Error -> Text(contributionErrorMessage(state.error), color = MaterialTheme.colorScheme.error)
            is UiState.Success -> {
                Text(stringResource(R.string.proposal_submit_success, state.value.id, state.value.moderationStatus.label()))
            }
            UiState.Loading -> Text(stringResource(R.string.proposal_submit_loading))
            null -> Unit
        }
        SOSPrimaryButton(
            text = if (busy) stringResource(R.string.proposal_submit_loading) else stringResource(R.string.proposal_submit),
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val parsed = runCatching { JsonParser.parseString(jsonText) }.getOrNull()
                val objectData = parsed?.takeIf { it.isJsonObject }?.asJsonObject
                val version = if (operation == ProposalOperationDto.UPDATE) baseVersion.toIntOrNull() else null
                validationMessage = when {
                    objectData == null -> invalidJsonMessage
                    operation == ProposalOperationDto.UPDATE && !UUID_PATTERN.matches(targetId.trim()) ->
                        invalidTargetMessage
                    operation == ProposalOperationDto.UPDATE && (version == null || version <= 0) ->
                        invalidVersionMessage
                    else -> null
                }
                if (validationMessage == null && objectData != null) {
                    viewModel.createProposal(
                        ProposalCreateRequestDto(
                            operation = operation,
                            targetResourceId = targetId.trim().takeIf { operation == ProposalOperationDto.UPDATE },
                            baseResourceVersion = version,
                            proposedData = objectData,
                        ),
                    )
                }
            },
        )
    }
}

@Composable
internal fun contributionErrorMessage(error: NetworkError): String = when (error) {
    NetworkError.NoConnection -> stringResource(R.string.contributions_error_offline)
    NetworkError.ServerUnavailable -> stringResource(R.string.contributions_error_server)
    NetworkError.SessionExpired -> stringResource(R.string.contributions_error_session)
    NetworkError.AccessForbidden -> stringResource(R.string.contributions_error_forbidden)
    NetworkError.InvalidCredentials -> stringResource(R.string.contributions_error_credentials)
    is NetworkError.Validation -> error.message.ifBlank { stringResource(R.string.contributions_error_validation) }
    is NetworkError.Http -> error.message.ifBlank { stringResource(R.string.contributions_error_http, error.status) }
    is NetworkError.Unknown -> error.message.ifBlank { stringResource(R.string.contributions_error_unknown) }
}

@Composable
internal fun ProposalOperationDto.label(): String = when (this) {
    ProposalOperationDto.CREATE -> stringResource(R.string.proposal_operation_create)
    ProposalOperationDto.UPDATE -> stringResource(R.string.proposal_operation_update)
}

internal val UUID_PATTERN = Regex("(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")
