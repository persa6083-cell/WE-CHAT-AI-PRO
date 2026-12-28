package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val WeChaLightColorScheme = lightColorScheme(
    primary = WeChaOrange,
    onPrimary = PureWhite,
    primaryContainer = WeChaOrangeSoft,
    onPrimaryContainer = WeChaOrangeDeep,
    secondary = WeChaOrangeLight,
    onSecondary = PureWhite,
    secondaryContainer = WeChaOrangeGlow,
    onSecondaryContainer = TextPrimary,
    background = PureWhite,
    onBackground = TextPrimary,
    surface = PureWhite,
    onSurface = TextPrimary,
    surfaceVariant = SoftSurface,
    onSurfaceVariant = TextSecondary,
    outline = BorderGray,
    outlineVariant = BorderSubtle,
    error = ErrorRed,
    onError = PureWhite,
    errorContainer = ErrorSoft,
    onErrorContainer = ErrorRed
)

private val WeChaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun WeChaAiTheme(
    content: @Composable () -> Unit
) {
    // Enforce crisp white light theme and Arabic RTL layout direction app-wide
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = WeChaLightColorScheme,
            typography = WeChaTypography,
            shapes = WeChaShapes,
            content = content
        )
    }
}
