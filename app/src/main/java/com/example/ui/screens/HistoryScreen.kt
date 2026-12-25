package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DailySummaryEntity
import com.example.data.DataExporter
import com.example.data.FuelFillUpEntity
import com.example.data.FuelMath
import com.example.data.StorageStats
import com.example.data.TripMeterEntity
import com.example.obd.ConnectionState
import com.example.obd.LiveTelemetry
import com.example.settings.AppearanceSettings
import com.example.settings.FuelSettings
import com.example.ui.components.EmptyInfoCard
import com.example.ui.components.TranslucentCard
import com.example.ui.theme.FiestaHealthy
import com.example.ui.theme.FiestaWarning
import com.example.ui.theme.MonoFontFamily

@Composable
fun HistoryScreen(
    settings: AppearanceSettings,
    connectionState: ConnectionState,
    telemetry: LiveTelemetry,
    realTrips: List<TripMeterEntity>,
    simTrips: List<TripMeterEntity>,
    realDailySummaries: List<DailySummaryEntity>,
    simDailySummaries: List<DailySummaryEntity>,
    fuelSettings: FuelSettings,
    realFillUps: List<FuelFillUpEntity>,
    simFillUps: List<FuelFillUpEntity>,
    storageStats: StorageStats,
    exportMessage: String?,
    errorLogCount: Int,
    maskVinInLog: Boolean,
    onCreateTripMeter: (String) -> Unit,
    onStopTripMeter: (Long) -> Unit,
    onActivateTripMeter: (TripMeterEntity) -> Unit,
    onResetTripMeter: (Long) -> Unit,
    onDeleteTripMeter: (Long) -> Unit,
    onAddFillUp: (Double, Double, Double, Boolean, Boolean, String?) -> Unit,
    onDeleteFillUp: (Long) -> Unit,
    onTankCapacityChange: (Double) -> Unit,
    onCalibrationFactorChange: (Double) -> Unit,
    onFuelPriceChange: (Double) -> Unit,
    onExportZip: (android.net.Uri) -> Unit,
    onExportJson: (android.net.Uri) -> Unit,
    onShareZip: ((android.content.Intent) -> Unit) -> Unit,
    onMaskVinChange: (Boolean) -> Unit,
    onRestoreJson: (android.net.Uri) -> Unit,
    onExportErrorLog: (android.net.Uri) -> Unit,
    onCleanupSamples: (Int) -> Unit,
    onClearErrorLogs: () -> Unit,
    onClearExportMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isSimConnected = connectionState is ConnectionState.Connected && connectionState.isSimulated
    var showSimulatorRecords by rememberSaveable { mutableStateOf(isSimConnected) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newTripName by remember { mutableStateOf("") }

    // Zero-permission SAF export launchers
    val zipExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
        onResult = { uri -> uri?.let(onExportZip) }
    )
    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri -> uri?.let(onExportJson) }
    )
    val jsonRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onRestoreJson) }
    )
    val errorLogExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
        onResult = { uri -> uri?.let(onExportErrorLog) }
    )

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Yeni Yolculuk Sayacı Oluştur") },
            text = {
                Column {
                    Text(
                        text = if (isSimConnected) {
                            "Deneme modu etkin olduğu için bu sayaç Deneme kayıtlarında saklanacak."
                        } else {
                            "Yeni yolculuk sayacı hemen başlatılır; mesafe, ortalama/en yüksek hız ve yakıt tüketimi kaydedilir."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newTripName,
                        onValueChange = { newTripName = it },
                        label = { Text("Sayaç adı") },
                        placeholder = { Text("Örn. Yolculuk A, Şehir içi") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trip_name_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = newTripName.trim().ifEmpty { "Yolculuk Sayacı" }
                        onCreateTripMeter(name)
                        showSimulatorRecords = isSimConnected
                        newTripName = ""
                        showCreateDialog = false
                    },
                    modifier = Modifier.testTag("confirm_create_trip_button")
                ) {
                    Text("Oluştur ve Başlat")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("İptal")
                }
            }
        )
    }

    val displayedTrips = if (showSimulatorRecords) simTrips else realTrips
    val displayedDays = if (showSimulatorRecords) simDailySummaries else realDailySummaries
    val displayedFillUps = if (showSimulatorRecords) simFillUps else realFillUps
    val obdAvgL100 = remember(displayedTrips) {
        val totalDist = displayedTrips.sumOf { it.distanceKm }
        val totalFuel = displayedTrips.sumOf { it.fuelUsedLiters }
        if (totalDist > 1.0 && totalFuel > 0.0) (totalFuel / totalDist) * 100.0 else null
    }
    val realFuelStats = remember(displayedFillUps, obdAvgL100) {
        FuelMath.computeFillUpStats(displayedFillUps, obdAvgL100)
    }
    val activeFuelMethod = if (telemetry.isPidSupported("5E")) "015E (Doğrudan)" else "Tahmini"

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Create tripmeter + real/simulator filter card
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
                    text = "Yolculuk Sayaçları",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Button(
                    onClick = {
                        newTripName = "Yolculuk ${if (isSimConnected) simTrips.size + 1 else realTrips.size + 1}"
                        showCreateDialog = true
                    },
                    modifier = Modifier.testTag("create_trip_meter_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Yeni Sayaç")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showSimulatorRecords,
                    onClick = { showSimulatorRecords = false },
                    label = { Text("Gerçek (${realTrips.size})") },
                    modifier = Modifier.testTag("filter_real_trips_chip")
                )
                FilterChip(
                    selected = showSimulatorRecords,
                    onClick = { showSimulatorRecords = true },
                    label = { Text("Deneme (${simTrips.size})") },
                    modifier = Modifier.testTag("filter_sim_trips_chip")
                )
            }

            if (connectionState !is ConnectionState.Connected) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Canlı kayıt için Ayarlar’dan Bluetooth adaptörünü veya Deneme Modunu başlat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (isSimConnected) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Deneme modu etkin: yeni kayıtlar gerçek araç verilerinden ayrı tutulur.",
                    style = MaterialTheme.typography.bodySmall,
                    color = FiestaWarning
                )
            }
        }

        if (displayedTrips.isEmpty()) {
            EmptyInfoCard(
                icon = Icons.Outlined.Speed,
                title = if (showSimulatorRecords) "Deneme sayacı yok" else "Yolculuk sayacı oluşturulmadı",
                description = "Yukarıdaki “Yeni Sayaç” düğmesiyle mesafe, ortalama tüketim, ortalama hız ve en yüksek hız takibini başlatabilirsin.",
                opacity = settings.cardOpacity
            )
        } else {
            displayedTrips.forEach { trip ->
                TripMeterDetailCard(
                    trip = trip,
                    cardOpacity = settings.cardOpacity,
                    onStop = onStopTripMeter,
                    onActivate = onActivateTripMeter,
                    onReset = onResetTripMeter,
                    onDelete = onDeleteTripMeter,
                    fuelPriceTlPerLiter = fuelSettings.fuelPriceTlPerLiter
                )
            }
        }

        FuelCalibrationCard(
            fuelSettings = fuelSettings,
            realStats = realFuelStats,
            activeFuelMethod = activeFuelMethod,
            cardOpacity = settings.cardOpacity,
            onTankCapacityChange = onTankCapacityChange,
            onCalibrationFactorChange = onCalibrationFactorChange,
            onFuelPriceChange = onFuelPriceChange
        )

        FuelFillUpsCard(
            fillUps = displayedFillUps,
            realStats = realFuelStats,
            isSimulatedView = showSimulatorRecords,
            cardOpacity = settings.cardOpacity,
            onAddFillUp = { odo, lit, cost, full, note ->
                onAddFillUp(odo, lit, cost, full, showSimulatorRecords, note)
            },
            onDeleteFillUp = onDeleteFillUp
        )

        AnalyticsChartsCard(
            summaries = displayedDays,
            cardOpacity = settings.cardOpacity
        )

        DailySummariesCard(
            summaries = displayedDays,
            cardOpacity = settings.cardOpacity
        )

        // Long-term storage & zero-permission export archive card
        TranslucentCard(
            opacity = settings.cardOpacity,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Storage,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Uzun Süreli Veri Saklama ve Dışa Aktarma",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            ArchiveStatRow("Depolama kullanımı", DataExporter.formatBytes(storageStats.dbSizeBytes))
            ArchiveStatRow("Kayıtlı yolculuk sayacı", storageStats.tripCount.toString())
            ArchiveStatRow("Günlük özet", storageStats.dailyCount.toString())
            ArchiveStatRow("Toplam ölçüm satırı", storageStats.sampleCount.toString())
            ArchiveStatRow("Saklama süresi", "Süresiz (telefonda kalır)")

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "CSV dosyaları Türkçe Excel uyumludur (UTF-8 BOM, noktalı virgül ayraç, virgüllü ondalık).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (exportMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = exportMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = FiestaHealthy,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClearExportMessage) {
                        Text("Tamam")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = {
                    val fileName = "fiesta_obd_excel_${DataExporter.exportTimestampTag()}.zip"
                    zipExportLauncher.launch(fileName)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_zip_button")
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Excel CSV/ZIP Olarak Kaydet")
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val fileName = "fiesta_obd_yedek_${DataExporter.exportTimestampTag()}.json"
                        jsonExportLauncher.launch(fileName)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_json_button")
                ) {
                    Text("JSON Yedek")
                }
                OutlinedButton(
                    onClick = {
                        onShareZip { intent -> context.startActivity(intent) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_zip_button")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ZIP Paylaş")
                }
            }
        }

        DataMaintenanceCard(
            errorLogCount = errorLogCount,
            maskVinInLog = maskVinInLog,
            cardOpacity = settings.cardOpacity,
            onMaskVinChange = onMaskVinChange,
            onRestoreJsonClick = {
                jsonRestoreLauncher.launch(arrayOf("application/json", "*/*"))
            },
            onExportErrorLogClick = {
                val fileName = "fiesta_obd_log_${DataExporter.exportTimestampTag()}.txt"
                errorLogExportLauncher.launch(fileName)
            },
            onCleanupSamples = onCleanupSamples,
            onClearErrorLogs = onClearErrorLogs
        )
    }
}

@Composable
private fun ArchiveStatRow(label: String, value: String) {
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
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
