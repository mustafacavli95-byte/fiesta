package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DtcRecordEntity
import com.example.obd.ConnectionState
import com.example.obd.LiveTelemetry
import com.example.settings.AppearanceSettings
import com.example.ui.components.EmptyInfoCard
import com.example.ui.components.TranslucentCard
import com.example.ui.theme.FiestaDanger
import com.example.ui.theme.FiestaHealthy
import com.example.ui.theme.FiestaWarning
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DtcScreen(
    settings: AppearanceSettings,
    connectionState: ConnectionState,
    telemetry: LiveTelemetry,
    realDtcs: List<DtcRecordEntity>,
    simDtcs: List<DtcRecordEntity>,
    isBusy: Boolean,
    statusMessage: String?,
    simIgnitionOnly: Boolean,
    onScanDtcs: () -> Unit,
    onClearDtcs: () -> Unit,
    onSetSimIgnitionOnly: (Boolean) -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val connected = connectionState as? ConnectionState.Connected
    val isConnected = connected != null
    val isSimConnected = connected?.isSimulated == true

    var showSimulated by rememberSaveable { mutableStateOf(isSimConnected) }
    LaunchedEffect(isSimConnected, isConnected) {
        if (isConnected) showSimulated = isSimConnected
    }

    // Two-step confirmation dialog state: 0 = hidden, 1 = warning, 2 = final safety confirm
    var confirmStep by rememberSaveable { mutableIntStateOf(0) }

    val canSafelyClear = isConnected &&
        telemetry.speedKmh == 0 &&
        telemetry.rpm == 0f

    val displayedList = if (showSimulated) simDtcs else realDtcs

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showSimulated,
                    onClick = { showSimulated = false },
                    label = { Text(text = stringResource(R.string.dtc_filter_real)) },
                    modifier = Modifier.testTag("dtc_filter_real_chip")
                )
                FilterChip(
                    selected = showSimulated,
                    onClick = { showSimulated = true },
                    label = { Text(text = stringResource(R.string.dtc_filter_sim)) },
                    modifier = Modifier.testTag("dtc_filter_sim_chip")
                )
            }
        }

        item {
            TranslucentCard(
                opacity = settings.cardOpacity,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onScanDtcs,
                    enabled = isConnected && !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dtc_scan_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.dtc_scanning))
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.dtc_scan_button))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (isSimConnected) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.dtc_sim_ignition_toggle),
                            style = MaterialTheme.typography.bodySmall,
                            color = FiestaWarning,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = simIgnitionOnly,
                            onCheckedChange = onSetSimIgnitionOnly,
                            modifier = Modifier.testTag("dtc_sim_ignition_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                OutlinedButton(
                    onClick = { confirmStep = 1 },
                    enabled = canSafelyClear && !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (canSafelyClear) FiestaDanger else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (canSafelyClear) FiestaDanger.copy(alpha = 0.7f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dtc_clear_button")
                ) {
                    Icon(
                        imageVector = if (canSafelyClear) Icons.Outlined.DeleteSweep else Icons.Outlined.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.dtc_clear_button))
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = if (canSafelyClear) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = if (canSafelyClear) FiestaHealthy else FiestaWarning,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            !isConnected -> stringResource(R.string.dtc_clear_locked_disconnected)
                            !canSafelyClear -> stringResource(R.string.dtc_clear_locked_running)
                            else -> stringResource(R.string.dtc_clear_unlocked)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (canSafelyClear) FiestaHealthy else FiestaWarning
                    )
                }

                if (!statusMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onDismissMessage,
                                modifier = Modifier.testTag("dtc_dismiss_message_button")
                            ) {
                                Text(text = "Tamam")
                            }
                        }
                    }
                }
            }
        }

        if (displayedList.isEmpty()) {
            item {
                EmptyInfoCard(
                    icon = if (isConnected) Icons.Outlined.CheckCircle else Icons.Outlined.ReportProblem,
                    title = stringResource(R.string.dtc_empty_title),
                    description = stringResource(R.string.dtc_empty_desc),
                    opacity = settings.cardOpacity
                )
            }
        } else {
            items(displayedList, key = { "${it.isSimulated}_${it.code}" }) { record ->
                DtcRecordCard(record = record, cardOpacity = settings.cardOpacity)
            }
        }

        item {
            TranslucentCard(
                opacity = settings.cardOpacity,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = FiestaWarning,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.dtc_safety_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (confirmStep == 1) {
        AlertDialog(
            onDismissRequest = { confirmStep = 0 },
            title = { Text(text = stringResource(R.string.dtc_clear_step1_title)) },
            text = { Text(text = stringResource(R.string.dtc_clear_step1_body)) },
            confirmButton = {
                Button(
                    onClick = { confirmStep = 2 },
                    modifier = Modifier.testTag("dtc_clear_step1_continue")
                ) {
                    Text(text = stringResource(R.string.dtc_clear_continue))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmStep = 0 },
                    modifier = Modifier.testTag("dtc_clear_step1_cancel")
                ) {
                    Text(text = stringResource(R.string.dtc_clear_cancel))
                }
            }
        )
    } else if (confirmStep == 2) {
        AlertDialog(
            onDismissRequest = { confirmStep = 0 },
            title = { Text(text = stringResource(R.string.dtc_clear_step2_title)) },
            text = { Text(text = stringResource(R.string.dtc_clear_step2_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmStep = 0
                        onClearDtcs()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = FiestaDanger),
                    modifier = Modifier.testTag("dtc_clear_step2_confirm")
                ) {
                    Text(text = stringResource(R.string.dtc_clear_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmStep = 0 },
                    modifier = Modifier.testTag("dtc_clear_step2_cancel")
                ) {
                    Text(text = stringResource(R.string.dtc_clear_cancel))
                }
            }
        )
    }
}

@Composable
private fun DtcRecordCard(
    record: DtcRecordEntity,
    cardOpacity: Float
) {
    val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.forLanguageTag("tr-TR")) }
    val statusColor = when (record.status) {
        "aktif", "tekrar_etmis" -> FiestaDanger
        "bekleyen" -> FiestaWarning
        "kalici" -> FiestaWarning
        "silinmis" -> FiestaHealthy
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when (record.status) {
        "aktif" -> "Aktif"
        "bekleyen" -> "Bekleyen"
        "kalici" -> "Kalıcı"
        "silinmis" -> "Silinmiş"
        "tekrar_etmis" -> "Tekrar etmiş"
        else -> record.status
    }
    val kindLabel = when (record.kind) {
        "kayitli" -> "Kayıtlı (03)"
        "bekleyen" -> "Bekleyen (07)"
        "kalici" -> "Kalıcı (0A)"
        else -> record.kind
    }

    TranslucentCard(
        opacity = cardOpacity,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dtc_card_${record.code}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = record.code,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
                ) {
                    Text(
                        text = kindLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = statusColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = record.descriptionTr,
            style = MaterialTheme.typography.bodyMedium,
            color = if (record.isKnownDescription) MaterialTheme.colorScheme.onSurface else FiestaWarning
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "İlk görülme: ${dateFmt.format(Date(record.firstSeenMs))}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Son görülme: ${dateFmt.format(Date(record.lastSeenMs))}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (record.clearedAtMs != null) {
            Text(
                text = "Silinme: ${dateFmt.format(Date(record.clearedAtMs))}",
                style = MaterialTheme.typography.bodySmall,
                color = FiestaHealthy
            )
        }
        if (record.estimatedKm != null) {
            Text(
                text = "Tahmini km (aktif yolculuk sayacı): %.1f km".format(record.estimatedKm),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!record.freezeFrameSummary.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text(
                        text = stringResource(R.string.dtc_freeze_frame_title),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = record.freezeFrameSummary,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
