package com.supmti.sos_application.features.resources

import androidx.compose.ui.res.stringResource
import com.supmti.sos_application.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Accessible
import androidx.compose.material.icons.outlined.AddAlert
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.supmti.sos_application.core.model.demoResourceExample
import com.supmti.sos_application.core.ui.components.SOSCategoryCard
import com.supmti.sos_application.core.ui.components.SOSFilterChip
import com.supmti.sos_application.core.ui.components.SOSErrorState
import com.supmti.sos_application.core.ui.components.SOSEmptyState
import com.supmti.sos_application.core.ui.components.SOSEmergencyButton
import com.supmti.sos_application.core.ui.components.SOSEmergencyCard
import com.supmti.sos_application.core.ui.components.SOSIconButton
import com.supmti.sos_application.core.ui.components.SOSLoadingState
import com.supmti.sos_application.core.ui.components.SOSPrimaryButton
import com.supmti.sos_application.core.ui.components.SOSResourceCard
import com.supmti.sos_application.core.ui.components.SOSSearchBar
import com.supmti.sos_application.core.ui.components.SOSSecondaryButton
import com.supmti.sos_application.core.ui.components.SOSSectionHeader
import com.supmti.sos_application.core.ui.components.SOSStatusBadge
import com.supmti.sos_application.core.ui.components.SOSTopBar
import com.supmti.sos_application.core.ui.components.SOSVerifiedBadge
import com.supmti.sos_application.core.ui.theme.SOSColors
import com.supmti.sos_application.core.ui.theme.SOSSpacing
import com.supmti.sos_application.core.ui.theme.SOSTheme

@Composable
fun ComponentGalleryScreen(modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    var chipSelected by remember { mutableStateOf(false) }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(SOSSpacing.ScreenHorizontal),
        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Default),
    ) {
        SOSTopBar(stringResource(R.string.gallery_title))
        Text(stringResource(R.string.gallery_info), color = SOSColors.TextSecondary)
        SOSSectionHeader(stringResource(R.string.actions))
        Row(horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
            SOSPrimaryButton(stringResource(R.string.primary_action), {}, modifier = Modifier.weight(1f))
            SOSSecondaryButton(stringResource(R.string.secondary_action), {}, modifier = Modifier.weight(1f), icon = Icons.Outlined.Navigation)
        }
        SOSEmergencyButton(stringResource(R.string.disabled_call), {}, modifier = Modifier.fillMaxWidth(), enabled = false)
        SOSIconButton({}, Icons.Outlined.Tune, stringResource(R.string.filters))

        SOSSectionHeader(stringResource(R.string.search_filters))
        SOSSearchBar(query, { query = it }, onFilterClick = {})
        Row(horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
            SOSFilterChip(stringResource(R.string.health), chipSelected, { chipSelected = !chipSelected })
            SOSFilterChip(stringResource(R.string.social), false, {})
        }

        SOSSectionHeader(stringResource(R.string.cards))
        SOSCategoryCard(stringResource(R.string.disability), Icons.AutoMirrored.Outlined.Accessible, {}, Modifier.fillMaxWidth())
        SOSResourceCard(demoResourceExample.copy(name = stringResource(R.string.demo_health),
            category = stringResource(R.string.demo_health_category), description = stringResource(R.string.demo_health_text),
            locationLabel = stringResource(R.string.demo)), Icons.Outlined.LocalHospital)
        SOSEmergencyCard(stringResource(R.string.police), Icons.Outlined.AddAlert)

        SOSSectionHeader(stringResource(R.string.badges))
        Row(horizontalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
            SOSStatusBadge(stringResource(R.string.demo), background = SOSColors.LightYellow, foreground = SOSColors.TextPrimary)
            SOSVerifiedBadge(verified = false)
        }
        SOSSectionHeader(stringResource(R.string.screen_states))
        SOSEmptyState(stringResource(R.string.empty_title), stringResource(R.string.empty_example), icon = Icons.Outlined.FavoriteBorder)
        SOSLoadingState(stringResource(R.string.loading_demo))
        SOSErrorState(stringResource(R.string.error_demo), {})
        SOSSectionHeader(stringResource(R.string.action_section), actionLabel = stringResource(R.string.see_all), onAction = {})
        SpacerForGallery()
    }
}

@Composable
private fun SpacerForGallery() {
    androidx.compose.foundation.layout.Spacer(Modifier.padding(bottom = SOSSpacing.Large))
}

@Preview(showBackground = true)
@Composable private fun ComponentGalleryScreenPreview() = SOSTheme { ComponentGalleryScreen() }
