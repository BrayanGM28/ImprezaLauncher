package com.bguerrero.imprezalauncher.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalImprezaColors = staticCompositionLocalOf { NightPalette }

/**
 * Proveedor de tema propio de ImprezaLauncher (sin sobrecarga de Material 3 innecesaria).
 */
@Composable
fun ImprezaTheme(
    isDayMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val palette = if (isDayMode) DayPalette else NightPalette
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
