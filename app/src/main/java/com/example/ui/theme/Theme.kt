package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SlideSheetLightColors = lightColorScheme(
    primary = SlideBluePrimary,
    onPrimary = PureWhite,
    primaryContainer = SlideBlueSoft,
    onPrimaryContainer = SlideBlueDark,
    secondary = SlideBlueBright,
    onSecondary = PureWhite,
    secondaryContainer = ColorTokens.SecondaryContainer,
    onSecondaryContainer = SlideBlueDark,
    tertiary = AccentGreen,
    onTertiary = PureWhite,
    tertiaryContainer = AccentGreenSoft,
    onTertiaryContainer = AccentGreen,
    error = AccentRed,
    onError = PureWhite,
    errorContainer = AccentRedSoft,
    onErrorContainer = AccentRed,
    background = SlateSurface,
    onBackground = SlateInk,
    surface = PureWhite,
    onSurface = SlateInk,
    surfaceVariant = SlideBlueSoft,
    onSurfaceVariant = SlateSecondary,
    outline = SlateLine,
    outlineVariant = SlideBlueBorder
)

private object ColorTokens {
    val SecondaryContainer = androidx.compose.ui.graphics.Color(0xFFE0F2FE)
}

private val SlideSheetShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SlideSheetTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SlideSheetLightColors,
        typography = SlideSheetTypography,
        shapes = SlideSheetShapes,
        content = content
    )
}
