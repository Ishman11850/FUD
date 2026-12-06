package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FudLightColorScheme = lightColorScheme(
    primary = FudEmerald,
    onPrimary = FudWhite,
    primaryContainer = FudForest,
    onPrimaryContainer = FudWhite,
    secondary = FudGold,
    onSecondary = FudCharcoal,
    secondaryContainer = RiskMediumContainer,
    onSecondaryContainer = FudCharcoal,
    tertiary = FudAmber,
    onTertiary = FudCharcoal,
    error = FudRed,
    onError = FudWhite,
    errorContainer = RiskHighContainer,
    onErrorContainer = FudRed,
    background = FudIvory,
    onBackground = FudCharcoal,
    surface = FudWhite,
    onSurface = FudCharcoal,
    surfaceVariant = FudIvoryWarm,
    onSurfaceVariant = MutedTextLight,
    outline = OutlineLight,
)

private val FudDarkColorScheme = darkColorScheme(
    primary = FudEmerald,
    onPrimary = FudWhite,
    primaryContainer = FudForestDeep,
    onPrimaryContainer = FudIvory,
    secondary = FudGold,
    onSecondary = FudCharcoal,
    secondaryContainer = ColorTokens.DarkGoldContainer,
    onSecondaryContainer = FudGold,
    tertiary = FudAmber,
    onTertiary = FudCharcoal,
    error = ColorTokens.DarkErrorRed,
    onError = FudWhite,
    errorContainer = ColorTokens.DarkErrorContainer,
    onErrorContainer = ColorTokens.DarkErrorText,
    background = FudCharcoal,
    onBackground = FudWhite,
    surface = FudCharcoalElevated,
    onSurface = FudWhite,
    surfaceVariant = FudCharcoalCard,
    onSurfaceVariant = MutedTextDark,
    outline = OutlineDark,
)

private object ColorTokens {
    val DarkGoldContainer = androidx.compose.ui.graphics.Color(0xFF3A2D12)
    val DarkErrorRed = androidx.compose.ui.graphics.Color(0xFFD9534F)
    val DarkErrorContainer = androidx.compose.ui.graphics.Color(0xFF421715)
    val DarkErrorText = androidx.compose.ui.graphics.Color(0xFFF6B8B3)
}

val FudShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FudAttendanceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) FudDarkColorScheme else FudLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FudTypography,
        shapes = FudShapes,
        content = content,
    )
}
