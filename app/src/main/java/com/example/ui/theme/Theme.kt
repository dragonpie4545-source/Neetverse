package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class NeetverseExtendedColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val isDark: Boolean,
    val physics: Color = PhysicsAccent,
    val chemistry: Color = ChemistryAccent,
    val botany: Color = BotanyAccent,
    val zoology: Color = ZoologyAccent,
    val cyanGlow: Color = CyanGlow,
)

val LocalNeetverseColors = staticCompositionLocalOf {
    NeetverseExtendedColors(
        success = EmeraldSuccess,
        successContainer = EmeraldContainer,
        warning = AmberWarning,
        warningContainer = AmberContainer,
        glassSurface = NavyCardSurface.copy(alpha = 0.88f),
        glassBorder = NavyOutline.copy(alpha = 0.72f),
        isDark = true,
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = ObsidianBg,
    primaryContainer = ElectricBlueContainer,
    onPrimaryContainer = TextWhite,
    secondary = ElectricPurple,
    onSecondary = TextWhite,
    secondaryContainer = ElectricPurpleContainer,
    onSecondaryContainer = TextWhite,
    tertiary = CyanGlow,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextWhite,
    surface = DeepNavySurface,
    onSurface = TextWhite,
    surfaceVariant = NavyCardSurface,
    onSurfaceVariant = TextSlate,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = DeepNavySurface,
    surfaceContainer = NavyCardSurface,
    surfaceContainerHigh = NavyCardElevated,
    surfaceContainerHighest = NavyCardElevated,
    outline = NavyOutline,
    outlineVariant = NavyOutlineSubtle,
    error = RoseError,
    onError = TextWhite,
    errorContainer = RoseContainer,
    onErrorContainer = TextWhite,
)

private val LightColorScheme = lightColorScheme(
    primary = RoyalBlue,
    onPrimary = WhiteSurface,
    primaryContainer = RoyalBlueContainer,
    onPrimaryContainer = InkDark,
    secondary = VividPurple,
    onSecondary = WhiteSurface,
    secondaryContainer = VividPurpleContainer,
    onSecondaryContainer = InkDark,
    tertiary = RoyalBlue,
    onTertiary = WhiteSurface,
    background = IceBg,
    onBackground = InkDark,
    surface = WhiteSurface,
    onSurface = InkDark,
    surfaceVariant = SoftSlateSurface,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = WhiteSurface,
    surfaceContainerLow = IceBg,
    surfaceContainer = WhiteSurface,
    surfaceContainerHigh = SoftSlateSurface,
    surfaceContainerHighest = SoftSlateElevated,
    outline = LightOutline,
    outlineVariant = LightOutlineSubtle,
    error = LightRose,
    onError = WhiteSurface,
    errorContainer = LightRoseContainer,
    onErrorContainer = InkDark,
)

private val NeetverseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun NeetverseTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) {
        NeetverseExtendedColors(
            success = EmeraldSuccess,
            successContainer = EmeraldContainer,
            warning = AmberWarning,
            warningContainer = AmberContainer,
            glassSurface = NavyCardSurface.copy(alpha = 0.88f),
            glassBorder = NavyOutline.copy(alpha = 0.72f),
            isDark = true,
        )
    } else {
        NeetverseExtendedColors(
            success = LightEmerald,
            successContainer = LightEmeraldContainer,
            warning = LightAmber,
            warningContainer = LightAmberContainer,
            glassSurface = WhiteSurface.copy(alpha = 0.94f),
            glassBorder = LightOutlineSubtle,
            isDark = false,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalNeetverseColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = NeetverseShapes,
            content = content,
        )
    }
}

object NeetverseTheme {
    val colors: NeetverseExtendedColors
        @Composable get() = LocalNeetverseColors.current
}
