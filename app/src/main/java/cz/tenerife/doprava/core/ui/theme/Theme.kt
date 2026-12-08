package cz.tenerife.doprava.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val BoardDarkColorScheme = darkColorScheme(
    primary = LedAmber,
    onPrimary = BoardBackground,
    primaryContainer = LedAmberContainer,
    onPrimaryContainer = LedAmber,
    secondary = TitsaGreen,
    onSecondary = BoardBackground,
    secondaryContainer = StatusOnTimeContainer,
    onSecondaryContainer = StatusOnTime,
    tertiary = ModeSimulation,
    onTertiary = BoardBackground,
    tertiaryContainer = ModeSimulationContainer,
    onTertiaryContainer = ModeSimulation,
    background = BoardBackground,
    onBackground = BoardTextPrimary,
    surface = BoardSurface,
    onSurface = BoardTextPrimary,
    surfaceVariant = BoardSurfaceElevated,
    onSurfaceVariant = BoardTextSecondary,
    outline = BoardBorder,
    outlineVariant = BoardDivider,
    error = StatusMajorDelay,
    onError = BoardTextPrimary,
    errorContainer = StatusMajorDelayContainer,
    onErrorContainer = StatusMajorDelay
)

@Composable
fun DopravaTenerifeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BoardDarkColorScheme,
        typography = DopravaTypography,
        content = content
    )
}
