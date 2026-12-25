package com.example.ui.screens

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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import com.example.obd.CommandValidationResult
import com.example.obd.CustomPidDefinition
import com.example.obd.CustomPidFormula
import com.example.obd.CustomPidValidator
import com.example.obd.ExperimentalPidReadout
import com.example.obd.ExperimentalResponseParser
import com.example.obd.QuickProbeResult
import com.example.settings.CustomPidConfig
import com.example.ui.components.TranslucentCard
import com.example.ui.theme.FiestaDanger
import com.example.ui.theme.FiestaHealthy
import com.example.ui.theme.FiestaWarning
import com.example.ui.theme.MonoFontFamily
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExperimentalPidSection(
    config: CustomPidConfig,
    readouts: Map<String, ExperimentalPidReadout>,
    quickProbeResult: QuickProbeResult?,
    isConnected: Boolean,
    isBusy: Boolean,
    statusMessage: String?,
    cardOpacity: Float,
    onToggleExperimental: (Boolean) -> Unit,
    onSaveCustomPid: (CustomPidDefinition) -> Unit,
    onDeleteCustomPid: (String) -> Unit,
    onToggleCustomPid: (String, Boolean) -> Unit,
    onLoadStandardExamples: () -> Unit,
    onProbeAll: () -> Unit,
    onProbeSingle: (CustomPidDefinition) -> Unit,
    onQuickProbe: (String) -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var quickCommand by remember { mutableStateOf("22F405") }

    if (showAddDialog) {
        AddCustomPidDialog(
            onDismiss = { showAddDialog = false },
            onSave = { def ->
                onSaveCustomPid(def)
                showAddDialog = false
            }
        )
    }

    TranslucentCard(
        opacity = cardOpacity,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Science,
                    contentDescription = null,
                    tint = FiestaWarning,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Deneysel Mod 22 ve Özel Ölçüm Kodları",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Salt okunur (Mod 01 / 09 / 22)",
                        style = MaterialTheme.typography.labelSmall,
                        color = FiestaWarning
                    )
                }
            }
            Switch(
                checked = config.experimentalEnabled,
                onCheckedChange = onToggleExperimental,
                modifier = Modifier.testTag("experimental_mode_switch")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            shape = MaterialTheme.shapes.small,
            color = FiestaWarning.copy(alpha = 0.12f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = FiestaWarning,
                    modifier = Modifier
                        .size(18.dp)
                        .padding(top = 1.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Yalnızca salt okunur sorgular gönderilir (yazma, silme ve AT komutları engellenir). 2011 Fiesta 1.4 TDCi Euro 4'te Mod 22 desteği sınırlı olabilir; uydurma Ford kodları eklenmemiştir.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (!config.experimentalEnabled) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Özel ölçüm kodu oluşturmak veya Mod 22 denemesi yapmak için yukarıdaki anahtarı aç.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@TranslucentCard
        }

        if (statusMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = FiestaHealthy,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismissMessage) {
                    Text("Tamam")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_custom_pid_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Özel Kod")
            }
            OutlinedButton(
                onClick = onProbeAll,
                enabled = isConnected && !isBusy && config.definitions.any { it.isEnabled },
                modifier = Modifier.testTag("probe_custom_pids_button")
            ) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isBusy) "Okunuyor…" else "Tümünü Oku")
            }
            OutlinedButton(
                onClick = onLoadStandardExamples,
                modifier = Modifier.testTag("load_f4_examples_button")
            ) {
                Text("22F4xx Örnekleri")
            }
        }

        // Quick read-only command probe
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Hızlı Salt Okunur Komut Testi",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        val quickValidation = remember(quickCommand) {
            CustomPidValidator.validateReadOnlyCommand(quickCommand)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = quickCommand,
                onValueChange = { quickCommand = it.uppercase().take(8) },
                label = { Text("Komut (örn. 22F405)") },
                singleLine = true,
                isError = quickCommand.isNotBlank() && quickValidation is CommandValidationResult.Invalid,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_probe_input")
            )
            Button(
                onClick = { onQuickProbe(quickCommand) },
                enabled = isConnected && !isBusy && quickValidation is CommandValidationResult.Valid,
                modifier = Modifier.testTag("quick_probe_button")
            ) {
                Text("Test")
            }
        }
        if (quickCommand.isNotBlank() && quickValidation is CommandValidationResult.Invalid) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = quickValidation.reasonTr,
                style = MaterialTheme.typography.labelSmall,
                color = FiestaDanger
            )
        }
        if (quickProbeResult != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    val simTag = if (quickProbeResult.isSimulated) " [DENEME]" else ""
                    Text(
                        text = "${quickProbeResult.command}$simTag → ${quickProbeResult.statusText}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (quickProbeResult.isError) FiestaWarning else FiestaHealthy
                    )
                    Text(
                        text = "Ham yanıt: ${quickProbeResult.rawHex.ifBlank { "—" }}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (quickProbeResult.dataBytes.isNotEmpty()) {
                        Text(
                            text = "Veri değerleri: ${ExperimentalResponseParser.formatBytesPreview(quickProbeResult.dataBytes)}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Custom PID list
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        Spacer(modifier = Modifier.height(8.dp))
        if (config.definitions.isEmpty()) {
            Text(
                text = "Henüz kayıtlı özel ölçüm kodu yok. “22F4xx Örnekleri” ile standart deneysel örnekleri yükleyebilir veya kendi kodunu ekleyebilirsin.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            config.definitions.forEachIndexed { idx, def ->
                val readout = readouts[def.id]
                CustomPidRow(
                    def = def,
                    readout = readout,
                    canProbe = isConnected && !isBusy,
                    onToggle = { enabled -> onToggleCustomPid(def.id, enabled) },
                    onProbe = { onProbeSingle(def) },
                    onDelete = { onDeleteCustomPid(def.id) }
                )
                if (idx < config.definitions.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                }
            }
        }
    }
}

@Composable
private fun CustomPidRow(
    def: CustomPidDefinition,
    readout: ExperimentalPidReadout?,
    canProbe: Boolean,
    onToggle: (Boolean) -> Unit,
    onProbe: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = def.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${def.command} · ${def.formula}" + if (def.unit.isNotBlank()) " [${def.unit}]" else "",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            if (readout != null) {
                val valueStr = readout.computedValue?.let {
                    CustomPidFormula.formatValue(it) + if (def.unit.isNotBlank()) " ${def.unit}" else ""
                } ?: if (readout.isError) "Hata" else "—"
                Text(
                    text = valueStr,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (readout.isError) FiestaWarning else FiestaHealthy
                )
            }
        }
        if (readout != null) {
            val simTag = if (readout.isSimulated) "[DENEME] " else ""
            Text(
                text = "${simTag}${readout.statusText} · Ham yanıt: ${readout.rawHex.ifBlank { "—" }}" +
                    if (readout.dataBytes.isNotEmpty()) " (${ExperimentalResponseParser.formatBytesPreview(readout.dataBytes)})" else "",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (!def.note.isNullOrBlank()) {
            Text(
                text = def.note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = def.isEnabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("toggle_pid_${def.command.lowercase()}")
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (def.isEnabled) "Aktif" else "Pasif",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onProbe,
                    enabled = canProbe,
                    modifier = Modifier.testTag("probe_pid_${def.command.lowercase()}")
                ) {
                    Text("Oku")
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_pid_${def.command.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "${def.name} sil",
                        tint = FiestaDanger,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AddCustomPidDialog(
    onDismiss: () -> Unit,
    onSave: (CustomPidDefinition) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var command by remember { mutableStateOf("22") }
    var formula by remember { mutableStateOf("A") }
    var unit by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val cmdValidation = remember(command) { CustomPidValidator.validateReadOnlyCommand(command) }
    val formulaError = remember(formula) { CustomPidFormula.validate(formula) }
    val previewVal = remember(formula, formulaError) {
        if (formulaError == null) {
            CustomPidFormula.evaluate(formula, listOf(128, 0, 0, 0))
        } else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Özel Ölçüm Kodu Ekle (Salt Okunur)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(36) },
                    label = { Text("Ad") },
                    placeholder = { Text("Örn. Yakıt Sıcaklığı") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_pid_name_input")
                )
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it.uppercase().take(8) },
                    label = { Text("Komut (Mod 01 / 09 / 22)") },
                    placeholder = { Text("22F405") },
                    singleLine = true,
                    isError = command.isNotBlank() && cmdValidation is CommandValidationResult.Invalid,
                    supportingText = if (command.isNotBlank() && cmdValidation is CommandValidationResult.Invalid) {
                        { Text(cmdValidation.reasonTr) }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_pid_command_input")
                )
                OutlinedTextField(
                    value = formula,
                    onValueChange = { formula = it.take(64) },
                    label = { Text("Formül (A, B, C, D)") },
                    placeholder = { Text("(A*256+B)/100") },
                    singleLine = true,
                    isError = formulaError != null,
                    supportingText = {
                        when {
                            formulaError != null -> Text(formulaError)
                            previewVal != null -> Text("Örnek önizleme (A=128, B=0): ${CustomPidFormula.formatValue(previewVal)}")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_pid_formula_input")
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it.take(16) },
                    label = { Text("Birim (isteğe bağlı)") },
                    placeholder = { Text("°C, bar, %, mg/str") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_pid_unit_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(60) },
                    label = { Text("Not (isteğe bağlı)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_pid_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val valid = cmdValidation as? CommandValidationResult.Valid ?: return@Button
                    val safeName = name.trim().ifEmpty { "Ölçüm kodu ${valid.normalizedCommand}" }
                    onSave(
                        CustomPidDefinition(
                            id = "pid_${UUID.randomUUID().toString().take(8)}",
                            name = safeName,
                            command = valid.normalizedCommand,
                            unit = unit.trim(),
                            formula = formula.trim(),
                            isEnabled = true,
                            isExperimental = true,
                            note = note.trim().ifEmpty { "Kullanıcı tanımlı (Deneysel)" }
                        )
                    )
                },
                enabled = cmdValidation is CommandValidationResult.Valid && formulaError == null,
                modifier = Modifier.testTag("save_custom_pid_button")
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        }
    )
}
