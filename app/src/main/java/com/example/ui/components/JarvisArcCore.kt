package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.data.model.JarvisCoreState
import com.example.ui.theme.HudAlertRed
import com.example.ui.theme.HudBlueDeep
import com.example.ui.theme.HudBlueElectric
import com.example.ui.theme.HudCyanBright
import com.example.ui.theme.HudCyanCore
import com.example.ui.theme.HudWhiteGlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val OUTER_SEGMENTS = listOf(
    0f to 52f, 68f to 26f, 110f to 62f,
    188f to 44f, 248f to 36f, 300f to 42f
)

@Composable
fun JarvisArcCore(
    coreState: JarvisCoreState,
    rmsLevel: Float,
    onCoreTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "arc_core")

    val slowAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (coreState) {
                    JarvisCoreState.THINKING, JarvisCoreState.CONNECTING_AI -> 4200
                    JarvisCoreState.SPEAKING, JarvisCoreState.GENERATING_VOICE -> 6500
                    JarvisCoreState.LISTENING -> 8000
                    JarvisCoreState.SLEEPING -> 28000
                    else -> 16000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "slow_angle"
    )

    val counterAngle by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (coreState) {
                    JarvisCoreState.THINKING, JarvisCoreState.CONNECTING_AI -> 3200
                    JarvisCoreState.SPEAKING, JarvisCoreState.GENERATING_VOICE -> 5000
                    else -> 12000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "counter_angle"
    )

    val pulse by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (coreState) {
                    JarvisCoreState.SPEAKING -> 320
                    JarvisCoreState.LISTENING -> 560
                    JarvisCoreState.ERROR -> 480
                    JarvisCoreState.SLEEPING -> 3000
                    else -> 1900
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val primaryColor = when (coreState) {
        JarvisCoreState.ERROR -> HudAlertRed
        JarvisCoreState.SLEEPING -> HudBlueDeep
        JarvisCoreState.SPEAKING -> HudWhiteGlow
        else -> HudCyanBright
    }

    val ringColor = when (coreState) {
        JarvisCoreState.ERROR -> HudAlertRed.copy(alpha = 0.85f)
        JarvisCoreState.SLEEPING -> HudBlueDeep.copy(alpha = 0.7f)
        else -> HudCyanCore
    }

    val secondaryColor = when (coreState) {
        JarvisCoreState.ERROR -> Color(0xFF8C1427)
        else -> HudBlueElectric
    }

    val coreScale = when (coreState) {
        JarvisCoreState.LISTENING -> 1f + rmsLevel * 0.08f + (pulse - 0.9f) * 0.35f
        JarvisCoreState.SPEAKING -> 1f + (pulse - 0.9f) * 0.65f
        JarvisCoreState.THINKING, JarvisCoreState.CONNECTING_AI -> 1f + (pulse - 0.9f) * 0.35f
        JarvisCoreState.SLEEPING -> 0.96f
        else -> 1f + (pulse - 0.9f) * 0.18f
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .testTag("jarvis_arc_core")
            .semantics { contentDescription = "JARVIS Core Status: ${coreState.statusLabel}. Tap to interact." }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCoreTap
            ),
        contentAlignment = Alignment.Center
    ) {
        // Layer 1: Cached ambient glow, horizontal lens flare, pedestal & static containment circles
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseR = size.minDimension * 0.46f
                    val glowBrush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = if (coreState == JarvisCoreState.SLEEPING) 0.18f else 0.42f),
                            secondaryColor.copy(alpha = if (coreState == JarvisCoreState.SLEEPING) 0.08f else 0.2f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = baseR * 1.22f
                    )
                    val flareBrush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, ringColor.copy(alpha = 0.62f), Color.Transparent),
                        startX = center.x - baseR * 1.12f,
                        endX = center.x + baseR * 1.12f
                    )
                    val pedestalBrush = Brush.radialGradient(
                        colors = listOf(ringColor.copy(alpha = 0.4f), Color.Transparent),
                        center = Offset(center.x, center.y + baseR * 0.95f),
                        radius = baseR * 0.55f
                    )
                    val outerRingStroke = Stroke(width = 2.6f)
                    val innerRingStroke = Stroke(width = baseR * 0.038f)

                    onDrawBehind {
                        drawCircle(brush = glowBrush, radius = baseR * 1.22f, center = center)
                        drawLine(
                            brush = flareBrush,
                            start = Offset(center.x - baseR * 1.12f, center.y),
                            end = Offset(center.x + baseR * 1.12f, center.y),
                            strokeWidth = 2.2f
                        )
                        drawOval(
                            brush = pedestalBrush,
                            topLeft = Offset(center.x - baseR * 0.55f, center.y + baseR * 0.88f),
                            size = Size(baseR * 1.1f, baseR * 0.14f)
                        )
                        drawCircle(
                            color = ringColor.copy(alpha = 0.85f),
                            radius = baseR * 0.62f,
                            center = center,
                            style = outerRingStroke
                        )
                        drawCircle(
                            color = secondaryColor.copy(alpha = 0.35f),
                            radius = baseR * 0.58f,
                            center = center,
                            style = innerRingStroke
                        )
                    }
                }
        )

        // Layer 2: GPU-rotated outer tick dial & segmented ring (cached draw commands!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = slowAngle }
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseR = size.minDimension * 0.46f
                    val tickCount = 60
                    val segR = baseR * 0.83f
                    val arcRect = Size(segR * 2, segR * 2)
                    val topLeft = Offset(center.x - segR, center.y - segR)
                    val heavyStroke = Stroke(width = baseR * 0.058f, cap = StrokeCap.Butt)
                    val thinStroke = Stroke(width = 2.2f, cap = StrokeCap.Butt)

                    val ticks = List(tickCount) { i ->
                        val angleRad = (i * (360f / tickCount)) * (PI / 180.0)
                        val major = i % 5 == 0
                        val inner = baseR * if (major) 0.92f else 0.955f
                        val outer = baseR
                        Triple(
                            Offset(center.x + (cos(angleRad) * inner).toFloat(), center.y + (sin(angleRad) * inner).toFloat()),
                            Offset(center.x + (cos(angleRad) * outer).toFloat(), center.y + (sin(angleRad) * outer).toFloat()),
                            major
                        )
                    }

                    onDrawBehind {
                        ticks.forEach { (start, end, major) ->
                            drawLine(
                                color = ringColor.copy(alpha = if (major) 0.72f else 0.32f),
                                start = start,
                                end = end,
                                strokeWidth = if (major) 2.4f else 1.2f
                            )
                        }
                        OUTER_SEGMENTS.forEach { (start, sweep) ->
                            drawArc(
                                color = secondaryColor.copy(alpha = 0.88f),
                                startAngle = start,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcRect,
                                style = heavyStroke
                            )
                            drawArc(
                                color = primaryColor.copy(alpha = 0.82f),
                                startAngle = start + 2f,
                                sweepAngle = sweep - 4f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcRect,
                                style = thinStroke
                            )
                        }
                    }
                }
        )

        // Layer 3: GPU-counter-rotated inner energy arcs
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = counterAngle }
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseR = size.minDimension * 0.46f
                    val midR = baseR * 0.70f
                    val topLeft = Offset(center.x - midR, center.y - midR)
                    val rect = Size(midR * 2, midR * 2)
                    val midStroke = Stroke(width = baseR * 0.03f, cap = StrokeCap.Butt)
                    onDrawBehind {
                        for (i in 0 until 4) {
                            drawArc(
                                color = ringColor.copy(alpha = 0.9f),
                                startAngle = i * 90f + 8f,
                                sweepAngle = 62f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = rect,
                                style = midStroke
                            )
                        }
                    }
                }
        )

        // Layer 4: Cached Stark-style inverted triangular Arc Reactor core scaled on GPU
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = coreScale
                    scaleY = coreScale
                }
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseR = size.minDimension * 0.46f

                    val outerVerts = triangleVertices(center, baseR * 0.49f)
                    val midVerts = triangleVertices(center, baseR * 0.35f)
                    val innerVerts = triangleVertices(center, baseR * 0.21f)

                    val outerTri = pathOf(outerVerts)
                    val midTri = pathOf(midVerts)
                    val innerTri = pathOf(innerVerts)

                    val outerFill = Brush.verticalGradient(
                        colors = listOf(secondaryColor.copy(alpha = 0.5f), HudBlueDeep.copy(alpha = 0.72f)),
                        startY = center.y - baseR * 0.5f,
                        endY = center.y + baseR * 0.5f
                    )
                    val innerFill = Brush.radialGradient(
                        colors = listOf(
                            if (coreState == JarvisCoreState.ERROR) HudAlertRed else HudWhiteGlow,
                            primaryColor.copy(alpha = 0.9f),
                            secondaryColor.copy(alpha = 0.6f)
                        ),
                        center = center,
                        radius = baseR * 0.24f
                    )
                    val outerGlowStroke = Stroke(width = baseR * 0.068f)
                    val outerLineStroke = Stroke(width = 3.2f)
                    val midGlowStroke = Stroke(width = baseR * 0.052f)
                    val midLineStroke = Stroke(width = 2.5f)
                    val innerLineStroke = Stroke(width = 2.2f)

                    onDrawBehind {
                        drawPath(path = outerTri, brush = outerFill)
                        drawPath(path = outerTri, color = ringColor.copy(alpha = 0.42f), style = outerGlowStroke)
                        drawPath(path = outerTri, color = primaryColor, style = outerLineStroke)

                        drawPath(path = midTri, color = secondaryColor.copy(alpha = 0.65f), style = midGlowStroke)
                        drawPath(path = midTri, color = primaryColor.copy(alpha = 0.95f), style = midLineStroke)

                        for (i in 0..2) {
                            drawLine(
                                color = primaryColor.copy(alpha = 0.85f),
                                start = outerVerts[i],
                                end = innerVerts[i],
                                strokeWidth = 3f
                            )
                        }

                        drawPath(path = innerTri, brush = innerFill)
                        drawPath(path = innerTri, color = HudWhiteGlow, style = innerLineStroke)
                        drawCircle(
                            color = if (coreState == JarvisCoreState.SLEEPING) primaryColor.copy(alpha = 0.35f) else HudWhiteGlow,
                            radius = baseR * 0.095f,
                            center = center
                        )
                    }
                }
        )
    }
}

private fun triangleVertices(center: Offset, radius: Float): List<Offset> = listOf(
    Offset(center.x - radius * 0.92f, center.y - radius * 0.56f),
    Offset(center.x + radius * 0.92f, center.y - radius * 0.56f),
    Offset(center.x, center.y + radius * 0.98f)
)

private fun pathOf(vertices: List<Offset>): Path = Path().apply {
    moveTo(vertices[0].x, vertices[0].y)
    lineTo(vertices[1].x, vertices[1].y)
    lineTo(vertices[2].x, vertices[2].y)
    close()
}
