package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.obd.ConnectionState
import com.example.obd.LiveTelemetry
import com.example.settings.ActiveAlert
import com.example.settings.AppearanceSettings
import com.example.settings.DashboardConfig
import com.example.settings.DashboardMetricKey
import com.example.settings.DashboardPage
import com.example.settings.DashboardSlotConfig
import com.example.settings.resolveMetricReadout
import com.example.ui.components.ActiveAlertsBanner
import com.example.ui.components.BottomFuelBar
import com.example.ui.components.CockpitPageBar
import com.example.ui.components.EditableMetricPod
import com.example.ui.components.PodSide
import com.example.ui.components.RpmPillIndicator
import com.example.ui.components.SlotEditorDialog
import com.example.ui.components.TachometerCenterCluster
import com.example.ui.components.TopCockpitFrame
import com.example.ui.theme.FiestaNeonCyan
import kotlin.math.roundToInt

/**
 * Editable Fiesta Mk7 Cockpit Drive Screen (Stage 6).
 * Preserves the signature tachometer + blue Fiesta front visual while allowing
 * per-page (Şehir / Uzun Yol / Teknik), per-orientation (Portrait / Landscape)
 * customization across 4 pod styles, locked automatically while moving.
 */
@Composable
fun DriveScreen(
    settings: AppearanceSettings,
    dashboardConfig: DashboardConfig,
    connectionState: ConnectionState,
    telemetry: LiveTelemetry,
    activeAlerts: List<ActiveAlert>,
    metricHistory: Map<DashboardMetricKey, List<Float>>,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onOpenAppearance: () -> Unit,
    onSelectPage: (DashboardPage) -> Unit,
    onSaveSlot: (DashboardPage, Boolean, Int, DashboardSlotConfig) -> Unit,
    onMoveSlot: (DashboardPage, Boolean, Int, Int) -> Unit,
    onResetPage: (DashboardPage, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val waiting = stringResource(R.string.metric_waiting)
    val unsupportedShort = stringResource(R.string.metric_unsupported_short)
    val scanDone = telemetry.pidScanCompleted

    val isMoving = (telemetry.speedKmh ?: 0) > 0
    var isEditMode by rememberSaveable { mutableStateOf(false) }
    var editingSlotIndex by rememberSaveable { mutableStateOf<Int?>(null) }

    // Automatically lock edit mode whenever the car begins moving
    LaunchedEffect(isMoving) {
        if (isMoving && isEditMode) {
            isEditMode = false
            editingSlotIndex = null
        }
    }

    val speedText = when {
        telemetry.speedKmh != null -> telemetry.speedKmh.toString()
        scanDone && !telemetry.isPidSupported("0D") -> unsupportedShort
        else -> waiting
    }
    val rpmText = when {
        telemetry.rpm != null -> telemetry.rpm.roundToInt().toString()
        scanDone && !telemetry.isPidSupported("0C") -> unsupportedShort
        else -> waiting
    }
    val ambientText = when {
        telemetry.ambientTempC != null -> "${telemetry.ambientTempC} ${stringResource(R.string.unit_c)}"
        scanDone && !telemetry.isPidSupported("46") -> unsupportedShort
        else -> "$waiting ${stringResource(R.string.unit_c)}"
    }

    val fuelFrac = telemetry.fuelLevelPct?.let { (it / 100f).coerceIn(0f, 1f) }
    val fuelBarText = telemetry.fuelLevelPct?.let { "%${it.roundToInt()}" } ?: waiting

    val isSimulated = (connectionState is ConnectionState.Connected && connectionState.isSimulated) ||
        (connectionState is ConnectionState.Initializing && connectionState.isSimulated) ||
        (connectionState is ConnectionState.Connecting && connectionState.isSimulated) ||
        telemetry.isSimulated

    val statusText = when (connectionState) {
        is ConnectionState.Disconnected -> stringResource(R.string.status_disconnected)
        is ConnectionState.Connecting -> stringResource(R.string.status_connecting)
        is ConnectionState.Initializing -> stringResource(R.string.status_connecting)
        is ConnectionState.Connected -> if (connectionState.isSimulated) {
            stringResource(R.string.status_simulator_badge)
        } else {
            stringResource(R.string.status_connected)
        }
        is ConnectionState.Reconnecting -> stringResource(R.string.status_reconnecting)
        is ConnectionState.Error -> stringResource(R.string.status_disconnected)
    }

    val alertIds = remember(activeAlerts) { activeAlerts.map { it.id }.toSet() }
    val visibleAlerts = if (dashboardConfig.alerts.visualAlertsEnabled) activeAlerts else emptyList()

    fun isPodInAlert(metric: DashboardMetricKey): Boolean = when (metric) {
        DashboardMetricKey.COOLANT -> alertIds.contains("coolant_high")
        DashboardMetricKey.BATTERY_VOLTAGE -> alertIds.contains("voltage_low")
        else -> false
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isLandscapeWide = maxWidth > maxHeight && maxWidth >= 560.dp
        val slots = dashboardConfig.slotsFor(dashboardConfig.activePage, isLandscapeWide)

        if (isLandscapeWide) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                TopCockpitFrame(
                    ambientTempText = ambientText,
                    barOpacity = settings.barOpacity,
                    isFullscreen = isFullscreen,
                    onToggleFullscreen = onToggleFullscreen,
                    compact = false,
                    isSimulated = isSimulated
                )

                if (!isFullscreen || isEditMode || visibleAlerts.isNotEmpty()) {
                    CockpitPageBar(
                        activePage = dashboardConfig.activePage,
                        isEditMode = isEditMode,
                        isEditLockedWhileMoving = isMoving,
                        barOpacity = settings.barOpacity,
                        onSelectPage = onSelectPage,
                        onToggleEditMode = { if (!isMoving || isEditMode) isEditMode = !isEditMode },
                        onResetPage = { onResetPage(dashboardConfig.activePage, true) }
                    )
                }

                if (visibleAlerts.isNotEmpty()) {
                    ActiveAlertsBanner(alerts = visibleAlerts)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.30f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (idx in 0..2) {
                            val slot = slots[idx]
                            val readout = resolveMetricReadout(slot.metric, telemetry, waiting, unsupportedShort)
                            EditableMetricPod(
                                slotIndex = idx,
                                config = slot,
                                readout = readout,
                                history = metricHistory[slot.metric].orEmpty(),
                                side = PodSide.LEFT,
                                opacity = settings.cardOpacity,
                                isEditMode = isEditMode,
                                isAlertActive = isPodInAlert(slot.metric),
                                compact = false,
                                onEditClick = { editingSlotIndex = idx }
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.40f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        TachometerCenterCluster(
                            speedText = speedText,
                            rpmValue = telemetry.rpm,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                        RpmPillIndicator(
                            rpmText = rpmText,
                            opacity = settings.cardOpacity
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.30f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (idx in 3..5) {
                            val slot = slots[idx]
                            val readout = resolveMetricReadout(slot.metric, telemetry, waiting, unsupportedShort)
                            EditableMetricPod(
                                slotIndex = idx,
                                config = slot,
                                readout = readout,
                                history = metricHistory[slot.metric].orEmpty(),
                                side = PodSide.RIGHT,
                                opacity = settings.cardOpacity,
                                isEditMode = isEditMode,
                                isAlertActive = isPodInAlert(slot.metric),
                                compact = false,
                                onEditClick = { editingSlotIndex = idx }
                            )
                        }
                    }
                }

                BottomFuelBar(
                    fuelLevelFraction = fuelFrac,
                    rangeText = fuelBarText,
                    barOpacity = settings.barOpacity,
                    statusText = statusText,
                    onStatusClick = onOpenAppearance,
                    showStatusPill = true
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TopCockpitFrame(
                    ambientTempText = ambientText,
                    barOpacity = settings.barOpacity,
                    isFullscreen = isFullscreen,
                    onToggleFullscreen = onToggleFullscreen,
                    compact = true,
                    isSimulated = isSimulated
                )

                CockpitPageBar(
                    activePage = dashboardConfig.activePage,
                    isEditMode = isEditMode,
                    isEditLockedWhileMoving = isMoving,
                    barOpacity = settings.barOpacity,
                    onSelectPage = onSelectPage,
                    onToggleEditMode = { if (!isMoving || isEditMode) isEditMode = !isEditMode },
                    onResetPage = { onResetPage(dashboardConfig.activePage, false) }
                )

                if (isEditMode) {
                    Text(
                        text = stringResource(R.string.drive_edit_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = FiestaNeonCyan,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }

                if (visibleAlerts.isNotEmpty()) {
                    ActiveAlertsBanner(alerts = visibleAlerts)
                }

                Spacer(modifier = Modifier.height(4.dp))

                TachometerCenterCluster(
                    speedText = speedText,
                    rpmValue = telemetry.rpm,
                    modifier = Modifier
                        .fillMaxWidth(0.90f)
                        .widthIn(max = 350.dp)
                )

                RpmPillIndicator(
                    rpmText = rpmText,
                    opacity = settings.cardOpacity,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (rowIdx in 0..2) {
                        val leftIdx = rowIdx * 2
                        val rightIdx = leftIdx + 1
                        val leftSlot = slots[leftIdx]
                        val rightSlot = slots[rightIdx]
                        val leftReadout = resolveMetricReadout(leftSlot.metric, telemetry, waiting, unsupportedShort)
                        val rightReadout = resolveMetricReadout(rightSlot.metric, telemetry, waiting, unsupportedShort)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            EditableMetricPod(
                                slotIndex = leftIdx,
                                config = leftSlot,
                                readout = leftReadout,
                                history = metricHistory[leftSlot.metric].orEmpty(),
                                side = PodSide.FLAT,
                                opacity = settings.cardOpacity,
                                isEditMode = isEditMode,
                                isAlertActive = isPodInAlert(leftSlot.metric),
                                compact = true,
                                onEditClick = { editingSlotIndex = leftIdx },
                                modifier = Modifier.weight(1f)
                            )
                            EditableMetricPod(
                                slotIndex = rightIdx,
                                config = rightSlot,
                                readout = rightReadout,
                                history = metricHistory[rightSlot.metric].orEmpty(),
                                side = PodSide.FLAT,
                                opacity = settings.cardOpacity,
                                isEditMode = isEditMode,
                                isAlertActive = isPodInAlert(rightSlot.metric),
                                compact = true,
                                onEditClick = { editingSlotIndex = rightIdx },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                BottomFuelBar(
                    fuelLevelFraction = fuelFrac,
                    rangeText = fuelBarText,
                    barOpacity = settings.barOpacity,
                    statusText = statusText,
                    onStatusClick = onOpenAppearance,
                    showStatusPill = true
                )
            }
        }

        val editIdx = editingSlotIndex
        if (editIdx != null && editIdx in slots.indices) {
            SlotEditorDialog(
                slotIndex = editIdx,
                current = slots[editIdx],
                onDismiss = { editingSlotIndex = null },
                onSave = { updated ->
                    onSaveSlot(dashboardConfig.activePage, isLandscapeWide, editIdx, updated)
                    editingSlotIndex = null
                },
                onMoveSlot = { from, to ->
                    onMoveSlot(dashboardConfig.activePage, isLandscapeWide, from, to)
                }
            )
        }
    }
}
