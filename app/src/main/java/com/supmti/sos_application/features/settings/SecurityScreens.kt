package com.supmti.sos_application.features.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.supmti.sos_application.R
import com.supmti.sos_application.core.ui.components.SOSTopBar
import com.supmti.sos_application.core.ui.theme.*

@Composable
internal fun ChangePasswordScreen(model: SecurityViewModel, generation: Long, back: () -> Unit) =
    SecurityForm(Operation.Password, model, generation, back)

@Composable
internal fun DeleteAccountScreen(model: SecurityViewModel, generation: Long, back: () -> Unit) =
    SecurityForm(Operation.Delete, model, generation, back)

@Composable
private fun SecurityForm(operation: Operation, model: SecurityViewModel, generation: Long, back: () -> Unit) {
    val deleting = operation == Operation.Delete
    val state by model.state.collectAsState()
    val focus = LocalFocusManager.current
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var confirmed by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf(false) }
    val submit = {
        focus.clearFocus()
        model.submit(generation, operation, current, next, repeat, confirmed)
    }
    val cancel = { if (!state.busy) back() }
    BackHandler(enabled = state.busy) {}
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
        .padding(horizontal = SOSSpacing.ScreenHorizontal, vertical = SOSSpacing.Small),
        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Default)) {
        SOSTopBar(stringResource(if (deleting) R.string.delete_account else R.string.change_password), onBack = cancel)
        if (deleting) {
            Surface(color = SOSColors.LightRed, shape = MaterialTheme.shapes.large) {
                Text(stringResource(R.string.delete_info), Modifier.padding(SOSSpacing.Default), color = SOSColors.TextPrimary)
            }
        } else Text(stringResource(R.string.password_info))
        PasswordInput(R.string.current_password, current, !state.busy, if (deleting) ({ focus.clearFocus() }) else null) {
            current = it
            model.reset()
        }
        if (deleting) {
            Row(Modifier.fillMaxWidth().toggleable(confirmed, enabled = !state.busy, role = Role.Checkbox,
                onValueChange = { confirmed = it }).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(confirmed, null)
                Spacer(Modifier.width(SOSSpacing.Medium))
                Text(stringResource(R.string.delete_check))
            }
        } else {
            PasswordInput(R.string.new_password, next, !state.busy) { next = it; model.reset() }
            PasswordInput(R.string.auth_confirm, repeat, !state.busy, submit) { repeat = it; model.reset() }
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 24.dp)) {
            state.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Button(onClick = {
            focus.clearFocus()
            if (deleting) dialog = true else submit()
        }, enabled = !state.busy && (!deleting || (confirmed && current.isNotBlank())),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = if (deleting) MaterialTheme.colorScheme.error else SOSColors.Primary)) {
            Text(stringResource(if (deleting) R.string.delete_account else R.string.profile_save))
        }
        TextButton(onClick = cancel, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.profile_cancel))
        }
        Spacer(Modifier.height(SOSSpacing.Large))
    }
    if (dialog) AlertDialog(onDismissRequest = { dialog = false },
        title = { Text(stringResource(R.string.delete_title)) },
        text = { Text(stringResource(R.string.delete_final)) },
        confirmButton = {
            TextButton(onClick = { dialog = false; submit() }) {
                Text(stringResource(R.string.delete_forever), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = { dialog = false }) { Text(stringResource(R.string.profile_cancel)) }
        })
}

@Composable
private fun PasswordInput(label: Int, value: String, enabled: Boolean, done: (() -> Unit)? = null,
                          change: (String) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(value, change, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = enabled,
        label = { Text(stringResource(label)) }, shape = MaterialTheme.shapes.medium,
        textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password,
            imeAction = if (done == null) ImeAction.Next else ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { done?.invoke() }),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    stringResource(if (visible) R.string.auth_hide else R.string.auth_show))
            }
        })
}
