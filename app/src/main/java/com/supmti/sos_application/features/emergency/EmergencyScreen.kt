package com.supmti.sos_application.features.emergency

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.supmti.sos_application.R
import com.supmti.sos_application.SOSApplication
import com.supmti.sos_application.core.ui.components.*
import com.supmti.sos_application.core.ui.theme.SOSColors
import com.supmti.sos_application.core.ui.theme.SOSSpacing
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun dialIntent(number: String?): Intent =
    Intent(Intent.ACTION_DIAL, number?.let { Uri.fromParts("tel", it, null) })

@Composable
fun EmergencyScreen(modifier: Modifier = Modifier, report: ((String) -> Unit)? = null) {
    val app = LocalContext.current.applicationContext as SOSApplication
    val api = remember(app) { app.apiClient.createService(EmergencyApi::class.java) }
    EmergencyRoute(api, modifier, report)
}

@Composable
internal fun EmergencyRoute(api: EmergencyApi, modifier: Modifier = Modifier, report: ((String) -> Unit)? = null) {
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    val locale = if (arabic) "ar-MA" else "fr-MA"
    val layout = modifier.fillMaxSize().statusBarsPadding().padding(horizontal = SOSSpacing.ScreenHorizontal)
    val model = viewModel<EmergencyViewModel>(key = "emergency-" + locale) {
        EmergencyViewModel(EmergencyRepository(api), locale)
    }
    val state by model.state.collectAsState()
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    LaunchedEffect(state.contacts) {
        while (state.contacts.isNotEmpty()) {
            val nearest = state.contacts.mapNotNull { epoch(it.validUntil) }.minOrNull() ?: break
            delay((nearest - System.currentTimeMillis()).coerceIn(1L, 30_000L))
            model.expire()
            if (nearest <= System.currentTimeMillis()) break
        }
    }
    LazyColumn(
        layout, contentPadding = PaddingValues(vertical = SOSSpacing.Default),
        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Default),
    ) {
        item { Header() }
        if (state.regions.isNotEmpty()) {
            item {
                Selector(stringResource(R.string.sos_em_region), state.region?.name ?: stringResource(R.string.sos_em_pick),
                    state.regions.map { it.name }, arabic) { model.selectRegion(state.regions[it]) }
            }
        }
        if (state.region != null) {
            if (state.cities.isNotEmpty()) {
                item(key = "city-" + state.region?.id) {
                    val all = stringResource(R.string.sos_em_all_cities)
                    Selector(stringResource(R.string.sos_em_city), state.city?.name ?: all,
                        listOf(all) + state.cities.map { it.name }, arabic, city = true) {
                        model.selectCity(state.cities.getOrNull(it - 1))
                    }
                }
            }
            item {
                Text(stringResource(R.string.sos_em_service), style = MaterialTheme.typography.titleSmall)
                if (state.services.isEmpty()) Text(stringResource(R.string.sos_em_no_services))
                else Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SOSFilterChip(stringResource(R.string.sos_em_all), state.service == null,
                        { model.selectService(null) }, enabled = !state.loading)
                    state.services.forEach { service ->
                        SOSFilterChip(service.name, state.service == service,
                            { model.selectService(service) }, enabled = !state.loading)
                    }
                }
            }
        }
        state.issue?.let { issue ->
            item {
                val message = stringResource(when (issue) {
                    SosIssue.CITIES -> R.string.sos_em_cities_error
                    SosIssue.CHECK -> R.string.sos_em_check_error
                    SosIssue.DIALER -> R.string.sos_em_dial_error
                    else -> R.string.sos_em_error
                })
                if (!arabic) SOSErrorState(message, model::retry)
                else Column {
                    Text(message)
                    SOSSecondaryButton(stringResource(R.string.sos_em_retry), model::retry)
                }
            }
        }
        if (state.loading) item { SOSLoadingState(stringResource(R.string.sos_em_loading)) }
        if (!state.loading && state.issue != SosIssue.DIRECTORY && state.contacts.isEmpty()) {
            item {
                Empty(when {
                    state.regions.isEmpty() -> R.string.sos_em_no_regions
                    state.region == null -> R.string.sos_em_hint
                    else -> R.string.sos_em_no_results
                })
            }
        }
        items(state.contacts, key = { it.id }) { contact ->
            ContactCard(contact, arabic, state, report) {
                scope.launch {
                    model.checkAndDial(contact) { number ->
                        if (!view.isAttachedToWindow || !view.hasWindowFocus()) false
                        else try {
                            view.context.startActivity(dialIntent(number))
                            true
                        } catch (_: ActivityNotFoundException) {
                            false
                        } catch (_: SecurityException) {
                            false
                        }
                    }
                }
            }
        }
        if (!state.loading && state.nextPage != null) {
            item { SOSSecondaryButton(stringResource(R.string.sos_em_more), model::more) }
        }
        if (!state.loading && state.issue == null) {
            item { TextButton(onClick = model::retry) { Text(stringResource(R.string.sos_em_refresh)) } }
        }
    }
}

@Composable
private fun Header() {
    SOSTopBar(stringResource(R.string.sos_em_title))
    Surface(color = SOSColors.LightYellow, shape = MaterialTheme.shapes.large) {
        Text(stringResource(R.string.sos_em_warning), Modifier.padding(SOSSpacing.Default), color = SOSColors.TextPrimary)
    }
}

@Composable
private fun Empty(message: Int) {
    SOSEmptyState(stringResource(R.string.sos_em_empty), stringResource(message),
        icon = Icons.Outlined.HealthAndSafety)
}

@Composable
private fun Selector(label: String, value: String, choices: List<String>, arabic: Boolean,
                     city: Boolean = false, choose: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.titleSmall)
        if (city && !arabic) SOSCitySelector(value, { open = true }, Modifier.fillMaxWidth())
        else SOSSecondaryButton(value, { open = true }, Modifier.fillMaxWidth())
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(label) },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(choices.size) { index ->
                    TextButton(onClick = { open = false; choose(index) }, modifier = Modifier.fillMaxWidth()) {
                        Text(choices[index])
                    }
                }
            }
        },
        confirmButton = { TextButton({ open = false }) { Text(stringResource(R.string.sos_em_close)) } },
    )
}

@Composable
private fun ContactCard(contact: ContactDto, arabic: Boolean, state: EmergencyUiState, report: ((String) -> Unit)?, check: () -> Unit) {
    val now = System.currentTimeMillis()
    if (!contact.isCurrent(now)) return
    val number = contact.dialable(now)
    val checking = state.checking == contact.id
    val formatter = remember(arabic) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT,
            Locale.forLanguageTag(if (arabic) "ar-MA" else "fr-MA"))
    }
    fun date(value: String?) = epoch(value)?.let { formatter.format(Date(it)) }.orEmpty()
    ElevatedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(SOSSpacing.Default), verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
            Text(contact.service.name, style = MaterialTheme.typography.titleLarge)
            Text(contact.city?.name ?: contact.region.name, color = SOSColors.TextSecondary)
            if (arabic) SOSStatusBadge(stringResource(R.string.sos_em_verified)) else SOSVerifiedBadge(true)
            if (number != null) Text("\u2066" + number + "\u2069", style = MaterialTheme.typography.headlineMedium)
            if (report != null) androidx.compose.material3.TextButton(onClick = { report(contact.id) }) {
                Text(if (arabic) "إبلاغ" else "Signaler")
            }
            Text(stringResource(R.string.sos_em_official) + " · " + contact.source?.name + " — " + contact.source?.authority)
            Text(stringResource(R.string.sos_em_checked) + " · " + date(contact.verifiedAt))
            Text(stringResource(R.string.sos_em_until) + " · " + date(contact.validUntil))
            SOSEmergencyButton(
                stringResource(when {
                    checking -> R.string.sos_em_checking
                    number == null -> R.string.sos_em_disabled
                    else -> R.string.sos_em_dial
                }),
                check, Modifier.fillMaxWidth(), enabled = number != null && !state.loading && state.checking == null,
            )
        }
    }
}
