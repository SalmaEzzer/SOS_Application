package com.supmti.sos_application.features.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.supmti.sos_application.R
import com.supmti.sos_application.core.network.ApiClient
import com.supmti.sos_application.core.network.UserProfileDto
import com.supmti.sos_application.core.ui.components.*
import com.supmti.sos_application.core.ui.theme.*
import java.util.Locale

@Composable
internal fun ProfileScreen(
    client: ApiClient, onBack: () -> Unit, onLogout: () -> Unit, onSettings: () -> Unit,
    onProposals: () -> Unit, onReports: () -> Unit,
) {
    val generation by client.sessionManager.generations.collectAsState()
    if (generation != client.sessionManager.generation()) return
    key(generation) {
        val model = viewModel(key = "profile-$generation") { ProfileViewModel(client, generation) }
        val state by model.state.collectAsState()
        val profile = state.profile
        val back = { if (state.editing) model.edit(false) else onBack() }
        BackHandler(enabled = state.editing, onBack = back)
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = SOSSpacing.ScreenHorizontal, vertical = SOSSpacing.Small),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(SOSSpacing.Default),
        ) {
            SOSTopBar(stringResource(if (state.editing) R.string.profile_edit_title else R.string.profile_title),
                onBack = back) {
                if (!state.editing) SOSIconButton(onSettings, Icons.Outlined.Settings, stringResource(R.string.settings))
            }
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (profile != null && state.editing) {
                EditProfileScreen(profile, state, model::save, back)
            } else {
                if (profile != null) {
                    ProfileDetails(profile)
                    if (state.saved) {
                        Text(stringResource(R.string.profile_saved), color = SOSColors.Success,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    SOSPrimaryButton(stringResource(R.string.profile_edit), { model.edit(true) },
                        Modifier.fillMaxWidth(), icon = Icons.Outlined.Edit)
                }
                state.error?.let {
                    Text(stringResource(it), color = MaterialTheme.colorScheme.error)
                    SOSPrimaryButton(stringResource(R.string.profile_retry), model::load, Modifier.fillMaxWidth())
                }
                SOSSecondaryButton(stringResource(R.string.proposal_list_title), onProposals, Modifier.fillMaxWidth())
                SOSSecondaryButton(stringResource(R.string.report_list_title), onReports, Modifier.fillMaxWidth())
                LogoutButton(onLogout)
            }
        }
    }
}

@Composable
private fun ProfileDetails(profile: UserProfileDto) {
    val name = profile.displayName?.trim()?.takeIf { it.isNotEmpty() }
    val initials = (name ?: profile.email.orEmpty()).split(Regex("\\s+"))
        .filter { it.isNotBlank() }.take(2).joinToString("") { it.take(it.offsetByCodePoints(0, 1)) }.uppercase()
    Box(Modifier.size(84.dp).background(SOSColors.LightBlue, CircleShape), contentAlignment = Alignment.Center) {
        if (initials.isEmpty()) Icon(Icons.Outlined.Person, null, tint = SOSColors.Primary)
        else Text(initials, style = MaterialTheme.typography.headlineMedium, color = SOSColors.Primary,
            fontWeight = FontWeight.Bold)
    }
    Text(name ?: stringResource(R.string.profile_missing), style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold)
    val date = profile.createdAt.substringBefore('T').split('-')
    if (date.size == 3) {
        Text(stringResource(R.string.profile_created, date.reversed().joinToString("/")),
            color = SOSColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
    }
    Surface(shape = MaterialTheme.shapes.large, color = SOSColors.LightBlue.copy(alpha = 0.4f)) {
        Column(Modifier.fillMaxWidth().padding(SOSSpacing.Default),
            verticalArrangement = Arrangement.spacedBy(SOSSpacing.Default)) {
            Detail(Icons.Outlined.Email, R.string.auth_email, profile.email)
            if (!profile.phone.isNullOrBlank()) Detail(Icons.Outlined.Phone, R.string.profile_phone, profile.phone)
            val language = Locale.forLanguageTag(profile.preferredLocale)
                .getDisplayLanguage(androidx.compose.ui.platform.LocalConfiguration.current.locales[0])
            Detail(Icons.Outlined.Language, R.string.profile_language, language.ifBlank { profile.preferredLocale })
        }
    }
}

@Composable
private fun Detail(icon: ImageVector, label: Int, value: String?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Medium)) {
        Icon(icon, null, tint = SOSColors.Primary)
        Column {
            Text(stringResource(label), color = SOSColors.TextSecondary, style = MaterialTheme.typography.labelLarge)
            val technical = label == R.string.auth_email || label == R.string.profile_phone
            Text(value?.takeIf { it.isNotBlank() } ?: stringResource(R.string.profile_missing),
                style = LocalTextStyle.current.copy(textDirection = if (technical) androidx.compose.ui.text.style.TextDirection.Ltr
                    else androidx.compose.ui.text.style.TextDirection.Content))
        }
    }
}

@Composable
internal fun EditProfileScreen(
    profile: UserProfileDto, state: ProfileState, save: (ProfileEdit) -> Unit, cancel: () -> Unit,
) {
    var edit by remember(profile) { mutableStateOf(ProfileEdit(profile.displayName.orEmpty(), profile.phone.orEmpty())) }
    val focus = LocalFocusManager.current
    val enabled = !state.loading && edit.valid && edit.changes(profile).size() > 0
    val submit = {
        if (enabled) {
            focus.clearFocus()
            save(edit)
        }
    }
    Detail(Icons.Outlined.Email, R.string.auth_email, profile.email)
    EditField(R.string.profile_name, edit.name, 120, state.loading, { edit = edit.copy(name = it) })
    EditField(R.string.profile_phone, edit.phone, 32, state.loading, { edit = edit.copy(phone = it) }, submit)
    // Keep the guidance below the input, away from the floating keyboard toolbar.
    Text(stringResource(R.string.profile_clear), Modifier.fillMaxWidth().padding(horizontal = SOSSpacing.Small),
        style = MaterialTheme.typography.bodyMedium)
    state.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
    SOSPrimaryButton(stringResource(R.string.profile_save), submit, Modifier.fillMaxWidth(), enabled = enabled)
    TextButton(onClick = cancel, enabled = !state.loading) { Text(stringResource(R.string.profile_cancel)) }
    Spacer(Modifier.height(SOSSpacing.XLarge))
}

@Composable
private fun EditField(
    label: Int, value: String, limit: Int, loading: Boolean, change: (String) -> Unit, done: (() -> Unit)? = null,
) {
    OutlinedTextField(value, change, modifier = Modifier.fillMaxWidth(), enabled = !loading, singleLine = true,
        label = { Text(stringResource(label)) }, isError = value.length > limit,
        supportingText = { Text(stringResource(R.string.profile_limit, limit)) },
        textStyle = LocalTextStyle.current.copy(textDirection = if (done != null) androidx.compose.ui.text.style.TextDirection.Ltr
            else androidx.compose.ui.text.style.TextDirection.Content),
        keyboardOptions = if (done == null) KeyboardOptions(imeAction = ImeAction.Next)
            else KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { done?.invoke() }))
}

@Composable
internal fun LogoutButton(onLogout: () -> Unit) {
    var confirming by remember { mutableStateOf(false) }
    TextButton(onClick = { confirming = true }) {
        Icon(Icons.AutoMirrored.Outlined.Logout, null)
        Spacer(Modifier.width(SOSSpacing.Small))
        Text(stringResource(R.string.profile_logout))
    }
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text(stringResource(R.string.profile_confirm)) },
        text = { Text(stringResource(R.string.profile_confirm_body)) },
        confirmButton = {
            TextButton(onClick = { confirming = false; onLogout() }) { Text(stringResource(R.string.profile_logout)) }
        },
        dismissButton = {
            TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.profile_cancel)) }
        },
    )
}
