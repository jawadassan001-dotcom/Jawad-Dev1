package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.HudAlertRed
import com.example.ui.theme.HudBlueElectric
import com.example.ui.theme.HudCyanBright
import com.example.ui.theme.HudCyanCore
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun VoiceWaveformVisualizer(
    isListening: Boolean,
    isSpeaking: Boolean,
    isError: Boolean,
    rmsLevel: Float,
    modifier: Modifier = Modifier,
    height: Dp = 36.dp,
    barCount: Int = 27
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    isSpeaking -> 900
                    isListening -> 1100
                    else -> 2800
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f
        val gap = w / barCount
        val barWidth = (gap * 0.52f).coerceAtLeast(2.dp.toPx())
        val midIdx = (barCount - 1) / 2f

        for (i in 0 until barCount) {
            val distNorm = abs(i - midIdx) / midIdx.coerceAtLeast(1f)
            val envelope = (1f - distNorm * 0.72f).coerceAtLeast(0.16f)
            val wave = abs(sin((phase + i * 0.48f).toDouble())).toFloat()
            val amp = when {
                isSpeaking -> (0.28f + wave * 0.72f) * envelope
                isListening -> (0.20f + (rmsLevel * 0.55f + wave * 0.35f)) * envelope
                isError -> (0.18f + wave * 0.25f) * envelope
                else -> (0.12f + wave * 0.14f) * envelope
            }.coerceIn(0.08f, 1f)

            val barH = amp * h * 0.92f
            val x = i * gap + (gap - barWidth) / 2f
            val barColor = when {
                isError -> HudAlertRed
                isSpeaking -> HudCyanBright
                isListening -> if (amp > 0.55f) HudCyanBright else HudCyanCore
                else -> HudBlueElectric.copy(alpha = 0.65f)
            }

            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, midY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
