package com.dutyalert.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = NavyContainer,
    onPrimaryContainer = NavyPrimary,
    secondary = AmberSecondary,
    onSecondary = Color.White,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = Color(0xFF78350F),
    error = AlertRed,
    onError = Color.White,
    errorContainer = AlertRedContainer,
    onErrorContainer = Color(0xFF7F1D1D),
    background = LightBackground,
    onBackground = Color(0xFF101828),
    surface = LightSurface,
    onSurface = Color(0xFF101828),
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF475467)
)

private val DarkColorScheme = darkColorScheme(
    primary = NavyLight,
    onPrimary = Color(0xFF0A1929),
    primaryContainer = Color(0xFF1B3A5C),
    onPrimaryContainer = Color(0xFFD6E4F0),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF451A03),
    secondaryContainer = Color(0xFF78350F),
    onSecondaryContainer = Color(0xFFFEF3C7),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = DarkBackground,
    onBackground = Color(0xFFE5EAF0),
    surface = DarkSurface,
    onSurface = Color(0xFFE5EAF0),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFA0AEC0)
)

@Composable
fun DutyAlertTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = DutyAlertTypography,
        content = content
    )
}
