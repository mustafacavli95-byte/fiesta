package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.obd.ConnectionState
import com.example.obd.CustomPidDefinition
import com.example.obd.ExperimentalPidReadout
import com.example.obd.LiveTelemetry
import com.example.obd.ObdPidCatalog
import com.example.obd.QuickProbeResult
import com.example.obd.SensorPriority
import com.example.settings.AppearanceSettings
import com.example.settings.CustomPidConfig
import com.example.ui.components.EmptyInfoCard
import com.example.ui.components.TranslucentCard
import com.example.ui.theme.FiestaHealthy
import com.example.ui.theme.FiestaWarning
import com.example.ui.theme.MonoFontFamily
import kotlin.math.roundToInt

private data class SensorRowData(
    val label: String,
    val pidTag: String,
    val valueText: String?,
    val unit: String,
    val supported: Boolean,
    val priority: SensorPriority
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveDataScreen(
    settings: AppearanceSettings,
    connectionState: ConnectionState,
    telemetry: LiveTelemetry,
    customPidConfig: CustomPidConfig,
    experimentalReadouts: Map<String, ExperimentalPidReadout>,
    quickProbeResult: QuickProbeResult?,
    experimentalBusy: Boolean,
    experimentalMessage: String?,
    onToggleExperimental: (Boolean) -> Unit,
    onSaveCustomPid: (CustomPidDefinition) -> Unit,
    onDeleteCustomPid: (String) -> Unit,
    onToggleCustomPid: (String, Boolean) -> Unit,
    onLoadStandardExamples: () -> Unit,
    onProbeAllCustomPids: () -> Unit,
    onProbeSingleCustomPid: (CustomPidDefinition) -> Unit,
    onQuickProbe: (String) -> Unit,
    onDismissExperimentalMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    var maskVin by rememberSaveable { mutableStateOf(true) }
    val scanDone = telemetry.pidScanCompleted
    val isConnected = connectionState is ConnectionState.Connected
    val isSim = telemetry.isSimulated ||
        (connectionState is ConnectionState.Connected && connectionState.isSimulated)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!scanDone) {
            EmptyInfoCard(
                icon = Icons.Outlined.Sensors,
                title = stringResource(R.string.live_empty_title),
                description = "Ayarlar sekmesinden Deneme Modunu başlat veya Bluetooth ELM327 adaptörüne bağlan. Araçtan 0100/0120/0140/0160 taranıp yalnızca desteklenen sensörler sorgulanır.",
                opacity = settings.cardOpacity
            )
            ExperimentalPidSection(
                config = customPidConfig,
                readouts = experimentalReadouts,
                quickProbeResult = quickProbeResult,
                isConnected = isConnected,
                isBusy = experimentalBusy,
                statusMessage = experimentalMessage,
                cardOpacity = settings.cardOpacity,
                onToggleExperimental = onToggleExperimental,
                onSaveCustomPid = onSaveCustomPid,
                onDeleteCustomPid = onDeleteCustomPid,
                onToggleCustomPid = onToggleCustomPid,
                onLoadStandardExamples = onLoadStandardExamples,
                onProbeAll = onProbeAllCustomPids,
                onProbeSingle = onProbeSingleCustomPid,
                onQuickProbe = onQuickProbe,
                onDismissMessage = onDismissExperimentalMessage
            )
            return@Column
        }

        // Scan summary + VIN (maskable) + Simulator badge
        TranslucentCard(
            opacity = settings.cardOpacity,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ölçüm Kodu Taraması Tamamlandı",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (isSim) {
                    Text(
                        text = stringResource(R.string.status_simulator_badge),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = FiestaWarning
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Desteklenen Mod 01 ölçüm kodu sayısı: ${telemetry.supportedPids.size}",
                style = MaterialTheme.typography.bodyMedium,
                color = FiestaHealthy
            )

            // VIN readout with privacy toggle
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val vinText = when {
                    telemetry.vin == null -> "Şasi numarası (Mod 09): Desteklenmiyor"
                    maskVin -> "Şasi no: ${ObdPidCatalog.maskVin(telemetry.vin)}"
                    else -> "Şasi no: ${telemetry.vin}"
                }
                Text(
                    text = vinText,
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (telemetry.vin != null) {
                    IconButton(
                        onClick = { maskVin = !maskVin },
                        modifier = Modifier.testTag("toggle_vin_mask_button")
                    ) {
                        Icon(
                            imageVector = if (maskVin) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                            contentDescription = if (maskVin) "Şasi numarasını göster" else "Şasi numarasını gizle",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Sensor rows grouped by priority
        val turboSupported = telemetry.isPidSupported("0B") && telemetry.isPidSupported("33")
        val railSupported = telemetry.isPidSupported("23") || telemetry.isPidSupported("22")
        val rows = listOf(
            // FAST
            SensorRowData("Motor devri", "010C", telemetry.rpm?.roundToInt()?.toString(), "dev/dk", telemetry.isPidSupported("0C"), SensorPriority.FAST),
            SensorRowData("Araç hızı", "010D", telemetry.speedKmh?.toString(), "km/sa", telemetry.isPidSupported("0D"), SensorPriority.FAST),
            // MEDIUM
            SensorRowData("Motor yükü", "0104", telemetry.engineLoadPct?.let { "%.1f".format(it) }, "%", telemetry.isPidSupported("04"), SensorPriority.MEDIUM),
            SensorRowData("Emme manifoldu mutlak basıncı", "010B", telemetry.mapKpa?.toString(), "kPa", telemetry.isPidSupported("0B"), SensorPriority.MEDIUM),
            SensorRowData("Hava akışmetre (kütle akışı)", "0110", telemetry.mafGps?.let { "%.2f".format(it) }, "g/sn", telemetry.isPidSupported("10"), SensorPriority.MEDIUM),
            SensorRowData("Gaz kelebeği konumu", "0111", telemetry.throttlePct?.let { "%.1f".format(it) }, "%", telemetry.isPidSupported("11"), SensorPriority.MEDIUM),
            SensorRowData("Gaz pedalı konumu", "0149", telemetry.pedalPct?.let { "%.1f".format(it) }, "%", telemetry.isPidSupported("49"), SensorPriority.MEDIUM),
            SensorRowData("Ortak yakıt hattı basıncı", telemetry.fuelRailSourcePid ?: "0123", telemetry.fuelRailBar?.let { "%.1f".format(it) }, "bar", railSupported, SensorPriority.MEDIUM),
            SensorRowData("EGR valfi komutu", "012C", telemetry.egrCommandedPct?.let { "%.1f".format(it) }, "%", telemetry.isPidSupported("2C"), SensorPriority.MEDIUM),
            SensorRowData("EGR sapma oranı", "012D", telemetry.egrErrorPct?.let { "%.1f".format(it) }, "%", telemetry.isPidSupported("2D"), SensorPriority.MEDIUM),
            // SLOW
            SensorRowData("Soğutma suyu sıcaklığı", "0105", telemetry.coolantTempC?.toString(), "°C", telemetry.isPidSupported("05"), SensorPriority.SLOW),
            SensorRowData("Emme havası sıcaklığı", "010F", telemetry.intakeAirTempC?.toString(), "°C", telemetry.isPidSupported("0F"), SensorPriority.SLOW),
            SensorRowData("Dış ortam sıcaklığı", "0146", telemetry.ambientTempC?.toString(), "°C", telemetry.isPidSupported("46"), SensorPriority.SLOW),
            SensorRowData("Atmosfer basıncı", "0133", telemetry.barometricKpa?.toString(), "kPa", telemetry.isPidSupported("33"), SensorPriority.SLOW),
            SensorRowData("Motor yağı sıcaklığı", "015C", telemetry.oilTempC?.toString(), "°C", telemetry.isPidSupported("5C"), SensorPriority.SLOW),
            SensorRowData("Anlık yakıt debisi", "015E", telemetry.fuelRateLph?.let { "%.2f".format(it) }, "L/saat", telemetry.isPidSupported("5E"), SensorPriority.SLOW),
            SensorRowData("Depo yakıt seviyesi", "012F", telemetry.fuelLevelPct?.let { "%.0f".format(it) }, "%", telemetry.isPidSupported("2F"), SensorPriority.SLOW),
            SensorRowData("Motor çalışma süresi", "011F", telemetry.engineRunTimeSec?.let { ObdPidCatalog.formatDuration(it) }, "", telemetry.isPidSupported("1F"), SensorPriority.SLOW),
            SensorRowData("Arıza lambası açıkken gidilen mesafe", "0121", telemetry.distanceWithMilKm?.toString(), "km", telemetry.isPidSupported("21"), SensorPriority.SLOW),
            // CALCULATED & ADAPTER
            SensorRowData("Turbo doldurma basıncı", "Hesaplanan", telemetry.turboBoostBar?.let { "%.2f".format(it) }, "bar", turboSupported, SensorPriority.CALCULATED),
            SensorRowData("Akü gerilimi", "Adaptör", telemetry.batteryVoltageV?.let { "%.1f".format(it) }, "V", true, SensorPriority.ADAPTER)
        )

        val grouped = rows.groupBy { it.priority }
        SensorPriority.entries.forEach { prio ->
            val groupRows = grouped[prio].orEmpty()
            if (groupRows.isNotEmpty()) {
                TranslucentCard(
                    opacity = settings.cardOpacity,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = prio.labelTr,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    groupRows.forEachIndexed { idx, row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = row.pidTag,
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            when {
                                !row.supported -> Text(
                                    text = stringResource(R.string.metric_unsupported),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FiestaWarning
                                )
                                row.valueText == null -> Text(
                                    text = stringResource(R.string.metric_waiting),
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                else -> Text(
                                    text = if (row.unit.isNotEmpty()) "${row.valueText} ${row.unit}" else row.valueText,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (idx < groupRows.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            )
                        }
                    }
                }
            }
        }

        // Compact raw supported PID hex tags for troubleshooting / Fiesta verification
        TranslucentCard(
            opacity = settings.cardOpacity,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Bulunan Ölçüm Kodları (0100–0160)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (telemetry.supportedPids.isEmpty()) {
                Text(
                    text = "Hiç desteklenen ölçüm kodu yanıtı alınamadı.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    telemetry.supportedPids.sorted().forEach { pid ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = "01$pid",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        ExperimentalPidSection(
            config = customPidConfig,
            readouts = experimentalReadouts,
            quickProbeResult = quickProbeResult,
            isConnected = isConnected,
            isBusy = experimentalBusy,
            statusMessage = experimentalMessage,
            cardOpacity = settings.cardOpacity,
            onToggleExperimental = onToggleExperimental,
            onSaveCustomPid = onSaveCustomPid,
            onDeleteCustomPid = onDeleteCustomPid,
            onToggleCustomPid = onToggleCustomPid,
            onLoadStandardExamples = onLoadStandardExamples,
            onProbeAll = onProbeAllCustomPids,
            onProbeSingle = onProbeSingleCustomPid,
            onQuickProbe = onQuickProbe,
            onDismissMessage = onDismissExperimentalMessage
        )
    }
}
