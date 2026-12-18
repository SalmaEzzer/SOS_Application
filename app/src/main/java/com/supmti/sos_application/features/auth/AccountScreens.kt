package com.supmti.sos_application.features.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.supmti.sos_application.R
import com.supmti.sos_application.core.network.ApiClient
import com.supmti.sos_application.core.ui.components.SOSPrimaryButton
import com.supmti.sos_application.core.ui.theme.*

@Composable
internal fun AccountAccess(client: ApiClient, expired: Boolean, onGuest: () -> Unit) {
    val model = viewModel { AccountViewModel(client.authRepository) }
    var registering by rememberSaveable { mutableStateOf(false) }
    val switch = {
        model.reset()
        registering = !registering
    }
    val state by model.state.collectAsState()
    BackHandler(enabled = registering) { if (!state.loading) switch() }
    if (registering) RegisterScreen(model, state, switch, onGuest)
    else LoginScreen(model, state, expired, switch, onGuest)
}

@Composable
internal fun LoginScreen(model: AccountViewModel, state: AccountState, expired: Boolean,
                         onRegister: () -> Unit, onGuest: () -> Unit) {
    AccountForm(false, model, state, expired, onRegister, onGuest)
}

@Composable
internal fun RegisterScreen(model: AccountViewModel, state: AccountState,
                            onLogin: () -> Unit, onGuest: () -> Unit) {
    AccountForm(true, model, state, false, onLogin, onGuest)
}

@Composable
private fun AccountForm(
    register: Boolean, model: AccountViewModel, state: AccountState,
    expired: Boolean, switch: () -> Unit, onGuest: () -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    DisposableEffect(Unit) {
        onDispose {
            password = ""
            confirmation = ""
        }
    }
    val focus = LocalFocusManager.current
    val submit = {
        focus.clearFocus()
        model.submit(register, email, password, name, confirmation)
    }
    val title = stringResource(if (register) R.string.auth_register else R.string.auth_login)
    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = SOSSpacing.ScreenHorizontal, vertical = SOSSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(SOSSpacing.Medium),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.MonitorHeart, null,
                    Modifier.size(44.dp).background(SOSColors.Primary, RoundedCornerShape(14.dp)).padding(9.dp),
                    tint = SOSColors.White)
                Text(stringResource(R.string.auth_brand), Modifier.padding(start = SOSSpacing.Small),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = SOSColors.Primary)
            }
            Text(title, style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold, color = SOSColors.TextPrimary)
            Text(stringResource(when {
                expired -> R.string.auth_expired
                register -> R.string.auth_join
                else -> R.string.auth_intro
            }), color = SOSColors.TextSecondary)
            if (register) {
                AccountField(Field.Name, R.string.auth_name, name, state, submit) {
                    name = it
                    model.edit(Field.Name)
                }
            }
            AccountField(Field.Email, R.string.auth_email, email, state, submit) {
                email = it
                model.edit(Field.Email)
            }
            AccountField(Field.Password, R.string.auth_password, password, state, submit,
                last = !register, hint = if (register) R.string.auth_rules else null) {
                password = it
                model.edit(Field.Password)
                model.edit(Field.Confirmation)
            }
            if (register) {
                AccountField(Field.Confirmation, R.string.auth_confirm, confirmation, state, submit, last = true) {
                    confirmation = it
                    model.edit(Field.Confirmation)
                }
            }
            state.message?.let {
                Text(stringResource(it), color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            SOSPrimaryButton(if (state.loading) stringResource(R.string.auth_loading) else title,
                submit, Modifier.fillMaxWidth(), enabled = !state.loading)
            OutlinedButton(onClick = switch, enabled = !state.loading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(SOSDimensions.ButtonRadius)) {
                Text(stringResource(if (register) R.string.auth_back else R.string.auth_register))
            }
            TextButton(onClick = onGuest, enabled = !state.loading, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.auth_guest))
            }
        }
    }
}

@Composable
private fun AccountField(
    field: Field, label: Int, value: String, state: AccountState, submit: () -> Unit,
    last: Boolean = false, hint: Int? = null, onChange: (String) -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val secret = field == Field.Password || field == Field.Confirmation
    val error = state.errors[field]
    val help = error ?: hint
    OutlinedTextField(
        value = value, onValueChange = onChange, enabled = !state.loading,
        textStyle = LocalTextStyle.current.copy(textDirection = if (field == Field.Name)
            androidx.compose.ui.text.style.TextDirection.Content else androidx.compose.ui.text.style.TextDirection.Ltr),
        modifier = Modifier.fillMaxWidth(), singleLine = true,
        label = { Text(stringResource(label)) },
        shape = RoundedCornerShape(SOSDimensions.ButtonRadius),
        isError = error != null,
        supportingText = if (help == null) null else ({ Text(stringResource(help)) }),
        visualTransformation = if (secret && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (!secret) null else ({
            IconButton(onClick = { visible = !visible }) {
                Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    stringResource(if (visible) R.string.auth_hide else R.string.auth_show))
            }
        }),
        keyboardOptions = KeyboardOptions(
            keyboardType = when (field) {
                Field.Name -> KeyboardType.Text
                Field.Email -> KeyboardType.Email
                else -> KeyboardType.Password
            },
            imeAction = if (last) ImeAction.Done else ImeAction.Next,
        ),
        keyboardActions = KeyboardActions(
            onNext = { focus.moveFocus(FocusDirection.Down) },
            onDone = { submit() },
        ),
    )
}
