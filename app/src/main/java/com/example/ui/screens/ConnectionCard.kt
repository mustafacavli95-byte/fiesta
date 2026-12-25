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
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.obd.ConnectionState
import com.example.obd.LiveTelemetry
import com.example.obd.PairedDeviceInfo
import com.example.obd.SavedConnectionSettings
import com.example.ui.components.TranslucentCard
import com.example.ui.theme.FiestaDanger
import com.example.ui.theme.FiestaHealthy
import com.example.ui.theme.FiestaWarning

@Composable
fun ConnectionCard(
    connectionState: ConnectionState,
    savedConnection: SavedConnectionSettings,
    telemetry: LiveTelemetry,
    pairedDevices: List<PairedDeviceInfo>,
    bluetoothGranted: Boolean,
    bluetoothEnabled: Boolean,
    cardOpacity: Float,
    onRefreshDevices: () -> Unit,
    onConnectDevice: (PairedDeviceInfo) -> Unit,
    onStartSimulator: () -> Unit,
    onDisconnect: () -> Unit,
    onAutoConnectChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isSimActive = connectionState is ConnectionState.Connected && connectionState.isSimulated ||
        connectionState is ConnectionState.Connecting && connectionState.isSimulated ||
        connectionState is ConnectionState.Initializing && connectionState.isSimulated
    val isAnyActive = connectionState !is ConnectionState.Disconnected &&
        connectionState !is ConnectionState.Error

    val (stateLabel, stateColor) = when (connectionState) {
        is ConnectionState.Disconnected ->
            stringResource(R.string.status_disconnected) to MaterialTheme.colorScheme.onSurfaceVariant
        is ConnectionState.Connecting ->
            "${connectionState.targetName} — ${stringResource(R.string.status_connecting)}" to FiestaWarning
        is ConnectionState.Initializing ->
            connectionState.stepLabel to FiestaWarning
        is ConnectionState.Connected -> {
            if (connectionState.isSimulated) {
                "${stringResource(R.string.status_simulator_badge)} · Aktif" to FiestaWarning
            } else {
                "${stringResource(R.string.status_connected)}: ${connectionState.deviceName}" to FiestaHealthy
            }
        }
        is ConnectionState.Reconnecting ->
            "Yeniden bağlanıyor (${connectionState.nextRetrySeconds} sn · deneme ${connectionState.attempt})" to FiestaWarning
        is ConnectionState.Error ->
            connectionState.message to FiestaDanger
    }

    TranslucentCard(
        opacity = cardOpacity,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Bluetooth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.settings_section_connection),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stateLabel,
            style = MaterialTheme.typography.labelLarge,
            color = stateColor
        )

        // Protocol / Adapter / Latency / Error diagnostics
        val protoText = when (connectionState) {
            is ConnectionState.Connected -> connectionState.protocol?.let { "${it.code} · ${it.description}" }
            else -> savedConnection.lastProtocolCode?.let {
                "$it · ${savedConnection.lastProtocolName.orEmpty()}"
            }
        }
        if (protoText != null) {
            Spacer(modifier = Modifier.height(6.dp))
            DiagRow(stringResource(R.string.conn_protocol_label), protoText)
        }

        if (connectionState is ConnectionState.Connected && connectionState.adapterVersion != null) {
            DiagRow(stringResource(R.string.conn_adapter_label), connectionState.adapterVersion)
        }

        if (telemetry.lastCommandLatencyMs != null && isAnyActive) {
            DiagRow(stringResource(R.string.conn_latency_label), "${telemetry.lastCommandLatencyMs} ms")
        }

        if (telemetry.lastError != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${stringResource(R.string.conn_last_error_label)}: ${telemetry.lastError.labelTr}",
                style = MaterialTheme.typography.bodySmall,
                color = FiestaWarning
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isSimActive) {
                OutlinedButton(
                    onClick = onDisconnect,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stop_simulator_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.conn_stop_simulator))
                }
            } else {
                Button(
                    onClick = onStartSimulator,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("start_simulator_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.conn_start_simulator))
                }
            }

            if (isAnyActive && !isSimActive) {
                OutlinedButton(
                    onClick = onDisconnect,
                    modifier = Modifier.testTag("disconnect_obd_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LinkOff,
                        contentDescription = stringResource(R.string.conn_disconnect),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.conn_simulator_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.conn_auto_connect),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = savedConnection.autoConnect,
                onCheckedChange = onAutoConnectChange,
                modifier = Modifier.testTag("auto_connect_switch")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.conn_paired_devices),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedButton(
                onClick = onRefreshDevices,
                modifier = Modifier.testTag("refresh_bt_devices_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = stringResource(R.string.conn_refresh_devices))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        when {
            !bluetoothGranted -> Text(
                text = stringResource(R.string.conn_bt_permission_needed),
                style = MaterialTheme.typography.bodySmall,
                color = FiestaWarning
            )
            !bluetoothEnabled -> Text(
                text = stringResource(R.string.conn_bt_disabled),
                style = MaterialTheme.typography.bodySmall,
                color = FiestaWarning
            )
            pairedDevices.isEmpty() -> Text(
                text = stringResource(R.string.conn_no_devices),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> {
                pairedDevices.forEachIndexed { idx, device ->
                    val isSaved = savedConnection.deviceAddress == device.address
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = device.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isSaved) {
                                    "${device.address} · ${stringResource(R.string.conn_selected_badge)}"
                                } else {
                                    device.address
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { onConnectDevice(device) },
                            modifier = Modifier.testTag("connect_device_$idx")
                        ) {
                            Text(text = stringResource(R.string.conn_connect_btn))
                        }
                    }
                    if (idx < pairedDevices.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
