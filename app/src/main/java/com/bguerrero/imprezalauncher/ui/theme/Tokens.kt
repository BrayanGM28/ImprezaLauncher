package com.bguerrero.imprezalauncher.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Paleta de colores del sistema de diseño (§6).
 * Tanto el modo Noche como el modo Día son azul profundo (nunca blanco).
 */
data class ImprezaColorPalette(
    val isDay: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val nebula: Color,
    val starsVisibleAlpha: Float,
    val glassFill: Color,
    val glassBorder: Color,
    val text: Color,
    val textMuted: Color,
    val textSoft: Color,
    val accent: Color,
    val warn: Color,
    val crit: Color,
    val ok: Color,
    val gaugeTrack: Color,
    // Botones metalizados de la columna izquierda (§6)
    val metalTop: Color,
    val metalMid: Color,
    val metalBottom: Color,
    val metalHighlight: Color,
    val metalIcon: Color,
)

val NightPalette = ImprezaColorPalette(
    isDay = false,
    bgTop = Color(0xFF04091A),
    bgBottom = Color(0xFF0A1730),
    nebula = Color(0x731C408C), // 45 %
    starsVisibleAlpha = 1f,
    glassFill = Color(0xB809142A), // 72 %
    glassBorder = Color(0x1AFFFFFF), // blanco al 10 %
    text = Color(0xFFEAF1FB),
    textMuted = Color(0xFF8B9DBA),
    textSoft = Color(0xFFBECBE0),
    accent = Color(0xFF4AA3FF),
    warn = Color(0xFFFFB020),
    crit = Color(0xFFFF5252),
    ok = Color(0xFF40CB7A),
    gaugeTrack = Color(0xFF263652),
    metalTop = Color(0xFF5A6678),
    metalMid = Color(0xFF3A4556),
    metalBottom = Color(0xFF232B38),
    metalHighlight = Color(0x808FA0B8), // 50 %
    metalIcon = Color(0xFFE6EEF8),
)

val DayPalette = ImprezaColorPalette(
    isDay = true,
    bgTop = Color(0xFF0B1D3A),
    bgBottom = Color(0xFF16335F),
    nebula = Color(0x402A5CB0), // 25 %
    starsVisibleAlpha = 0.18f, // estrellas muy tenues en día
    glassFill = Color(0xB310284A), // 70 %
    glassBorder = Color(0x1AFFFFFF), // blanco al 10 %
    text = Color(0xFFF2F6FC),
    textMuted = Color(0xFFA5B6D1),
    textSoft = Color(0xFFC9D6EA),
    accent = Color(0xFF5BB0FF),
    warn = Color(0xFFFFB020),
    crit = Color(0xFFFF5252),
    ok = Color(0xFF40CB7A),
    gaugeTrack = Color(0xFF2A4068),
    metalTop = Color(0xFF5A6678),
    metalMid = Color(0xFF3A4556),
    metalBottom = Color(0xFF232B38),
    metalHighlight = Color(0x808FA0B8),
    metalIcon = Color(0xFFE6EEF8),
)

/**
 * Dimensiones y radios de referencia (§5 y §6).
 * Escala de referencia: 2000 × 1200 px a 320 dpi (1 dp = 2 px).
 */
object ImprezaDimens {
    val screenGap: Dp = 12.dp          // 24 px
    val railWidth: Dp = 70.dp          // 140 px
    val railTileWidth: Dp = 58.dp      // 116 px
    val railTileSmallHeight: Dp = 60.dp // 120 px
    val railTileAppsHeight: Dp = 88.dp  // 176 px
    val glassRadius: Dp = 15.dp        // 30 px
    val railTileRadius: Dp = 13.dp     // 26 px
    val minTouchTarget: Dp = 56.dp
    val recommendedTouchTarget: Dp = 64.dp
    val gaugeStrokeWidth: Dp = 7.dp    // 14 px
    val playerSeekTrack: Dp = 6.dp     // 12 px
    val playerSeekThumb: Dp = 16.dp    // 32 px
    val playerPlayButton: Dp = 52.dp   // 104 px
}

/**
 * Familia tipográfica.
 * Si se agregan los TTF de Inter (licencia OFL) en res/font/ (inter_regular.ttf, inter_medium.ttf,
 * inter_semibold.ttf, inter_bold.ttf), reemplazar este valor por FontFamily(Font(...)).
 */
val ImprezaFontFamily: FontFamily = FontFamily.SansSerif

/**
 * Escala tipográfica del sistema de diseño (§6).
 * Los valores numéricos de diales y tiempos usan cifras tabulares (tnum).
 */
object ImprezaTypography {
    val railLabel = TextStyle(
        fontFamily = ImprezaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 13.sp,
    )
    val greeting = TextStyle(
        fontFamily = ImprezaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 23.sp,
    )
    val date = TextStyle(
        fontFamily = ImprezaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 18.sp,
    )
    val gaugeValue = TextStyle(
        fontFamily = ImprezaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 21.sp,
        fontFeatureSettings = "tnum",
    )
    val gaugeUnit = TextStyle(
        fontFamily = ImprezaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp,
    )
    val gaugeLabel = TextStyle(
        fontFamily = ImprezaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 13.sp,
    )
    val trackTitle = TextStyle(
        fontFamily = ImprezaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 22.sp,
    )
    val trackArtist = TextStyle(
        fontFamily = ImprezaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    )
    val mediaTime = TextStyle(
        fontFamily = ImprezaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 13.sp,
        fontFeatureSettings = "tnum",
    )
    val settingsItem = TextStyle(
        fontFamily = ImprezaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 20.sp,
    )
}
