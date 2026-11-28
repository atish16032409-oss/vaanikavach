package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class VaaniSemanticColors(
    val safe: Color = EmeraldSafe,
    val safeBright: Color = EmeraldBright,
    val safeContainer: Color = EmeraldContainer,
    val danger: Color = CrimsonDanger,
    val dangerBright: Color = CrimsonBright,
    val dangerContainer: Color = CrimsonContainer,
    val warning: Color = AmberWarning,
    val warningContainer: Color = AmberContainer,
    val cyber: Color = CyanCyber,
    val cyberContainer: Color = CyanContainer,
    val deepfake: Color = VioletDeepfake,
    val deepfakeContainer: Color = VioletContainer,
    val border: Color = NavyBorder,
    val borderSubtle: Color = NavyBorderSubtle,
    val surfaceElevated: Color = NavySurfaceElevated,
    val surfaceHigh: Color = NavySurfaceHigh,
    val textMuted: Color = InkMuted
)

val LocalVaaniColors = staticCompositionLocalOf { VaaniSemanticColors() }

private val VaaniDarkColorScheme = darkColorScheme(
    primary = EmeraldSafe,
    onPrimary = OnEmerald,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldBright,
    secondary = CyanCyber,
    onSecondary = OnCyan,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = CyanBright,
    tertiary = AmberWarning,
    onTertiary = OnAmber,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberWarning,
    error = CrimsonDanger,
    onError = OnCrimson,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonBright,
    background = NavyVoid,
    onBackground = InkPrimary,
    surface = NavySurface,
    onSurface = InkPrimary,
    surfaceVariant = NavySurfaceElevated,
    onSurfaceVariant = InkSecondary,
    outline = NavyBorder,
    outlineVariant = NavyBorderSubtle
)

val VaaniShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VaaniKavachTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalVaaniColors provides VaaniSemanticColors()) {
        MaterialTheme(
            colorScheme = VaaniDarkColorScheme,
            typography = VaaniTypography,
            shapes = VaaniShapes,
            content = content
        )
    }
}

object VaaniTheme {
    val colors: VaaniSemanticColors
        @Composable
        get() = LocalVaaniColors.current
}
