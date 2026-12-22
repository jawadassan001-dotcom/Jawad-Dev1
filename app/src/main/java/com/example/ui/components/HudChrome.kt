package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.HudBlueDeep
import com.example.ui.theme.HudBlueElectric
import com.example.ui.theme.HudCyanBright
import com.example.ui.theme.HudCyanCore
import com.example.ui.theme.HudDeepNavy
import com.example.ui.theme.HudGridLine
import com.example.ui.theme.HudPanelBg
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.HudVoidBlack
import com.example.ui.theme.OrbitronFontFamily
import kotlin.math.sin

@Composable
fun HudBackgroundLayer(modifier: Modifier = Modifier) {
    // Cached static deep-navy backdrop, tech grid, and chamfered border (recorded once per size)
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val bgBrush = Brush.radialGradient(
                    colors = listOf(Color(0xFF052042), HudDeepNavy, HudVoidBlack),
                    radius = (maxOf(w, h) * 0.72f).coerceAtLeast(300f)
                )
                val step = 44.dp.toPx()
                val inset = 8.dp.toPx()
                val bevel = 18.dp.toPx()
                val outerPath = Path().apply {
                    moveTo(inset + bevel, inset)
                    lineTo(w - inset - bevel, inset)
                    lineTo(w - inset, inset + bevel)
                    lineTo(w - inset, h - inset - bevel)
                    lineTo(w - inset - bevel, h - inset)
                    lineTo(inset + bevel, h - inset)
                    lineTo(inset, h - inset - bevel)
                    lineTo(inset, inset + bevel)
                    close()
                }
                val outerStroke = Stroke(width = 1.5.dp.toPx())
                onDrawBehind {
                    drawRect(brush = bgBrush)
                    var x = 0f
                    while (x < w) {
                        drawLine(
                            color = HudGridLine.copy(alpha = 0.22f),
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = 0.8f
                        )
                        x += step
                    }
                    var y = 0f
                    while (y < h) {
                        drawLine(
                            color = HudGridLine.copy(alpha = 0.22f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 0.8f
                        )
                        y += step
                    }
                    drawPath(
                        path = outerPath,
                        color = HudCyanCore.copy(alpha = 0.28f),
                        style = outerStroke
                    )
                }
            }
    ) {
        HudParticleOverlay()
    }
}

@Composable
private fun HudParticleOverlay() {
    val transition = rememberInfiniteTransition(label = "hud_particles")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_drift"
    )
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val particleCount = 16
        for (i in 0 until particleCount) {
            val seedX = ((i * 73) % 100) / 100f
            val seedY = ((i * 41 + 17) % 100) / 100f
            val px = ((seedX + drift * (0.06f + (i % 3) * 0.02f)) % 1f) * w
            val py = (seedY * h + sin(drift * Math.PI * 2 + i).toFloat() * 12f)
            val radius = (1.2f + (i % 3) * 0.7f).dp.toPx()
            val alpha = 0.14f + ((i % 4) * 0.07f)
            drawCircle(
                color = HudCyanBright.copy(alpha = alpha),
                radius = radius,
                center = Offset(px, py)
            )
        }
    }
}

@Composable
fun ChamferedHudPanel(
    modifier: Modifier = Modifier,
    borderColor: Color = HudCyanCore,
    fillColor: Color = HudPanelBg,
    bevelSize: Dp = 12.dp,
    contentPadding: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .drawWithCache {
                val b = bevelSize.toPx()
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(b, 0f)
                    lineTo(w - b, 0f)
                    lineTo(w, b)
                    lineTo(w, h - b)
                    lineTo(w - b, h)
                    lineTo(b, h)
                    lineTo(0f, h - b)
                    lineTo(0f, b)
                    close()
                }
                val glowStroke = Stroke(width = 3.5.dp.toPx())
                val crispStroke = Stroke(width = 1.4.dp.toPx())
                val accentLen = (w - 2 * b) * 0.24f
                val accentWidth = 2.4.dp.toPx()
                onDrawBehind {
                    drawPath(path = path, color = fillColor)
                    drawPath(path = path, color = borderColor.copy(alpha = 0.22f), style = glowStroke)
                    drawPath(path = path, color = borderColor.copy(alpha = 0.88f), style = crispStroke)
                    drawLine(
                        color = HudCyanBright.copy(alpha = 0.9f),
                        start = Offset(b, 0f),
                        end = Offset(b + accentLen, 0f),
                        strokeWidth = accentWidth
                    )
                    drawLine(
                        color = HudCyanBright.copy(alpha = 0.9f),
                        start = Offset(w - b - accentLen, h),
                        end = Offset(w - b, h),
                        strokeWidth = accentWidth
                    )
                }
            }
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun HudHeaderBanner(
    subtitle: String = "AI ASSISTANT ONLINE",
    accentColor: Color = HudCyanBright,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val wing = (w * 0.14f).coerceAtMost(48.dp.toPx())
                val path = Path().apply {
                    moveTo(wing, 0f)
                    lineTo(w - wing, 0f)
                    lineTo(w, h * 0.42f)
                    lineTo(w - wing * 0.8f, h)
                    lineTo(wing * 0.8f, h)
                    lineTo(0f, h * 0.42f)
                    close()
                }
                val fillBrush = Brush.verticalGradient(
                    listOf(HudBlueDeep.copy(alpha = 0.55f), HudPanelBg.copy(alpha = 0.9f))
                )
                val glowStroke = Stroke(width = 4.5.dp.toPx())
                val crispStroke = Stroke(width = 1.6.dp.toPx())
                val wingStroke = 2.dp.toPx()
                onDrawBehind {
                    drawPath(path = path, brush = fillBrush)
                    drawPath(path = path, color = accentColor.copy(alpha = 0.22f), style = glowStroke)
                    drawPath(path = path, color = accentColor.copy(alpha = 0.92f), style = crispStroke)
                    drawLine(
                        color = HudBlueElectric.copy(alpha = 0.7f),
                        start = Offset(0f, h * 0.42f),
                        end = Offset(wing * 0.5f, h * 0.42f),
                        strokeWidth = wingStroke
                    )
                    drawLine(
                        color = HudBlueElectric.copy(alpha = 0.7f),
                        start = Offset(w - wing * 0.5f, h * 0.42f),
                        end = Offset(w, h * 0.42f),
                        strokeWidth = wingStroke
                    )
                }
            }
            .padding(vertical = 8.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "JARVIS",
                fontFamily = OrbitronFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                letterSpacing = 7.sp,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = HudTextSecondary,
                letterSpacing = 2.2.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
