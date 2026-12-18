package com.supmti.sos_application.features.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.supmti.sos_application.R
import com.supmti.sos_application.core.Language
import com.supmti.sos_application.core.ui.components.SOSTopBar
import com.supmti.sos_application.core.ui.theme.*
import com.supmti.sos_application.features.profile.LogoutButton

@Composable
internal fun SettingsScreen(
    languages: LanguageViewModel, authenticated: Boolean, onBack: () -> Unit, onProfile: () -> Unit,
    onPassword: () -> Unit, onDelete: () -> Unit, onLogout: () -> Unit,
) {
    val current by languages.language.collectAsState()
    val sync by languages.sync.collectAsState()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = SOSSpacing.ScreenHorizontal, vertical = SOSSpacing.Small),
        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Default),
        horizontalAlignment = Alignment.CenterHorizontally) {
        SOSTopBar(stringResource(R.string.settings), onBack = onBack)
        Section(R.string.app_language)
        Surface(color = SOSColors.LightBlue.copy(alpha = .42f), shape = MaterialTheme.shapes.large) {
            Column(Modifier.selectableGroup()) {
                Language.entries.forEach { option ->
                    val selected = option == current
                    Row(Modifier.fillMaxWidth().selectable(selected, enabled = sync != Sync.Pending,
                        role = Role.RadioButton, onClick = { languages.select(option) })
                        .heightIn(min = 56.dp).padding(horizontal = SOSSpacing.Default),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Medium)) {
                        RadioButton(selected, null)
                        Text(stringResource(if (option == Language.Arabic) R.string.arabic else R.string.french))
                    }
                }
            }
        }
        when (sync) {
            Sync.Pending -> LinearProgressIndicator(Modifier.fillMaxWidth())
            Sync.Failed -> {
                Text(stringResource(R.string.sync_failed), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { languages.select(current) }) { Text(stringResource(R.string.profile_retry)) }
            }
            Sync.Saved -> Text(stringResource(R.string.sync_saved), color = SOSColors.Success)
            Sync.Idle -> Unit
        }
        Section(R.string.my_account)
        if (authenticated) {
            Setting(Icons.Outlined.AccountCircle, R.string.profile_title, onProfile)
            Setting(Icons.Outlined.Lock, R.string.change_password, onPassword)
            Setting(Icons.Outlined.DeleteOutline, R.string.delete_account, onDelete, true)
            LogoutButton(onLogout)
        } else {
            Setting(Icons.Outlined.AccountCircle, R.string.auth_login, onProfile)
        }
    }
}

@Composable
private fun Section(title: Int) {
    Text(stringResource(title), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium,
        color = SOSColors.Primary)
}

@Composable
private fun Setting(icon: ImageVector, title: Int, onClick: () -> Unit, danger: Boolean = false) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = SOSColors.Background,
        contentColor = if (danger) MaterialTheme.colorScheme.error else SOSColors.TextPrimary) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = SOSSpacing.Small),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Medium)) {
            Icon(icon, null)
            Text(stringResource(title), Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null)
        }
    }
    HorizontalDivider(color = SOSColors.Border)
}
