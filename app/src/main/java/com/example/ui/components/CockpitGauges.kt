package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.FiestaBg
import com.example.ui.theme.FiestaCardBase
import com.example.ui.theme.FiestaNeonBlue
import com.example.ui.theme.FiestaNeonCyan
import com.example.ui.theme.FiestaRedline
import com.example.ui.theme.FiestaTextPrimary
import com.example.ui.theme.FiestaTextSecondary
import com.example.ui.theme.FiestaTrackDark
import com.example.ui.theme.FiestaWarning
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class PodSide { LEFT, RIGHT, FLAT }

enum class PodIconType {
    COOLANT,
    INTAKE_TEMP,
    TURBO,
    FUEL,
    MAP_PRESSURE,
    OIL_TEMP,
    BATTERY,
    ENGINE,
    AIRFLOW,
    PRESSURE,
    PEDAL,
    AMBIENT,
    TIMER
}

@Composable
fun rememberCurrentClockText(): String {
    val formatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var text by remember { mutableStateOf(formatter.format(Date())) }
    LaunchedEffect(Unit) {
        while (true) {
            text = formatter.format(Date())
            delay(15_000L)
        }
    }
    return text
}

/**
 * Flowing neon-blue top bezel frame matching the Fiesta cockpit reference.
 */
@Composable
fun TopCockpitFrame(
    ambientTempText: String,
    barOpacity: Float,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    isSimulated: Boolean = false
) {
    val clockText = rememberCurrentClockText()
    val bezelAlpha = barOpacity.coerceIn(0.1f, 0.95f)
    val heightDp: Dp = if (compact) 48.dp else 46.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp)
            .drawBehind {
                val w = size.width
                val h = size.height
                val leftDipX = w * 0.20f
                val leftMidX = w * 0.27f
                val rightMidX = w * 0.73f
                val rightDipX = w * 0.80f

                // Translucent top header fill
                val bgPath = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w, 0f)
                    lineTo(w, h * 0.80f)
                    lineTo(rightDipX, h * 0.80f)
                    cubicTo(
                        rightMidX + w * 0.02f, h * 0.80f,
                        rightMidX + w * 0.01f, h * 0.42f,
                        rightMidX - w * 0.02f, h * 0.42f
                    )
                    lineTo(leftMidX + w * 0.02f, h * 0.42f)
                    cubicTo(
                        leftMidX - w * 0.01f, h * 0.42f,
                        leftMidX - w * 0.02f, h * 0.80f,
                        leftDipX, h * 0.80f
                    )
                    lineTo(0f, h * 0.80f)
                    close()
                }
                drawPath(bgPath, color = FiestaCardBase.copy(alpha = bezelAlpha))

                // Lower flowing neon contour line
                val contour = Path().apply {
                    moveTo(0f, h * 0.80f)
                    lineTo(leftDipX, h * 0.80f)
                    cubicTo(
                        leftMidX - w * 0.02f, h * 0.80f,
                        leftMidX - w * 0.01f, h * 0.42f,
                        leftMidX + w * 0.02f, h * 0.42f
                    )
                    lineTo(rightMidX - w * 0.02f, h * 0.42f)
                    cubicTo(
                        rightMidX + w * 0.01f, h * 0.42f,
                        rightMidX + w * 0.02f, h * 0.80f,
                        rightDipX, h * 0.80f
                    )
                    lineTo(w, h * 0.80f)
                }
                // Soft glow pass
                drawPath(
                    contour,
                    color = FiestaNeonBlue.copy(alpha = 0.35f),
                    style = Stroke(width = 7f, cap = StrokeCap.Round)
                )
                drawPath(
                    contour,
                    brush = Brush.horizontalGradient(
                        listOf(FiestaNeonBlue, FiestaNeonCyan, FiestaNeonBlue)
                    ),
                    style = Stroke(width = 2.6f, cap = StrokeCap.Round)
                )
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = clockText,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (compact) 16.sp else 17.sp,
                    color = FiestaTextPrimary,
                    letterSpacing = 0.5.sp
                )
                if (isSimulated) {
                    Text(
                        text = stringResource(R.string.status_simulator_badge),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = FiestaBg,
                        modifier = Modifier
                            .background(FiestaWarning, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("simulator_mode_badge")
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = ambientTempText,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = if (compact) 15.sp else 16.sp,
                    color = FiestaTextPrimary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.Thermostat,
                    contentDescription = null,
                    tint = FiestaTextPrimary,
                    modifier = Modifier.size(18.dp)
                )
                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier.testTag("toggle_fullscreen_button")
                ) {
                    Icon(
                        imageVector = if (isFullscreen) {
                            Icons.Rounded.FullscreenExit
                        } else {
                            Icons.Rounded.Fullscreen
                        },
                        contentDescription = stringResource(R.string.cd_fullscreen_toggle),
                        tint = FiestaNeonCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Chamfered neon-bordered telemetry pod matching the left/right angled gauges in the reference.
 */
@Composable
fun ChamferedMetricPod(
    label: String,
    value: String,
    unit: String,
    progress: Float,
    iconType: PodIconType,
    side: PodSide,
    opacity: Float,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val startPad = if (side == PodSide.RIGHT && !compact) 18.dp else 12.dp
    val endPad = if (side == PodSide.LEFT && !compact) 18.dp else 12.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val path = buildPodPath(size, side, compact)
                drawPath(path, color = FiestaCardBase.copy(alpha = opacity))
                // Outer subtle neon glow
                drawPath(
                    path,
                    color = FiestaNeonBlue.copy(alpha = 0.28f),
                    style = Stroke(width = 7f)
                )
                drawPath(
                    path,
                    brush = Brush.verticalGradient(
                        listOf(FiestaNeonCyan.copy(alpha = 0.92f), FiestaNeonBlue.copy(alpha = 0.9f))
                    ),
                    style = Stroke(width = 2.4f)
                )
            }
            .padding(
                start = startPad,
                end = endPad,
                top = if (compact) 10.dp else 9.dp,
                bottom = if (compact) 10.dp else 9.dp
            )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PodAutomotiveIcon(
                    type = iconType,
                    tint = FiestaNeonCyan,
                    modifier = Modifier.size(if (compact) 28.dp else 32.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = if (compact) 11.sp else 11.5.sp,
                        lineHeight = 14.sp,
                        color = FiestaTextPrimary.copy(alpha = 0.92f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = value,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Italic,
                            fontSize = if (compact) 19.sp else 21.sp,
                            color = FiestaTextPrimary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = unit,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = if (compact) 11.sp else 12.sp,
                            color = FiestaTextSecondary,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            // Horizontal neon progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(
                        color = FiestaTrackDark.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(3.dp)
                    )
            ) {
                if (clampedProgress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(clampedProgress)
                            .fillMaxHeight()
                            .background(
                                brush = Brush.horizontalGradient(
                                    listOf(FiestaNeonBlue, FiestaNeonCyan)
                                ),
                                shape = RoundedCornerShape(3.dp)
                            )
                    )
                }
            }
        }
    }
}

internal fun buildPodPath(size: Size, side: PodSide, compact: Boolean): Path {
    val w = size.width
    val h = size.height
    val c = if (compact) 14f else 18f
    val inset = if (compact) 0f else 22f
    return Path().apply {
        when (side) {
            PodSide.LEFT -> {
                moveTo(c, 0f)
                lineTo(w - inset - c, 0f)
                lineTo(w - inset, c)
                lineTo(w, h * 0.5f)
                lineTo(w - inset, h - c)
                lineTo(w - inset - c, h)
                lineTo(c, h)
                lineTo(0f, h - c)
                lineTo(0f, c)
                close()
            }
            PodSide.RIGHT -> {
                moveTo(inset + c, 0f)
                lineTo(w - c, 0f)
                lineTo(w, c)
                lineTo(w, h - c)
                lineTo(w - c, h)
                lineTo(inset + c, h)
                lineTo(inset, h - c)
                lineTo(0f, h * 0.5f)
                lineTo(inset, c)
                close()
            }
            PodSide.FLAT -> {
                moveTo(c, 0f)
                lineTo(w - c, 0f)
                lineTo(w, c)
                lineTo(w, h - c)
                lineTo(w - c, h)
                lineTo(c, h)
                lineTo(0f, h - c)
                lineTo(0f, c)
                close()
            }
        }
    }
}

/**
 * Custom crisp automotive line-art icons matching the glowing cyan pod symbols.
 */
@Composable
internal fun PodAutomotiveIcon(
    type: PodIconType,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.075f, cap = StrokeCap.Round)
        when (type) {
            PodIconType.COOLANT -> {
                // Thermometer bulb + stem + water waves
                drawLine(tint, Offset(w * 0.38f, h * 0.14f), Offset(w * 0.38f, h * 0.56f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
                drawCircle(tint, radius = w * 0.12f, center = Offset(w * 0.38f, h * 0.63f))
                drawLine(tint, Offset(w * 0.52f, h * 0.24f), Offset(w * 0.68f, h * 0.24f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.52f, h * 0.38f), Offset(w * 0.64f, h * 0.38f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
                drawWaveLine(tint, w, h, 0.80f)
            }
            PodIconType.INTAKE_TEMP -> {
                // Air thermometer + dual gentle waves
                drawLine(tint, Offset(w * 0.34f, h * 0.14f), Offset(w * 0.34f, h * 0.54f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                drawCircle(tint, radius = w * 0.10f, center = Offset(w * 0.34f, h * 0.60f))
                drawWaveLine(tint, w, h, 0.78f)
                drawLine(tint, Offset(w * 0.54f, h * 0.30f), Offset(w * 0.84f, h * 0.30f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.58f, h * 0.45f), Offset(w * 0.80f, h * 0.45f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
            }
            PodIconType.TURBO -> {
                // Turbocharger impeller ring & blades
                val c = Offset(w * 0.46f, h * 0.52f)
                drawCircle(tint, radius = w * 0.34f, center = c, style = stroke)
                drawCircle(tint, radius = w * 0.10f, center = c)
                for (i in 0 until 6) {
                    val ang = i * (PI / 3.0)
                    val x1 = c.x + (cos(ang) * w * 0.10f).toFloat()
                    val y1 = c.y + (sin(ang) * w * 0.10f).toFloat()
                    val x2 = c.x + (cos(ang + 0.35) * w * 0.30f).toFloat()
                    val y2 = c.y + (sin(ang + 0.35) * w * 0.30f).toFloat()
                    drawLine(tint, Offset(x1, y1), Offset(x2, y2), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                }
                // Outlet spout
                drawLine(tint, Offset(w * 0.46f, h * 0.18f), Offset(w * 0.88f, h * 0.18f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
            }
            PodIconType.FUEL -> {
                // Fuel dispenser pump
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.18f, h * 0.18f),
                    size = Size(w * 0.44f, h * 0.64f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke
                )
                drawRect(tint, Offset(w * 0.28f, h * 0.30f), Size(w * 0.24f, h * 0.16f))
                val hose = Path().apply {
                    moveTo(w * 0.62f, h * 0.34f)
                    lineTo(w * 0.78f, h * 0.34f)
                    lineTo(w * 0.78f, h * 0.72f)
                    lineTo(w * 0.86f, h * 0.72f)
                    lineTo(w * 0.86f, h * 0.26f)
                }
                drawPath(hose, tint, style = Stroke(width = w * 0.075f, cap = StrokeCap.Round))
            }
            PodIconType.MAP_PRESSURE -> {
                // Intake manifold runners
                val pipe = Path().apply {
                    moveTo(w * 0.14f, h * 0.70f)
                    lineTo(w * 0.14f, h * 0.42f)
                    cubicTo(w * 0.14f, h * 0.22f, w * 0.86f, h * 0.22f, w * 0.86f, h * 0.42f)
                    lineTo(w * 0.86f, h * 0.70f)
                }
                drawPath(pipe, tint, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round))
                drawLine(tint, Offset(w * 0.38f, h * 0.34f), Offset(w * 0.38f, h * 0.70f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.62f, h * 0.34f), Offset(w * 0.62f, h * 0.70f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.10f, h * 0.70f), Offset(w * 0.90f, h * 0.70f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
            }
            PodIconType.OIL_TEMP -> {
                // Classic oil can with drop
                val can = Path().apply {
                    moveTo(w * 0.18f, h * 0.56f)
                    lineTo(w * 0.64f, h * 0.56f)
                    lineTo(w * 0.82f, h * 0.38f)
                    lineTo(w * 0.86f, h * 0.42f)
                    lineTo(w * 0.66f, h * 0.68f)
                    lineTo(w * 0.22f, h * 0.68f)
                    close()
                }
                drawPath(can, tint, style = stroke)
                drawLine(tint, Offset(w * 0.38f, h * 0.46f), Offset(w * 0.52f, h * 0.46f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.18f, h * 0.56f), Offset(w * 0.08f, h * 0.42f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawCircle(tint, radius = w * 0.06f, center = Offset(w * 0.88f, h * 0.58f))
            }
            PodIconType.BATTERY -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.14f, h * 0.30f),
                    size = Size(w * 0.72f, h * 0.48f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke
                )
                drawRect(tint, Offset(w * 0.24f, h * 0.20f), Size(w * 0.16f, h * 0.10f))
                drawRect(tint, Offset(w * 0.60f, h * 0.20f), Size(w * 0.16f, h * 0.10f))
                drawLine(tint, Offset(w * 0.26f, h * 0.54f), Offset(w * 0.40f, h * 0.54f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.60f, h * 0.54f), Offset(w * 0.74f, h * 0.54f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.67f, h * 0.47f), Offset(w * 0.67f, h * 0.61f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
            }
            PodIconType.ENGINE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.20f, h * 0.32f),
                    size = Size(w * 0.60f, h * 0.40f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke
                )
                drawLine(tint, Offset(w * 0.36f, h * 0.20f), Offset(w * 0.64f, h * 0.20f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.20f), Offset(w * 0.50f, h * 0.32f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.10f, h * 0.52f), Offset(w * 0.20f, h * 0.52f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.80f, h * 0.46f), Offset(w * 0.90f, h * 0.46f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
            }
            PodIconType.AIRFLOW -> {
                drawWaveLine(tint, w, h, 0.34f)
                drawWaveLine(tint, w, h, 0.54f)
                drawWaveLine(tint, w, h, 0.74f)
            }
            PodIconType.PRESSURE -> {
                drawArc(
                    color = tint,
                    startAngle = 140f,
                    sweepAngle = 260f,
                    useCenter = false,
                    topLeft = Offset(w * 0.16f, h * 0.18f),
                    size = Size(w * 0.68f, h * 0.68f),
                    style = stroke
                )
                drawLine(tint, Offset(w * 0.50f, h * 0.54f), Offset(w * 0.72f, h * 0.34f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawCircle(tint, radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.54f))
            }
            PodIconType.PEDAL -> {
                drawLine(tint, Offset(w * 0.28f, h * 0.16f), Offset(w * 0.56f, h * 0.56f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.46f, h * 0.46f),
                    size = Size(w * 0.30f, h * 0.38f),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                    style = stroke
                )
            }
            PodIconType.AMBIENT -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.14f), Offset(w * 0.50f, h * 0.62f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
                drawCircle(tint, radius = w * 0.14f, center = Offset(w * 0.50f, h * 0.68f))
            }
            PodIconType.TIMER -> {
                drawCircle(tint, radius = w * 0.34f, center = Offset(w * 0.50f, h * 0.54f), style = stroke)
                drawLine(tint, Offset(w * 0.40f, h * 0.14f), Offset(w * 0.60f, h * 0.14f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.54f), Offset(w * 0.50f, h * 0.34f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.54f), Offset(w * 0.66f, h * 0.58f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
            }
        }
    }
}

private fun DrawScope.drawWaveLine(tint: Color, w: Float, h: Float, yFrac: Float) {
    val y = h * yFrac
    val wave = Path().apply {
        moveTo(w * 0.12f, y)
        quadraticTo(w * 0.26f, y - h * 0.07f, w * 0.40f, y)
        quadraticTo(w * 0.54f, y + h * 0.07f, w * 0.68f, y)
        quadraticTo(w * 0.80f, y - h * 0.05f, w * 0.88f, y)
    }
    drawPath(wave, tint, style = Stroke(width = w * 0.065f, cap = StrokeCap.Round))
}

/**
 * Center glowing circular tachometer (0..6 x1000 RPM) with redline, speed readout & blue Fiesta visual.
 */
@Composable
fun TachometerCenterCluster(
    speedText: String,
    rpmValue: Float?,
    modifier: Modifier = Modifier
) {
    val maxRpm = 6000f
    val clampedRpm by animateFloatAsState(
        targetValue = (rpmValue ?: 0f).coerceIn(0f, maxRpm),
        animationSpec = tween(durationMillis = 180),
        label = "rpm_needle_anim"
    )
    val startAngle = 150f
    val totalSweep = 240f
    val redlineStartFrac = 4500f / maxRpm

    Box(
        modifier = modifier.aspectRatio(1.06f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val diameter = min(size.width, size.height) * 0.94f
            val center = Offset(size.width / 2f, size.height * 0.53f)
            val radius = diameter / 2f
            val arcTopLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            // Subtle dark radial vignette inside the dial so Fiesta & speed pop over any photo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xD9030812), Color(0x88030812), Color.Transparent),
                    center = center,
                    radius = radius * 1.02f
                ),
                radius = radius * 1.02f,
                center = center
            )

            // Subtle perspective speed streaks beneath the car
            for (i in -2..2) {
                if (i == 0) continue
                val spread = i * radius * 0.34f
                drawLine(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, FiestaNeonBlue.copy(alpha = 0.55f))
                    ),
                    start = Offset(center.x + spread * 0.4f, center.y + radius * 0.40f),
                    end = Offset(center.x + spread * 1.25f, center.y + radius * 0.92f),
                    strokeWidth = if (i == -1 || i == 1) 4f else 2.2f,
                    cap = StrokeCap.Round
                )
            }

            // Outer glowing blue ring
            drawArc(
                color = FiestaNeonBlue.copy(alpha = 0.25f),
                startAngle = startAngle,
                sweepAngle = totalSweep * redlineStartFrac,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 18f, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    0f to FiestaNeonBlue,
                    0.5f to FiestaNeonCyan,
                    1f to FiestaNeonBlue,
                    center = center
                ),
                startAngle = startAngle,
                sweepAngle = totalSweep * redlineStartFrac,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 5.5f, cap = StrokeCap.Round)
            )

            // Redline zone (4500 -> 6000 rpm)
            val redStart = startAngle + totalSweep * redlineStartFrac
            val redSweep = totalSweep * (1f - redlineStartFrac)
            drawArc(
                color = FiestaRedline.copy(alpha = 0.35f),
                startAngle = redStart,
                sweepAngle = redSweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 22f, cap = StrokeCap.Butt)
            )
            drawArc(
                color = FiestaRedline,
                startAngle = redStart,
                sweepAngle = redSweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 6.5f, cap = StrokeCap.Butt)
            )

            // Faint inner concentric ring
            val innerR = radius * 0.85f
            drawArc(
                color = FiestaNeonBlue.copy(alpha = 0.28f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = Offset(center.x - innerR, center.y - innerR),
                size = Size(innerR * 2f, innerR * 2f),
                style = Stroke(width = 2f)
            )

            // Tick marks and 0..6 labels
            val tickPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textAlign = android.graphics.Paint.Align.CENTER
                typeface = android.graphics.Typeface.create(
                    android.graphics.Typeface.SANS_SERIF,
                    android.graphics.Typeface.BOLD_ITALIC
                )
            }
            val totalMinorTicks = 24 // 4 intervals per 1000 rpm
            for (i in 0..totalMinorTicks) {
                val frac = i / totalMinorTicks.toFloat()
                val deg = startAngle + totalSweep * frac
                val rad = deg * (PI / 180.0)
                val isMajor = i % 4 == 0
                val isRed = frac >= redlineStartFrac
                val tickColor = if (isRed) FiestaRedline else FiestaTextPrimary
                val outerTickR = radius * 0.96f
                val innerTickR = if (isMajor) radius * 0.82f else radius * 0.89f
                drawLine(
                    color = tickColor.copy(alpha = if (isMajor) 0.95f else 0.7f),
                    start = Offset(
                        center.x + (cos(rad) * innerTickR).toFloat(),
                        center.y + (sin(rad) * innerTickR).toFloat()
                    ),
                    end = Offset(
                        center.x + (cos(rad) * outerTickR).toFloat(),
                        center.y + (sin(rad) * outerTickR).toFloat()
                    ),
                    strokeWidth = if (isMajor) 4.2f else 2.2f,
                    cap = StrokeCap.Round
                )

                if (isMajor) {
                    val labelNum = (i / 4).toString()
                    val textR = radius * 0.70f
                    tickPaint.color = android.graphics.Color.WHITE
                    tickPaint.textSize = radius * 0.145f
                    drawContext.canvas.nativeCanvas.drawText(
                        labelNum,
                        center.x + (cos(rad) * textR).toFloat(),
                        center.y + (sin(rad) * textR).toFloat() + radius * 0.05f,
                        tickPaint
                    )
                }
            }

            // Glowing needle
            val needleFrac = (clampedRpm / maxRpm).coerceIn(0f, 1f)
            val needleDeg = startAngle + totalSweep * needleFrac
            val needleRad = needleDeg * (PI / 180.0)
            val nStart = Offset(
                center.x + (cos(needleRad) * (radius * 0.56f)).toFloat(),
                center.y + (sin(needleRad) * (radius * 0.56f)).toFloat()
            )
            val nEnd = Offset(
                center.x + (cos(needleRad) * (radius * 0.97f)).toFloat(),
                center.y + (sin(needleRad) * (radius * 0.97f)).toFloat()
            )
            val needleColor = if (needleFrac >= redlineStartFrac) FiestaRedline else FiestaNeonCyan
            drawLine(
                color = needleColor.copy(alpha = 0.45f),
                start = nStart,
                end = nEnd,
                strokeWidth = 14f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = FiestaTextPrimary,
                start = nStart,
                end = nEnd,
                strokeWidth = 4.5f,
                cap = StrokeCap.Round
            )
        }

        // Digital speed + Fiesta Mk7 front image inside the dial
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 18.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.weight(0.58f))
            Text(
                text = speedText,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                fontSize = 54.sp,
                lineHeight = 56.sp,
                color = FiestaTextPrimary
            )
            Text(
                text = stringResource(R.string.unit_kmh),
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontStyle = FontStyle.Italic,
                fontSize = 15.sp,
                color = FiestaTextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Image(
                painter = painterResource(id = R.drawable.fiesta_car_clean),
                contentDescription = stringResource(R.string.cd_fiesta_car),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.54f)
                    .weight(1.05f)
            )
            Spacer(modifier = Modifier.weight(0.12f))
        }
    }
}

/**
 * Center angled RPM pill (`Devir  <arc>  — rpm`).
 */
@Composable
fun RpmPillIndicator(
    rpmText: String,
    opacity: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .drawBehind {
                val w = size.width
                val h = size.height
                val slant = 20f
                val path = Path().apply {
                    moveTo(slant, 0f)
                    lineTo(w - slant, 0f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(path, FiestaCardBase.copy(alpha = opacity))
                drawPath(path, FiestaNeonBlue.copy(alpha = 0.30f), style = Stroke(width = 6f))
                drawPath(
                    path,
                    brush = Brush.horizontalGradient(listOf(FiestaNeonBlue, FiestaNeonCyan, FiestaNeonBlue)),
                    style = Stroke(width = 2.4f)
                )
            }
            .padding(horizontal = 24.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.metric_rpm),
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                color = FiestaTextSecondary
            )
            Canvas(modifier = Modifier.size(20.dp)) {
                drawArc(
                    color = FiestaNeonCyan,
                    startAngle = 140f,
                    sweepAngle = 210f,
                    useCenter = false,
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
                drawLine(
                    color = FiestaNeonCyan,
                    start = Offset(size.width / 2f, size.height * 0.65f),
                    end = Offset(size.width * 0.80f, size.height * 0.30f),
                    strokeWidth = 2.8f,
                    cap = StrokeCap.Round
                )
            }
            Text(
                text = rpmText,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                fontSize = 19.sp,
                color = FiestaTextPrimary
            )
            Text(
                text = stringResource(R.string.unit_rpm),
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                color = FiestaTextSecondary
            )
        }
    }
}

/**
 * Bottom fuel bar & status strip matching the glowing cockpit base rail.
 */
@Composable
fun BottomFuelBar(
    fuelLevelFraction: Float?,
    rangeText: String,
    barOpacity: Float,
    statusText: String,
    onStatusClick: () -> Unit,
    modifier: Modifier = Modifier,
    showStatusPill: Boolean = true
) {
    val activeSegments = fuelLevelFraction?.let { (it.coerceIn(0f, 1f) * 10).toInt() } ?: 0
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val w = size.width
                val h = size.height
                val topEdge = Path().apply {
                    moveTo(0f, h * 0.14f)
                    lineTo(w * 0.30f, h * 0.14f)
                    lineTo(w * 0.36f, h * 0.85f)
                    lineTo(w * 0.64f, h * 0.85f)
                    lineTo(w * 0.70f, h * 0.14f)
                    lineTo(w, h * 0.14f)
                }
                drawRect(
                    color = FiestaCardBase.copy(alpha = barOpacity.coerceIn(0.1f, 0.92f)),
                    topLeft = Offset(0f, h * 0.14f),
                    size = Size(w, h * 0.86f)
                )
                drawPath(topEdge, FiestaNeonBlue.copy(alpha = 0.30f), style = Stroke(width = 6f))
                drawPath(
                    topEdge,
                    brush = Brush.horizontalGradient(listOf(FiestaNeonBlue, FiestaNeonCyan, FiestaNeonBlue)),
                    style = Stroke(width = 2.4f)
                )
            }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.LocalGasStation,
                    contentDescription = null,
                    tint = FiestaTextPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.fuel_empty_label),
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = FiestaTextPrimary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(10) { idx ->
                        val filled = idx < activeSegments
                        val segColor = when {
                            !filled -> FiestaTrackDark.copy(alpha = 0.9f)
                            idx < 2 -> FiestaRedline
                            idx < 5 -> FiestaTextPrimary
                            else -> FiestaNeonCyan
                        }
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .height(10.dp)
                                .background(segColor, shape = RoundedCornerShape(1.5.dp))
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.fuel_full_label),
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = FiestaTextPrimary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (rangeText.startsWith("%") || rangeText == stringResource(R.string.metric_waiting)) {
                        rangeText
                    } else {
                        "$rangeText ${stringResource(R.string.unit_km)}"
                    },
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = FiestaTextPrimary
                )
            }

            if (showStatusPill) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = FiestaNeonCyan,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .background(
                            color = FiestaNeonBlue.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        )
                        .clickable(onClick = onStatusClick)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("cockpit_status_pill")
                )
            }
        }
    }
}
