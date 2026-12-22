package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SystemTelemetry
import com.example.ui.theme.HudAlertRed
import com.example.ui.theme.HudBlueDeep
import com.example.ui.theme.HudBlueElectric
import com.example.ui.theme.HudCyanBright
import com.example.ui.theme.HudCyanCore
import com.example.ui.theme.HudGridLine
import com.example.ui.theme.HudOnlineGreen
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.ShareTechMonoFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SystemStatusCard(
    telemetry: SystemTelemetry,
    modifier: Modifier = Modifier
) {
    ChamferedHudPanel(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (telemetry.networkConnected) HudOnlineGreen else HudAlertRed)
                )
                Text(
                    text = "SYSTEM STATUS",
                    style = MaterialTheme.typography.titleSmall,
                    color = HudTextPrimary
                )
            }
            TelemetryRow("CPU", "${telemetry.cpuPercent}%", HudTextPrimary)
            TelemetryRow("RAM", "${telemetry.ramPercent}%", HudTextPrimary)
            TelemetryRow("STORAGE", "${telemetry.storagePercent}%", HudTextPrimary)
            TelemetryRow(
                "NETWORK",
                if (telemetry.networkConnected) "CONNECTED" else "OFFLINE",
                if (telemetry.networkConnected) HudOnlineGreen else HudAlertRed
            )
        }
    }
}

@Composable
private fun TelemetryRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontFamily = ShareTechMonoFontFamily,
            fontSize = 11.sp,
            color = HudTextSecondary
        )
        Text(
            text = ": $value",
            fontFamily = ShareTechMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

@Composable
fun HolographicGlobe(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "globe")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "globe_spin"
    )

    Box(
        modifier = modifier.aspectRatio(1.15f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.40f

            // Ambient blue sphere glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(HudCyanCore.copy(alpha = 0.42f), HudBlueDeep.copy(alpha = 0.55f), Color.Transparent),
                    center = center,
                    radius = r * 1.15f
                ),
                radius = r * 1.15f,
                center = center
            )

            // Outer rim
            drawCircle(
                color = HudCyanBright.copy(alpha = 0.85f),
                radius = r,
                center = center,
                style = Stroke(width = 1.6.dp.toPx())
            )

            // Latitude ellipses
            listOf(-0.62f, -0.32f, 0f, 0.32f, 0.62f).forEach { lat ->
                val yOffset = lat * r
                val halfW = kotlin.math.sqrt((r * r - yOffset * yOffset).coerceAtLeast(0f))
                drawOval(
                    color = HudCyanCore.copy(alpha = 0.45f),
                    topLeft = Offset(center.x - halfW, center.y + yOffset - halfW * 0.16f),
                    size = Size(halfW * 2f, halfW * 0.32f),
                    style = Stroke(width = 1f)
                )
            }

            // Rotating longitude meridians
            for (i in 0 until 6) {
                val angle = ((spin + i * 30f) % 180f) * (PI / 180.0)
                val xScale = cos(angle).toFloat()
                val ovalW = (kotlin.math.abs(xScale) * r * 2f).coerceAtLeast(2f)
                drawOval(
                    color = HudCyanBright.copy(alpha = 0.35f + (1f - kotlin.math.abs(xScale)) * 0.25f),
                    topLeft = Offset(center.x - ovalW / 2f, center.y - r),
                    size = Size(ovalW, r * 2f),
                    style = Stroke(width = 1f)
                )
            }

            // Tilted orbital satellite rings
            rotate(degrees = -22f, pivot = center) {
                drawOval(
                    color = HudCyanCore.copy(alpha = 0.4f),
                    topLeft = Offset(center.x - r * 1.38f, center.y - r * 0.36f),
                    size = Size(r * 2.76f, r * 0.72f),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
            rotate(degrees = 18f, pivot = center) {
                drawOval(
                    color = HudBlueElectric.copy(alpha = 0.38f),
                    topLeft = Offset(center.x - r * 1.28f, center.y - r * 0.28f),
                    size = Size(r * 2.56f, r * 0.56f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }
    }
}

@Composable
fun LocationCard(locationLabel: String, modifier: Modifier = Modifier) {
    ChamferedHudPanel(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = "Location",
                    tint = HudCyanBright,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "LOCATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = HudTextSecondary
                    )
                    Text(
                        text = locationLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = HudTextPrimary
                    )
                }
            }
            if (locationLabel.contains("pakistan", ignoreCase = true)) {
                PakistanFlagBadge()
            }
        }
    }
}

@Composable
private fun PakistanFlagBadge() {
    Canvas(
        modifier = Modifier
            .width(34.dp)
            .height(22.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
    ) {
        drawRect(color = Color(0xFF01411C))
        drawRect(
            color = Color.White,
            topLeft = Offset.Zero,
            size = Size(size.width * 0.26f, size.height)
        )
        val cx = size.width * 0.63f
        val cy = size.height * 0.5f
        val r = size.height * 0.28f
        drawCircle(color = Color.White, radius = r, center = Offset(cx, cy))
        drawCircle(color = Color(0xFF01411C), radius = r * 0.85f, center = Offset(cx + r * 0.28f, cy - r * 0.14f))
        drawCircle(color = Color.White, radius = r * 0.20f, center = Offset(cx + r * 0.58f, cy - r * 0.34f))
    }
}

@Composable
fun LiveClockCard(modifier: Modifier = Modifier) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val date = remember(nowMs / 1000L) { Date(nowMs) }
    val timeText = remember(nowMs / 1000L) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(date)
    }
    val dateText = remember(nowMs / 60_000L) {
        SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()).format(date)
    }

    ChamferedHudPanel(modifier = modifier.fillMaxWidth()) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = "Clock",
                    tint = HudCyanBright,
                    modifier = Modifier.size(16.dp)
                )
                Text("TIME", style = MaterialTheme.typography.labelSmall, color = HudTextSecondary)
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = timeText,
                fontFamily = ShareTechMonoFontFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = HudTextPrimary
            )
            Text(
                text = dateText,
                fontFamily = ShareTechMonoFontFamily,
                fontSize = 11.sp,
                color = HudTextSecondary
            )
        }
    }
}

@Composable
fun PerformanceChartCard(history: List<Float>, modifier: Modifier = Modifier) {
    ChamferedHudPanel(modifier = modifier.fillMaxWidth()) {
        Column {
            Text(
                text = "PERFORMANCE",
                style = MaterialTheme.typography.titleSmall,
                color = HudTextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
            ) {
                val w = size.width
                val h = size.height
                // Grid lines
                for (i in 0..3) {
                    val y = h * (i / 3f)
                    drawLine(HudGridLine, Offset(0f, y), Offset(w, y), 1f)
                }
                for (i in 0..5) {
                    val x = w * (i / 5f)
                    drawLine(HudGridLine, Offset(x, 0f), Offset(x, h), 1f)
                }
                if (history.size < 2) return@Canvas
                val linePath = Path()
                val fillPath = Path()
                val stepX = w / (history.size - 1).coerceAtLeast(1)
                history.forEachIndexed { idx, value ->
                    val x = idx * stepX
                    val y = h - (value.coerceIn(0f, 100f) / 100f) * (h * 0.85f) - h * 0.05f
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, h)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(w, h)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(HudCyanBright.copy(alpha = 0.42f), Color.Transparent)
                    )
                )
                drawPath(
                    path = linePath,
                    color = HudCyanBright,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
    }
}

@Composable
fun TemperatureFanCard(
    temperatureCelsius: Float,
    fanPercent: Int,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "fan")
    val fanAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween((2600 - fanPercent * 14).coerceIn(700, 2600), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fan_spin"
    )

    ChamferedHudPanel(modifier = modifier.fillMaxWidth()) {
        Column {
            Text(
                text = "TEMPERATURE",
                style = MaterialTheme.typography.titleSmall,
                color = HudTextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = Icons.Filled.DeviceThermostat,
                        contentDescription = "Temperature",
                        tint = HudCyanBright,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.0f", temperatureCelsius)}°C",
                        fontFamily = ShareTechMonoFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = HudTextPrimary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Canvas(modifier = Modifier.size(28.dp)) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension * 0.45f
                        drawCircle(HudCyanCore.copy(alpha = 0.7f), r, c, style = Stroke(1.5.dp.toPx()))
                        rotate(fanAngle, c) {
                            for (i in 0..3) {
                                rotate(i * 90f, c) {
                                    drawArc(
                                        color = HudCyanBright,
                                        startAngle = 0f,
                                        sweepAngle = 50f,
                                        useCenter = true,
                                        topLeft = Offset(c.x - r * 0.8f, c.y - r * 0.8f),
                                        size = Size(r * 1.6f, r * 1.6f)
                                    )
                                }
                            }
                        }
                        drawCircle(HudTextPrimary, r * 0.18f, c)
                    }
                    Column {
                        Text("FAN", style = MaterialTheme.typography.labelSmall, color = HudTextSecondary)
                        Text(
                            "$fanPercent%",
                            fontFamily = ShareTechMonoFontFamily,
                            fontSize = 12.sp,
                            color = HudTextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NetworkSpeedCard(
    downloadMbps: Float,
    uploadMbps: Float,
    connected: Boolean,
    modifier: Modifier = Modifier
) {
    ChamferedHudPanel(modifier = modifier.fillMaxWidth()) {
        Column {
            Text(
                text = "NETWORK SPEED",
                style = MaterialTheme.typography.titleSmall,
                color = HudTextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.ArrowUpward, "Upload", tint = HudCyanBright, modifier = Modifier.size(14.dp))
                        Text(
                            text = "${String.format(Locale.US, "%.1f", uploadMbps)} Mbps",
                            fontFamily = ShareTechMonoFontFamily,
                            fontSize = 12.sp,
                            color = HudTextPrimary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.ArrowDownward, "Download", tint = HudCyanCore, modifier = Modifier.size(14.dp))
                        Text(
                            text = "${String.format(Locale.US, "%.1f", downloadMbps)} Mbps",
                            fontFamily = ShareTechMonoFontFamily,
                            fontSize = 12.sp,
                            color = HudTextPrimary
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                    val heights = listOf(8.dp, 13.dp, 18.dp, 24.dp, 30.dp)
                    val activeBars = when {
                        !connected -> 0
                        downloadMbps >= 10f -> 5
                        downloadMbps >= 4f -> 4
                        downloadMbps >= 1f -> 3
                        else -> 2
                    }
                    heights.forEachIndexed { idx, h ->
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .height(h)
                                .background(
                                    if (idx < activeBars) HudCyanBright else HudBlueDeep.copy(alpha = 0.55f)
                                )
                        )
                    }
                }
            }
        }
    }
}
