package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DailySummaryEntity
import com.example.data.TripMeterEntity
import com.example.obd.ObdPidCatalog
import com.example.ui.components.TranslucentCard
import com.example.ui.theme.FiestaBg
import com.example.ui.theme.FiestaDanger
import com.example.ui.theme.FiestaHealthy
import com.example.ui.theme.FiestaWarning
import com.example.ui.theme.MonoFontFamily

@Composable
fun TripMeterDetailCard(
    trip: TripMeterEntity,
    cardOpacity: Float,
    onStop: (Long) -> Unit,
    onActivate: (TripMeterEntity) -> Unit,
    onReset: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    fuelPriceTlPerLiter: Double = 0.0,
    modifier: Modifier = Modifier
) {
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Yolculuk sayacı silinsin mi?") },
            text = { Text("“${trip.name}” ve bağlı ölçüm kayıtları kalıcı olarak silinecek.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete(trip.id)
                    }
                ) {
                    Text("Sil", color = FiestaDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Vazgeç")
                }
            }
        )
    }

    val avgConsumptionText = trip.avgConsumptionL100?.let { "%.1f L/100km".format(it) } ?: "—"
    val distanceText = "%.2f km".format(trip.distanceKm)
    val avgTotalText = "%.1f km/sa".format(trip.avgSpeedTotalKmh)
    val avgMovingText = "%.1f km/sa".format(trip.avgSpeedMovingKmh)
    val fuelText = "%.2f L".format(trip.fuelUsedLiters)
    val maxCoolantText = trip.maxCoolantTempC?.let { "$it °C" } ?: "—"

    TranslucentCard(
        opacity = cardOpacity,
        modifier = modifier.fillMaxWidth()
    ) {
        // Header row: name + badges + delete
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = trip.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (trip.isActive) {
                    Text(
                        text = "AKTİF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = FiestaBg,
                        modifier = Modifier
                            .background(FiestaHealthy, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (trip.isSimulated) {
                    Text(
                        text = "DENEME",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = FiestaBg,
                        modifier = Modifier
                            .background(FiestaWarning, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            IconButton(
                onClick = { confirmDelete = true },
                modifier = Modifier.testTag("delete_trip_${trip.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Yolculuk sayacını sil",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Primary 2x2 readout grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TripStatBox(
                label = "Mesafe (yaklaşık)",
                value = distanceText,
                modifier = Modifier.weight(1f)
            )
            TripStatBox(
                label = "Ort. Tüketim (${trip.fuelMethod})",
                value = avgConsumptionText,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TripStatBox(
                label = "Ort. Hız (Toplam)",
                value = avgTotalText,
                modifier = Modifier.weight(1f)
            )
            TripStatBox(
                label = "En Yüksek Hız",
                value = "${trip.maxSpeedKmh} km/sa",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        Spacer(modifier = Modifier.height(6.dp))

        // Secondary compact summary rows
        CompactInfoRow("Ort. Hız (Hareket)", avgMovingText)
        CompactInfoRow("Kullanılan Yakıt", "$fuelText (${trip.fuelMethod} · ×%.2f)".format(trip.calibrationFactor))
        if (fuelPriceTlPerLiter > 0.0 && trip.fuelUsedLiters > 0.0) {
            val costTl = trip.fuelUsedLiters * fuelPriceTlPerLiter
            CompactInfoRow("Yaklaşık Maliyet", "%.2f TL (%.2f TL/L)".format(costTl, fuelPriceTlPerLiter))
        }
        CompactInfoRow(
            "Süre / Rölanti",
            "${ObdPidCatalog.formatDuration(trip.totalDurationSec.toInt())} / ${ObdPidCatalog.formatDuration(trip.idleDurationSec.toInt())}"
        )
        CompactInfoRow("En Yüksek Hararet", maxCoolantText)

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (trip.isActive) {
                OutlinedButton(
                    onClick = { onStop(trip.id) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stop_trip_${trip.id}")
                ) {
                    Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Durdur")
                }
            } else {
                OutlinedButton(
                    onClick = { onActivate(trip) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("start_trip_${trip.id}")
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Devam Et")
                }
            }
            OutlinedButton(
                onClick = { onReset(trip.id) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("reset_trip_${trip.id}")
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sıfırla")
            }
        }
    }
}

@Composable
fun DailySummariesCard(
    summaries: List<DailySummaryEntity>,
    cardOpacity: Float,
    modifier: Modifier = Modifier
) {
    if (summaries.isEmpty()) return

    TranslucentCard(
        opacity = cardOpacity,
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = "Günlük Özetler",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        summaries.take(7).forEachIndexed { idx, day ->
            val cons = day.avgConsumptionL100?.let { "%.1f L/100".format(it) } ?: "—"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = day.dateKey,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "En yüksek: ${day.maxSpeedKmh} km/sa · Süre: ${ObdPidCatalog.formatDuration(day.totalDurationSec.toInt())}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "%.2f km".format(day.distanceKm),
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = cons,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (idx < summaries.take(7).lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            }
        }
    }
}

@Composable
private fun TripStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CompactInfoRow(label: String, value: String) {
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
