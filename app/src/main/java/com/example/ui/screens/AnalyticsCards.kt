package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DailySummaryEntity
import com.example.obd.ObdPidCatalog
import com.example.ui.components.TranslucentCard
import com.example.ui.theme.FiestaNeonBlue
import com.example.ui.theme.FiestaNeonCyan
import com.example.ui.theme.FiestaWarning
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class AnalyticsPeriod(val labelTr: String, val daysBack: Int?) {
    DAY("Gün", 1),
    WEEK("Hafta", 7),
    MONTH("Ay", 30),
    YEAR("Yıl", 365),
    ALL("Tümü", null)
}

fun filterSummariesByPeriod(
    summaries: List<DailySummaryEntity>,
    period: AnalyticsPeriod,
    nowMs: Long = System.currentTimeMillis()
): List<DailySummaryEntity> {
    val daysBack = period.daysBack ?: return summaries.sortedBy { it.dateKey }
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cal = Calendar.getInstance().apply {
        timeInMillis = nowMs
        add(Calendar.DAY_OF_MONTH, -(daysBack - 1))
    }
    val cutoffKey = fmt.format(Date(cal.timeInMillis))
    return summaries.filter { it.dateKey >= cutoffKey }.sortedBy { it.dateKey }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsChartsCard(
    summaries: List<DailySummaryEntity>,
    cardOpacity: Float,
    modifier: Modifier = Modifier
) {
    var selectedPeriod by remember { mutableStateOf(AnalyticsPeriod.MONTH) }
    val filtered = remember(summaries, selectedPeriod) {
        filterSummariesByPeriod(summaries, selectedPeriod)
    }

    val totalDist = filtered.sumOf { it.distanceKm }
    val totalFuel = filtered.sumOf { it.fuelUsedLiters }
    val totalSec = filtered.sumOf { it.totalDurationSec }
    val maxSpd = filtered.maxOfOrNull { it.maxSpeedKmh } ?: 0
    val avgCons = if (totalDist >= 0.1 && totalFuel > 0.0) (totalFuel / totalDist) * 100.0 else null

    TranslucentCard(
        opacity = cardOpacity,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.BarChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Dönem Karşılaştırma ve Grafikler",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AnalyticsPeriod.entries.forEach { period ->
                FilterChip(
                    selected = selectedPeriod == period,
                    onClick = { selectedPeriod = period },
                    label = { Text(period.labelTr) },
                    modifier = Modifier.testTag("analytics_period_${period.name.lowercase()}")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PeriodStat("Mesafe", "%.1f km".format(totalDist), Modifier.weight(1f))
            PeriodStat("Yakıt", "%.2f L".format(totalFuel), Modifier.weight(1f))
            PeriodStat("Ort. Tük.", avgCons?.let { "%.1f L".format(it) } ?: "—", Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PeriodStat("Süre", ObdPidCatalog.formatDuration(totalSec.toInt()), Modifier.weight(1f))
            PeriodStat("En Yüksek Hız", "$maxSpd km/sa", Modifier.weight(1f))
            PeriodStat("Gün", "${filtered.size}", Modifier.weight(1f))
        }

        if (filtered.isNotEmpty()) {
            val chartItems = filtered.takeLast(10)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Günlük Mesafe (km)",
                style = MaterialTheme.typography.labelSmall,
                color = FiestaNeonCyan
            )
            Spacer(modifier = Modifier.height(4.dp))
            SimpleBarChart(
                values = chartItems.map { it.distanceKm.toFloat() },
                labels = chartItems.map { it.dateKey.takeLast(5) },
                barColor = FiestaNeonCyan
            )

            val consValues = chartItems.map { (it.avgConsumptionL100 ?: 0.0).toFloat() }
            if (consValues.any { it > 0f }) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Günlük Ort. Tüketim (L/100km)",
                    style = MaterialTheme.typography.labelSmall,
                    color = FiestaWarning
                )
                Spacer(modifier = Modifier.height(4.dp))
                SimpleBarChart(
                    values = consValues,
                    labels = chartItems.map { it.dateKey.takeLast(5) },
                    barColor = FiestaWarning
                )
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Seçili dönemde henüz sürüş özeti bulunmuyor.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SimpleBarChart(
    values: List<Float>,
    labels: List<String>,
    barColor: Color
) {
    val maxVal = (values.maxOrNull() ?: 1f).coerceAtLeast(0.5f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
        ) {
            val w = size.width
            val h = size.height
            val slotW = w / values.size.coerceAtLeast(1)
            val barW = (slotW * 0.56f).coerceIn(6f, 36f)
            drawLine(
                color = FiestaNeonBlue.copy(alpha = 0.35f),
                start = Offset(0f, h - 1f),
                end = Offset(w, h - 1f),
                strokeWidth = 2f
            )
            values.forEachIndexed { idx, v ->
                val norm = (v / maxVal).coerceIn(0f, 1f)
                val barH = (norm * (h - 10f)).coerceAtLeast(if (v > 0f) 4f else 0f)
                val x = idx * slotW + (slotW - barW) / 2f
                if (barH > 0f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, h - barH - 2f),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = labels.firstOrNull().orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "En yüksek: %.1f".format(maxVal),
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = labels.lastOrNull().orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PeriodStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Backup Restore (JSON), Sample Retention Cleanup, and VIN-masked Error Log Export card.
 */
@Composable
fun DataMaintenanceCard(
    errorLogCount: Int,
    maskVinInLog: Boolean,
    cardOpacity: Float,
    onMaskVinChange: (Boolean) -> Unit,
    onRestoreJsonClick: () -> Unit,
    onExportErrorLogClick: () -> Unit,
    onCleanupSamples: (daysToKeep: Int) -> Unit,
    onClearErrorLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingCleanupDays by remember { mutableStateOf<Int?>(null) }

    pendingCleanupDays?.let { days ->
        AlertDialog(
            onDismissRequest = { pendingCleanupDays = null },
            title = { Text("Eski Ölçümleri Temizle") },
            text = {
                Text(
                    "$days günden eski ham ölçüm satırları silinecek. Yolculuk sayacı, günlük özet ve depo dolumu kayıtların korunacak."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCleanupSamples(days)
                        pendingCleanupDays = null
                    },
                    modifier = Modifier.testTag("confirm_cleanup_samples_button")
                ) {
                    Text("Temizle", color = FiestaWarning)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCleanupDays = null }) { Text("İptal") }
            }
        )
    }

    TranslucentCard(
        opacity = cardOpacity,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Restore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Yedek Geri Yükleme ve Bakım",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = onRestoreJsonClick,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("restore_json_button")
        ) {
            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("JSON Yedekten Geri Yükle")
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        Spacer(modifier = Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.CleaningServices,
                contentDescription = null,
                tint = FiestaWarning,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Eski Ham Ölçümleri Temizle (özetler korunur)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(30, 90, 365).forEach { days ->
                OutlinedButton(
                    onClick = { pendingCleanupDays = days },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("cleanup_${days}d_button")
                ) {
                    Text("${days}g+")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        Spacer(modifier = Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.BugReport,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Hata / İletişim Günlüğü ($errorLogCount kayıt)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Dışa aktarımda şasi numarasını gizle",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = maskVinInLog,
                onCheckedChange = onMaskVinChange,
                modifier = Modifier.testTag("mask_vin_log_switch")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onExportErrorLogClick,
                enabled = errorLogCount > 0,
                modifier = Modifier
                    .weight(1f)
                    .testTag("export_error_log_button")
            ) {
                Text("Günlüğü Kaydet")
            }
            OutlinedButton(
                onClick = onClearErrorLogs,
                enabled = errorLogCount > 0,
                modifier = Modifier.testTag("clear_error_log_button")
            ) {
                Text("Temizle")
            }
        }
    }
}
