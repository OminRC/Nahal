package com.ominrc.scrlock.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val SaplingGreen = Color(0xFF2E7D32)
val SaplingGreenLight = Color(0xFF81C784)
val BarkBrown = Color(0xFF6D4C41)
val EmergencyRed = Color(0xFFC62828)

private val LightColors = lightColorScheme(
    primary = SaplingGreen,
    secondary = BarkBrown,
    tertiary = SaplingGreenLight,
    background = Color(0xFFE8F5E9),
    surface = Color(0xFFFFFFFF),
    error = EmergencyRed,
)

private val DarkColors = darkColorScheme(
    primary = SaplingGreenLight,
    secondary = BarkBrown,
    tertiary = SaplingGreen,
    background = Color(0xFF0D1F12),
    surface = Color(0xFF132017),
    error = EmergencyRed,
)

@Composable
fun ScrLockTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    MaterialTheme(colorScheme = colors, content = content)
}
