package com.bguerrero.imprezalauncher.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

import com.bguerrero.imprezalauncher.data.ColorThemePreset

val LocalImprezaColors = staticCompositionLocalOf { NightPalette }

/**
 * Proveedor de tema propio de ImprezaLauncher (sin sobrecarga de Material 3 innecesaria).
 */
@Composable
fun ImprezaTheme(
    isDayMode: Boolean = false,
    glassOpacity: Float = 0.72f,
    colorThemePreset: ColorThemePreset = ColorThemePreset.STARLINK_CLASSIC,
    content: @Composable () -> Unit,
) {
    val base = when (colorThemePreset) {
        ColorThemePreset.STARLINK_CLASSIC -> if (isDayMode) DayPalette else NightPalette
        ColorThemePreset.SUBARU_MFD -> if (isDayMode) MfdDayPalette else MfdNightPalette
    }
    val palette = base.copy(
        glassFill = base.glassFill.copy(alpha = glassOpacity.coerceIn(0.45f, 0.90f)),
    )
    CompositionLocalProvider(LocalImprezaColors provides palette) {
        content()
    }
}

object ImprezaThemeTokens {
    val colors: ImprezaColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalImprezaColors.current
}
