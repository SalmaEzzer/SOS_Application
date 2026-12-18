package com.supmti.sos_application.features.emergency

import androidx.compose.ui.res.stringResource
import com.supmti.sos_application.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FireTruck
import androidx.compose.material.icons.outlined.LocalPolice
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.supmti.sos_application.core.ui.components.SOSEmergencyCard
import com.supmti.sos_application.core.ui.components.SOSTopBar
import com.supmti.sos_application.core.ui.theme.SOSColors
import com.supmti.sos_application.core.ui.theme.SOSSpacing
import com.supmti.sos_application.core.ui.theme.SOSTheme

@Composable
fun EmergencyScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = SOSSpacing.ScreenHorizontal, vertical = SOSSpacing.Small),
        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Default),
    ) {
        SOSTopBar(stringResource(R.string.emergency_title))
        Surface(color = SOSColors.LightYellow, shape = androidx.compose.material3.MaterialTheme.shapes.large) {
            Text(
                stringResource(R.string.emergency_notice),
                modifier = Modifier.padding(SOSSpacing.Default),
                color = SOSColors.TextPrimary,
            )
        }
        Text(stringResource(R.string.emergency_no_call), color = SOSColors.TextSecondary)
        SOSEmergencyCard(stringResource(R.string.police), Icons.Outlined.LocalPolice, modifier = Modifier.fillMaxWidth())
        SOSEmergencyCard(stringResource(R.string.ambulance), Icons.Outlined.MedicalServices, modifier = Modifier.fillMaxWidth())
        SOSEmergencyCard(stringResource(R.string.fire), Icons.Outlined.FireTruck, modifier = Modifier.fillMaxWidth())
        SOSEmergencyCard(stringResource(R.string.gendarmerie), Icons.Outlined.Shield, modifier = Modifier.fillMaxWidth())
        SOSEmergencyCard(stringResource(R.string.civil), Icons.Outlined.SupportAgent, modifier = Modifier.fillMaxWidth())
    }
}

@Preview(showBackground = true)
@Composable private fun EmergencyScreenPreview() = SOSTheme { EmergencyScreen() }
