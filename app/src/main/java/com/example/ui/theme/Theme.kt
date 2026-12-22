package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val JarvisColorScheme = darkColorScheme(
    primary = HudCyanBright,
    onPrimary = HudVoidBlack,
    primaryContainer = HudBlueDeep,
    onPrimaryContainer = HudWhiteGlow,
    secondary = HudBlueElectric,
    onSecondary = HudVoidBlack,
    secondaryContainer = HudPanelBgElevated,
    onSecondaryContainer = HudCyanCore,
    tertiary = HudOnlineGreen,
    onTertiary = HudVoidBlack,
    background = HudVoidBlack,
    onBackground = HudTextPrimary,
    surface = HudDeepNavy,
    onSurface = HudTextPrimary,
    surfaceVariant = HudPanelBg,
    onSurfaceVariant = HudTextSecondary,
    outline = HudCyanCore,
    outlineVariant = HudGridLine,
    error = HudAlertRed,
    onError = HudWhiteGlow
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        typography = JarvisTypography,
        content = content
    )
}
