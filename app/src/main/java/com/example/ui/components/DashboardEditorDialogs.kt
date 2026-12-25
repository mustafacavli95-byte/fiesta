package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.settings.ActiveAlert
import com.example.settings.DashboardConfig
import com.example.settings.DashboardMetricKey
import com.example.settings.DashboardPage
import com.example.settings.DashboardSlotConfig
import com.example.settings.PodAccentColor
import com.example.settings.PodStyle
import com.example.ui.theme.FiestaDanger
import com.example.ui.theme.FiestaNeonCyan
import com.example.ui.theme.FiestaWarning

/**
 * Slim page switcher (Şehir / Uzun Yol / Teknik) + safe Edit/Lock button for the Drive screen.
 */
@Composable
fun CockpitPageBar(
    activePage: DashboardPage,
    isEditMode: Boolean,
    isEditLockedWhileMoving: Boolean,
    barOpacity: Float,
    onSelectPage: (DashboardPage) -> Unit,
    onToggleEditMode: () -> Unit,
    onResetPage: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DashboardPage.entries.forEach { page ->
                val selected = page == activePage
                Surface(
                    onClick = { onSelectPage(page) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = (barOpacity + 0.2f).coerceIn(0.45f, 1f))
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = (barOpacity * 0.85f).coerceIn(0.25f, 0.9f))
                    },
                    border = if (selected) BorderStroke(1.dp, FiestaNeonCyan.copy(alpha = 0.8f)) else null,
                    modifier = Modifier.testTag("drive_page_${page.key}")
                ) {
                    Text(
                        text = page.labelTr,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) FiestaNeonCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isEditMode) {
                IconButton(
                    onClick = onResetPage,
                    modifier = Modifier.testTag("drive_reset_page_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.drive_reset_page),
                        tint = FiestaWarning,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            IconButton(
                onClick = onToggleEditMode,
                enabled = !isEditLockedWhileMoving || isEditMode,
                modifier = Modifier.testTag("drive_edit_mode_button")
            ) {
                Icon(
                    imageVector = when {
                        isEditLockedWhileMoving && !isEditMode -> Icons.Outlined.Lock
                        isEditMode -> Icons.Outlined.Check
                        else -> Icons.Outlined.Edit
                    },
                    contentDescription = when {
                        isEditLockedWhileMoving -> stringResource(R.string.drive_edit_locked_desc)
                        isEditMode -> stringResource(R.string.drive_edit_done)
                        else -> stringResource(R.string.drive_edit_open)
                    },
                    tint = when {
                        isEditLockedWhileMoving && !isEditMode -> FiestaWarning
                        isEditMode -> FiestaNeonCyan
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun ActiveAlertsBanner(
    alerts: List<ActiveAlert>,
    modifier: Modifier = Modifier
) {
    if (alerts.isEmpty()) return
    val topAlert = alerts.first()
    val color = if (topAlert.isCritical) FiestaDanger else FiestaWarning
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("drive_active_alert_banner"),
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.22f),
        border = BorderStroke(1.2.dp, color.copy(alpha = 0.85f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = topAlert.titleTr + if (alerts.size > 1) " (+${alerts.size - 1})" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = color
                )
                Text(
                    text = topAlert.detailTr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SlotEditorDialog(
    slotIndex: Int,
    current: DashboardSlotConfig,
    onDismiss: () -> Unit,
    onSave: (DashboardSlotConfig) -> Unit,
    onMoveSlot: (Int, Int) -> Unit
) {
    var metric by remember(current) { mutableStateOf(current.metric) }
    var style by remember(current) { mutableStateOf(current.style) }
    var accent by remember(current) { mutableStateOf(current.accent) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "Kutu #${slotIndex + 1} Düzenle")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.drive_editor_move),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onMoveSlot(slotIndex, slotIndex - 1); onDismiss() },
                            enabled = slotIndex > 0,
                            modifier = Modifier.testTag("slot_move_prev_button")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Önceki konuma taşı", modifier = Modifier.size(16.dp))
                        }
                        OutlinedButton(
                            onClick = { onMoveSlot(slotIndex, slotIndex + 1); onDismiss() },
                            enabled = slotIndex < DashboardConfig.SLOT_COUNT - 1,
                            modifier = Modifier.testTag("slot_move_next_button")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Sonraki konuma taşı", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.drive_editor_style),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PodStyle.entries.forEach { option ->
                        FilterChip(
                            selected = style == option,
                            onClick = { style = option },
                            label = { Text(option.labelTr) },
                            modifier = Modifier.testTag("slot_style_${option.key}")
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.drive_editor_color),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PodAccentColor.entries.forEach { option ->
                        FilterChip(
                            selected = accent == option,
                            onClick = { accent = option },
                            label = { Text(option.labelTr) },
                            modifier = Modifier.testTag("slot_accent_${option.key}")
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.drive_editor_metric),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DashboardMetricKey.entries.forEach { option ->
                        FilterChip(
                            selected = metric == option,
                            onClick = { metric = option },
                            label = { Text(option.labelTr) },
                            modifier = Modifier.testTag("slot_metric_${option.key}")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(DashboardSlotConfig(metric, style, accent)) },
                modifier = Modifier.testTag("slot_editor_save_button")
            ) {
                Text(text = stringResource(R.string.drive_editor_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("slot_editor_cancel_button")
            ) {
                Text(text = stringResource(R.string.dtc_clear_cancel))
            }
        }
    )
}
