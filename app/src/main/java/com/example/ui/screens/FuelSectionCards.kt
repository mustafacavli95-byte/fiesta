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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.FuelFillUpEntity
import com.example.data.FuelMath
import com.example.data.FuelRealStats
import com.example.settings.FuelSettings
import com.example.ui.components.TranslucentCard
import com.example.ui.theme.FiestaBg
import com.example.ui.theme.FiestaDanger
import com.example.ui.theme.FiestaHealthy
import com.example.ui.theme.FiestaWarning
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Diesel consumption model, tank size (default 45L), calibration factor slider,
 * and automatic full-to-full calibration suggestion card.
 */
@Composable
fun FuelCalibrationCard(
    fuelSettings: FuelSettings,
    realStats: FuelRealStats,
    activeFuelMethod: String,
    cardOpacity: Float,
    onTankCapacityChange: (Double) -> Unit,
    onCalibrationFactorChange: (Double) -> Unit,
    onFuelPriceChange: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPriceDialog by remember { mutableStateOf(false) }
    var priceInput by remember(fuelSettings.fuelPriceTlPerLiter) {
        mutableStateOf(
            if (fuelSettings.fuelPriceTlPerLiter > 0.0) {
                "%.2f".format(Locale.US, fuelSettings.fuelPriceTlPerLiter)
            } else {
                ""
            }
        )
    }

    if (showPriceDialog) {
        AlertDialog(
            onDismissRequest = { showPriceDialog = false },
            title = { Text("Motorin Litre Fiyatı") },
            text = {
                OutlinedTextField(
                    value = priceInput,
                    onValueChange = { priceInput = it },
                    label = { Text("TL / Litre") },
                    placeholder = { Text("Örn. 46,50") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fuel_price_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = priceInput.replace(',', '.').toDoubleOrNull()
                        if (parsed != null && parsed >= 0.0) {
                            onFuelPriceChange(parsed)
                        }
                        showPriceDialog = false
                    },
                    modifier = Modifier.testTag("save_fuel_price_button")
                ) {
                    Text("Kaydet")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPriceDialog = false }) { Text("İptal") }
            }
        )
    }

    TranslucentCard(
        opacity = cardOpacity,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Dizel Yakıt Modeli ve Düzeltme Katsayısı",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Etkin yöntem: $activeFuelMethod. (015E yoksa Tahmini model kullanılır; Mod 22 denemeleri Canlı Veri sekmesinden yapılabilir.)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))
        FuelStatLine(
            "Gerçek tüketim (tam dolumlar arası)",
            realStats.overallRealL100?.let { "%.2f L/100km".format(it) } ?: "En az 2 tam dolum gerekir"
        )
        FuelStatLine(
            "Kilometre başı maliyet",
            realStats.overallCostPerKmTl?.let { "%.2f TL/km".format(it) } ?: "—"
        )
        FuelStatLine(
            "Motorin birim fiyatı",
            if (fuelSettings.fuelPriceTlPerLiter > 0.0) {
                "%.2f TL/L".format(fuelSettings.fuelPriceTlPerLiter)
            } else {
                "Girilmedi"
            }
        )

        val suggested = realStats.suggestedCalibrationFactor
        if (suggested != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        FiestaHealthy.copy(alpha = 0.14f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Önerilen katsayı: ×%.2f".format(suggested),
                    style = MaterialTheme.typography.labelLarge,
                    color = FiestaHealthy
                )
                OutlinedButton(
                    onClick = { onCalibrationFactorChange(suggested) },
                    modifier = Modifier.testTag("apply_suggested_factor_button")
                ) {
                    Text("Uygula")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Depo kapasitesi", style = MaterialTheme.typography.bodyMedium)
            Text(
                "${fuelSettings.tankCapacityLiters.roundToInt()} L",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = fuelSettings.tankCapacityLiters.toFloat(),
            onValueChange = { onTankCapacityChange(it.roundToInt().toDouble()) },
            valueRange = 25f..80f,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tank_capacity_slider")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Düzeltme katsayısı", style = MaterialTheme.typography.bodyMedium)
            Text(
                "×%.2f".format(fuelSettings.calibrationFactor),
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = fuelSettings.calibrationFactor.toFloat(),
            onValueChange = {
                val rounded = ((it * 100f).roundToInt() / 100.0)
                onCalibrationFactorChange(rounded)
            },
            valueRange = 0.50f..2.00f,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calibration_factor_slider")
        )

        Spacer(modifier = Modifier.height(6.dp))
        OutlinedButton(
            onClick = { showPriceDialog = true },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("edit_fuel_price_button")
        ) {
            Text("Litre Fiyatını Güncelle (TL)")
        }
    }
}

/**
 * Fuel fill-ups log card with Add Fill-Up dialog and full-to-full interval badges.
 */
@Composable
fun FuelFillUpsCard(
    fillUps: List<FuelFillUpEntity>,
    realStats: FuelRealStats,
    isSimulatedView: Boolean,
    cardOpacity: Float,
    onAddFillUp: (odometerKm: Double, liters: Double, totalCostTl: Double, isFullTank: Boolean, note: String?) -> Unit,
    onDeleteFillUp: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<FuelFillUpEntity?>(null) }

    if (showAddDialog) {
        AddFillUpDialog(
            lastOdometerKm = fillUps.firstOrNull()?.odometerKm,
            isSimulatedView = isSimulatedView,
            onDismiss = { showAddDialog = false },
            onConfirm = { odo, lit, cost, full, note ->
                onAddFillUp(odo, lit, cost, full, note)
                showAddDialog = false
            }
        )
    }

    deleteCandidate?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Dolum kaydı silinsin mi?") },
            text = { Text("%.0f km · %.2f L kaydı silinecek.".format(item.odometerKm, item.liters)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteFillUp(item.id)
                        deleteCandidate = null
                    }
                ) {
                    Text("Sil", color = FiestaDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Vazgeç") }
            }
        )
    }

    val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy", Locale.forLanguageTag("tr-TR")) }

    TranslucentCard(
        opacity = cardOpacity,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.LocalGasStation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Depo Dolumları",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_fillup_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Dolum Ekle")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        if (fillUps.isEmpty()) {
            Text(
                text = "İki tam dolum kaydettiğinde gerçek L/100km tüketim ve kalibrasyon katsayısı otomatik hesaplanır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            fillUps.forEachIndexed { idx, f ->
                val interval = realStats.intervalsByFillUpId[f.id]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "%.0f km".format(f.odometerKm),
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = dateFmt.format(Date(f.timestampMs)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (f.isFullTank) {
                                Text(
                                    text = "TAM",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = FiestaBg,
                                    modifier = Modifier
                                        .background(FiestaHealthy, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            text = "%.2f L · %.2f TL (%.2f TL/L)".format(f.liters, f.totalCostTl, f.pricePerLiterTl),
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (interval != null) {
                            Text(
                                text = "Gerçek: %.2f L/100km (%.0f km · %.2f TL/km)".format(
                                    interval.realConsumptionL100,
                                    interval.distanceKm,
                                    interval.costPerKmTl
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = FiestaHealthy
                            )
                        }
                        if (!f.note.isNullOrBlank()) {
                            Text(
                                text = f.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = { deleteCandidate = f },
                        modifier = Modifier.testTag("delete_fillup_${f.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Dolum kaydını sil",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (idx < fillUps.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                }
            }
        }
    }
}

@Composable
private fun AddFillUpDialog(
    lastOdometerKm: Double?,
    isSimulatedView: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Double, Double, Double, Boolean, String?) -> Unit
) {
    var odoText by remember { mutableStateOf("") }
    var litersText by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var isFullTank by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val parsedLiters = litersText.replace(',', '.').toDoubleOrNull()
    val parsedCost = costText.replace(',', '.').toDoubleOrNull()
    val unitPricePreview = if (parsedLiters != null && parsedLiters > 0 && parsedCost != null && parsedCost > 0) {
        "%.2f TL/L".format(parsedCost / parsedLiters)
    } else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isSimulatedView) "Dolum Ekle (Deneme Modu)" else "Yeni Depo Dolumu") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = odoText,
                    onValueChange = { odoText = it; errorText = null },
                    label = { Text("Kilometre sayacı (km)") },
                    placeholder = { Text(lastOdometerKm?.let { "Son: %.0f".format(it) } ?: "Örn. 142500") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fillup_odo_input")
                )
                OutlinedTextField(
                    value = litersText,
                    onValueChange = { litersText = it; errorText = null },
                    label = { Text("Alınan motorin (L)") },
                    placeholder = { Text("Örn. 38,4") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fillup_liters_input")
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it; errorText = null },
                    label = { Text("Toplam tutar (TL)") },
                    placeholder = { Text("Örn. 1785,00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fillup_cost_input")
                )
                if (unitPricePreview != null) {
                    Text(
                        text = "Birim fiyat: $unitPricePreview",
                        style = MaterialTheme.typography.labelSmall,
                        color = FiestaHealthy
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Depo tam dolduruldu", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = isFullTank,
                        onCheckedChange = { isFullTank = it },
                        modifier = Modifier.testTag("fillup_full_switch")
                    )
                }
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Not (isteğe bağlı)") },
                    placeholder = { Text("İstasyon, yol tipi vb.") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fillup_note_input")
                )
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = FiestaWarning
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val odo = odoText.replace(',', '.').toDoubleOrNull()
                    val lit = litersText.replace(',', '.').toDoubleOrNull()
                    val cost = costText.replace(',', '.').toDoubleOrNull() ?: 0.0
                    if (odo == null || odo <= 0.0 || lit == null || lit <= 0.0) {
                        errorText = "Geçerli km sayacı ve litre değeri gir."
                        return@Button
                    }
                    onConfirm(odo, lit, cost.coerceAtLeast(0.0), isFullTank, noteText)
                },
                modifier = Modifier.testTag("confirm_add_fillup_button")
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

@Composable
private fun FuelStatLine(label: String, value: String) {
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
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
