package com.pes.travelexplorer.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = PrimaryOrange,
    onPrimary = Color.White,
    primaryContainer = LightOrange,
    onPrimaryContainer = DarkOrange,
    secondary = DarkOrange,
    onSecondary = Color.White,
    secondaryContainer = SecondaryBackground,
    onSecondaryContainer = PrimaryText,
    tertiary = SuccessGreen,
    onTertiary = Color.White,
    background = MainBackground,
    onBackground = PrimaryText,
    surface = CardBackground,
    onSurface = PrimaryText,
    surfaceVariant = SecondaryBackground,
    onSurfaceVariant = SecondaryText,
    outline = BorderDivider,
    outlineVariant = BorderDivider,
    error = ErrorRed,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryOrange,
    onPrimary = Color.White,
    primaryContainer = DarkOrange,
    onPrimaryContainer = LightOrange,
    secondary = LightOrange,
    onSecondary = PrimaryText,
    secondaryContainer = DarkThemeSecondarySurface,
    onSecondaryContainer = DarkThemePrimaryText,
    tertiary = SuccessGreen,
    onTertiary = Color.White,
    background = DarkThemeBackground,
    onBackground = DarkThemePrimaryText,
    surface = DarkThemeCard,
    onSurface = DarkThemePrimaryText,
    surfaceVariant = DarkThemeSecondarySurface,
    onSurfaceVariant = DarkThemeSecondaryText,
    outline = DarkThemeBorder,
    outlineVariant = DarkThemeBorder,
    error = ErrorRed,
    onError = Color.White
)

@Composable
fun TravelExplorerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false, // Always enforce our Orange + Grey identity
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
