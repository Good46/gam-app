package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val AthleticDarkColorScheme = darkColorScheme(
    primary = OrangeElectric,
    onPrimary = Color(0xFF1F0A00),
    primaryContainer = OrangeElectricContainer,
    onPrimaryContainer = OrangeOnContainer,
    secondary = SteelCyan,
    onSecondary = Color(0xFF001F2E),
    secondaryContainer = SteelCyanContainer,
    onSecondaryContainer = SteelCyanOnContainer,
    tertiary = MintSuccess,
    onTertiary = Color(0xFF002116),
    background = NavyDeep,
    onBackground = Color(0xFFF1F5F9),
    surface = NavySurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = NavySurfaceElevated,
    onSurfaceVariant = Color(0xFFAEC0D6),
    outline = NavyCardBorder,
    error = CoralError,
    onError = Color(0xFF2B0000),
)

private val AthleticLightColorScheme = lightColorScheme(
    primary = OrangeAthletic,
    onPrimary = Color.White,
    primaryContainer = OrangeAthleticContainer,
    onPrimaryContainer = Color(0xFF3E1200),
    secondary = NavyInk,
    onSecondary = Color.White,
    secondaryContainer = NavyInkContainer,
    onSecondaryContainer = NavyInk,
    tertiary = Color(0xFF0F9D6E),
    onTertiary = Color.White,
    background = LightBg,
    onBackground = NavyInk,
    surface = LightSurface,
    onSurface = NavyInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = SlateMuted,
    outline = LightOutline,
    error = Color(0xFFDC2626),
    onError = Color.White,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TamreenTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) AthleticDarkColorScheme else AthleticLightColorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
