package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.settings.DashboardMetricKey
import com.example.settings.DashboardSlotConfig
import com.example.settings.MetricReadout
import com.example.settings.PodAccentColor
import com.example.settings.PodStyle
import com.example.ui.theme.FiestaCardBase
import com.example.ui.theme.FiestaDanger
import com.example.ui.theme.FiestaHealthy
import com.example.ui.theme.FiestaNeonBlue
import com.example.ui.theme.FiestaNeonCyan
import com.example.ui.theme.FiestaTextPrimary
import com.example.ui.theme.FiestaTextSecondary
import com.example.ui.theme.FiestaTrackDark
import com.example.ui.theme.FiestaWarning
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.MonoFontFamily

fun accentToColor(accent: PodAccentColor): Color = when (accent) {
    PodAccentColor.CYAN -> FiestaNeonCyan
    PodAccentColor.BLUE -> FiestaNeonBlue
    PodAccentColor.GREEN -> FiestaHealthy
    PodAccentColor.AMBER -> FiestaWarning
    PodAccentColor.RED -> FiestaDanger
}

fun metricIconType(metric: DashboardMetricKey): PodIconType = when (metric) {
    DashboardMetricKey.COOLANT -> PodIconType.COOLANT
    DashboardMetricKey.INTAKE_TEMP -> PodIconType.INTAKE_TEMP
    DashboardMetricKey.TURBO_BOOST -> PodIconType.TURBO
    DashboardMetricKey.FUEL_CONSUMPTION -> PodIconType.FUEL
    DashboardMetricKey.MAP_PRESSURE -> PodIconType.MAP_PRESSURE
    DashboardMetricKey.OIL_TEMP -> PodIconType.OIL_TEMP
    DashboardMetricKey.BATTERY_VOLTAGE -> PodIconType.BATTERY
    DashboardMetricKey.ENGINE_LOAD -> PodIconType.ENGINE
    DashboardMetricKey.MAF -> PodIconType.AIRFLOW
    DashboardMetricKey.FUEL_RAIL -> PodIconType.PRESSURE
    DashboardMetricKey.EGR_CMD -> PodIconType.MAP_PRESSURE
    DashboardMetricKey.PEDAL -> PodIconType.PEDAL
    DashboardMetricKey.AMBIENT_TEMP -> PodIconType.AMBIENT
    DashboardMetricKey.TANK_LEVEL -> PodIconType.FUEL
    DashboardMetricKey.RUN_TIME -> PodIconType.TIMER
}

/**
 * Renders a customizable cockpit slot in one of 4 styles:
 * BAR (classic chamfered progress bar), BIG_NUMBER, MINI_GAUGE, or SPARKLINE.
 */
@Composable
fun EditableMetricPod(
    slotIndex: Int,
    config: DashboardSlotConfig,
    readout: MetricReadout,
    history: List<Float>,
    side: PodSide,
    opacity: Float,
    isEditMode: Boolean,
    isAlertActive: Boolean,
    compact: Boolean,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val baseAccent = if (isAlertActive) FiestaDanger else accentToColor(config.accent)
    val startPad = if (side == PodSide.RIGHT && !compact) 18.dp else 11.dp
    val endPad = if (side == PodSide.LEFT && !compact) 18.dp else 11.dp

    val podModifier = modifier
        .fillMaxWidth()
        .heightIn(min = 66.dp)
        .drawBehind {
            val path = buildPodPath(size, side, compact)
            drawPath(path, color = FiestaCardBase.copy(alpha = opacity))
            val glowAlpha = when {
                isAlertActive -> 0.50f
                isEditMode -> 0.42f
                else -> 0.25f
            }
            drawPath(
                path,
                color = baseAccent.copy(alpha = glowAlpha),
                style = Stroke(width = if (isAlertActive) 9f else 6.5f)
            )
            drawPath(
                path,
                brush = Brush.verticalGradient(
                    listOf(baseAccent.copy(alpha = 0.95f), FiestaNeonBlue.copy(alpha = 0.85f))
                ),
                style = Stroke(
                    width = if (isEditMode || isAlertActive) 3f else 2.2f,
                    pathEffect = if (isEditMode) PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f) else null
                )
            )
        }
        .let { m ->
            if (isEditMode) {
                m.clickable(onClick = onEditClick)
            } else {
                m
            }
        }
        .padding(
            start = startPad,
            end = endPad,
            top = if (compact) 8.dp else 7.dp,
            bottom = if (compact) 8.dp else 7.dp
        )
        .testTag("drive_pod_$slotIndex")

    Box(modifier = podModifier) {
        when (config.style) {
            PodStyle.BAR -> BarPodContent(config, readout, baseAccent, compact)
            PodStyle.BIG_NUMBER -> BigNumberPodContent(config, readout, baseAccent, compact)
            PodStyle.MINI_GAUGE -> MiniGaugePodContent(config, readout, baseAccent, compact)
            PodStyle.SPARKLINE -> SparklinePodContent(config, readout, history, baseAccent, compact)
        }

        if (isEditMode) {
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = "${config.metric.labelTr} düzenle",
                tint = baseAccent,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(15.dp)
            )
        }
    }
}

@Composable
private fun BarPodContent(
    config: DashboardSlotConfig,
    readout: MetricReadout,
    accent: Color,
    compact: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PodAutomotiveIcon(
                type = metricIconType(config.metric),
                tint = accent,
                modifier = Modifier.size(if (compact) 25.dp else 28.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = config.metric.labelTr,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = if (compact) 11.sp else 11.5.sp,
                    lineHeight = 13.sp,
                    color = FiestaTextPrimary.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = readout.valueText,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic,
                        fontSize = if (compact) 19.sp else 21.sp,
                        color = FiestaTextPrimary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = readout.unitText,
                        fontFamily = InterFontFamily,
                        fontSize = if (compact) 10.sp else 11.sp,
                        color = FiestaTextSecondary,
                        modifier = Modifier.padding(bottom = 2.dp),
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .background(FiestaTrackDark.copy(alpha = 0.85f), RoundedCornerShape(3.dp))
        ) {
            if (readout.progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(readout.progress)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(listOf(accent.copy(alpha = 0.7f), accent)),
                            RoundedCornerShape(3.dp)
                        )
                )
            }
        }
    }
}

@Composable
private fun BigNumberPodContent(
    config: DashboardSlotConfig,
    readout: MetricReadout,
    accent: Color,
    compact: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = config.metric.labelTr,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = if (compact) 11.sp else 11.5.sp,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = readout.valueText,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                fontSize = if (compact) 25.sp else 27.sp,
                lineHeight = 29.sp,
                color = FiestaTextPrimary
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = readout.unitText,
                style = MaterialTheme.typography.labelSmall,
                color = FiestaTextSecondary,
                modifier = Modifier.padding(bottom = 4.dp),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MiniGaugePodContent(
    config: DashboardSlotConfig,
    readout: MetricReadout,
    accent: Color,
    compact: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier.size(if (compact) 42.dp else 46.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val strokeW = 5.5f
                val inset = strokeW / 2f
                val arcSize = Size(size.width - strokeW, size.height - strokeW)
                drawArc(
                    color = FiestaTrackDark.copy(alpha = 0.9f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                if (readout.progress > 0f) {
                    drawArc(
                        color = accent,
                        startAngle = 135f,
                        sweepAngle = 270f * readout.progress,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }
            }
            Text(
                text = readout.valueText,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = FiestaTextPrimary,
                maxLines = 1
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = config.metric.labelTr,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = if (compact) 11.sp else 11.5.sp,
                color = FiestaTextPrimary.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = readout.unitText,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SparklinePodContent(
    config: DashboardSlotConfig,
    readout: MetricReadout,
    history: List<Float>,
    accent: Color,
    compact: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = config.metric.labelTr,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = if (compact) 10.5.sp else 11.sp,
                color = FiestaTextPrimary.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${readout.valueText} ${readout.unitText}",
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 12.sp else 13.sp,
                color = accent,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 22.dp else 24.dp)
        ) {
            val w = size.width
            val h = size.height
            drawLine(
                color = FiestaTrackDark.copy(alpha = 0.8f),
                start = Offset(0f, h),
                end = Offset(w, h),
                strokeWidth = 2f
            )
            if (history.size >= 2) {
                val minV = config.metric.minValue
                val range = (config.metric.maxValue - minV).coerceAtLeast(1f)
                val stepX = w / (history.size - 1).coerceAtLeast(1)
                val path = Path()
                history.forEachIndexed { idx, value ->
                    val x = idx * stepX
                    val norm = ((value - minV) / range).coerceIn(0f, 1f)
                    val y = h - (norm * (h - 4f)) - 2f
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = accent,
                    style = Stroke(width = 2.6f, cap = StrokeCap.Round)
                )
            }
        }
    }
}
