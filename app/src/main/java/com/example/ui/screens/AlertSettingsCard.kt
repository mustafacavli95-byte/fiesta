package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.settings.AlertSettings
import com.example.ui.components.TranslucentCard
import com.example.ui.theme.FiestaWarning
import kotlin.math.roundToInt

@Composable
fun AlertSettingsCard(
    alerts: AlertSettings,
    cardOpacity: Float,
    onUpdateAlerts: (AlertSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    TranslucentCard(
        opacity = cardOpacity,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = FiestaWarning,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.settings_section_alerts),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        AlertSliderRow(
            label = stringResource(R.string.alert_coolant_threshold),
            valueText = "${alerts.coolantMaxC} °C",
            value = alerts.coolantMaxC.toFloat(),
            valueRange = 85f..115f,
            onValueChange = { onUpdateAlerts(alerts.copy(coolantMaxC = it.roundToInt())) },
            testTag = "alert_coolant_slider"
        )
        Spacer(modifier = Modifier.height(6.dp))
        AlertSliderRow(
            label = stringResource(R.string.alert_voltage_threshold),
            valueText = "%.1f V".format(alerts.voltageMinV),
            value = alerts.voltageMinV,
            valueRange = 10.8f..12.8f,
            onValueChange = { onUpdateAlerts(alerts.copy(voltageMinV = (it * 10f).roundToInt() / 10f)) },
            testTag = "alert_voltage_slider"
        )
        Spacer(modifier = Modifier.height(6.dp))
        AlertSliderRow(
            label = stringResource(R.string.alert_rpm_threshold),
            valueText = "${alerts.rpmMax} dev/dk",
            value = alerts.rpmMax.toFloat(),
            valueRange = 2500f..5200f,
            onValueChange = {
                val stepped = (it / 100f).roundToInt() * 100
                onUpdateAlerts(alerts.copy(rpmMax = stepped))
            },
            testTag = "alert_rpm_slider"
        )
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.alert_visual_toggle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = alerts.visualAlertsEnabled,
                onCheckedChange = { onUpdateAlerts(alerts.copy(visualAlertsEnabled = it)) },
                modifier = Modifier.testTag("alert_visual_switch")
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.alert_sound_toggle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = alerts.soundAlertsEnabled,
                onCheckedChange = { onUpdateAlerts(alerts.copy(soundAlertsEnabled = it)) },
                modifier = Modifier.testTag("alert_sound_switch")
            )
        }
    }
}

@Composable
private fun AlertSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
