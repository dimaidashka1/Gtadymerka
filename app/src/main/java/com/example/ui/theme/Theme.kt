package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DymerkaColorScheme = darkColorScheme(
    primary = SunsetGold,
    onPrimary = DeepNight,
    primaryContainer = SunsetAmber,
    onPrimaryContainer = DeepNight,
    secondary = SkyBlue,
    onSecondary = DeepNight,
    tertiary = RadarMint,
    onTertiary = DeepNight,
    background = DeepNight,
    onBackground = TextBright,
    surface = AsphaltDark,
    onSurface = TextBright,
    surfaceVariant = AsphaltCard,
    onSurfaceVariant = TextMuted,
    error = ActionCrimson,
    onError = TextBright,
    outline = OutlineSubtle,
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = DymerkaColorScheme,
        typography = Typography,
        content = content,
    )
}
