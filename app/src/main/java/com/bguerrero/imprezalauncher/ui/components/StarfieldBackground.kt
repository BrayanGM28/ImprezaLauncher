package com.bguerrero.imprezalauncher.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import com.bguerrero.imprezalauncher.ui.theme.ImprezaColorPalette
import com.bguerrero.imprezalauncher.ui.theme.ImprezaThemeTokens
import kotlin.math.max
import kotlin.random.Random

/**
 * Fondo estelar con nebulosa pregenerado en un único Bitmap cacheado (§6 y §14).
 * Personalizable en cantidad de estrellas, tamaño, intensidad y nebulosa manteniendo
 * la estética azul marino estelar.
 */
@Composable
fun StarfieldBackground(
    modifier: Modifier = Modifier,
    starIntensity: Float = 1f,
    starCount: Int = 900,
    starSizeScale: Float = 1f,
    nebulaIntensity: Float = 1f,
) {
    val colors = ImprezaThemeTokens.colors
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
        val heightPx = with(density) { maxHeight.roundToPx() }.coerceAtLeast(1)
        val clampedIntensity = starIntensity.coerceIn(0f, 1f)
        val clampedCount = starCount.coerceIn(200, 3000)
        val clampedSize = starSizeScale.coerceIn(0.6f, 2.0f)
        val clampedNebula = nebulaIntensity.coerceIn(0f, 1.5f)

        val bitmap: ImageBitmap = remember(
            colors.isDay,
            widthPx,
            heightPx,
            clampedIntensity,
            clampedCount,
            clampedSize,
            clampedNebula,
        ) {
            generateStarfieldBitmap(
                width = widthPx,
                height = heightPx,
                colors = colors,
                starIntensity = clampedIntensity,
                starCount = clampedCount,
                starSizeScale = clampedSize,
                nebulaIntensity = clampedNebula,
            ).asImageBitmap()
        }

        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private fun generateStarfieldBitmap(
    width: Int,
    height: Int,
    colors: ImprezaColorPalette,
    starIntensity: Float,
    starCount: Int,
    starSizeScale: Float,
    nebulaIntensity: Float,
): Bitmap {
    val scale = max(width / 2000f, height / 1200f).coerceAtLeast(1f)
    val targetW = (width / scale).toInt().coerceAtLeast(1)
    val targetH = (height / scale).toInt().coerceAtLeast(1)

    val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // 1. Degradado base azul marino profundo
    paint.shader = LinearGradient(
        0f,
        0f,
        0f,
        targetH.toFloat(),
        colors.bgTop.toArgb(),
        colors.bgBottom.toArgb(),
        Shader.TileMode.CLAMP,
    )
    canvas.drawRect(0f, 0f, targetW.toFloat(), targetH.toFloat(), paint)

    // 2. Manchas difusas de nebulosa (intensidad ajustable)
    if (nebulaIntensity > 0.02f) {
        val nebulaBase = colors.nebula.toArgb()
        val nebulaAlpha = (((nebulaBase ushr 24) and 0xFF) * nebulaIntensity).toInt().coerceIn(0, 255)
        val nebulaRgb = nebulaBase and 0x00FFFFFF
        val nebulaSpots = listOf(
            Triple(0.20f, 0.28f, 0.44f),
            Triple(0.76f, 0.22f, 0.40f),
            Triple(0.62f, 0.78f, 0.48f),
            Triple(0.32f, 0.82f, 0.36f),
        )
        for ((fx, fy, fr) in nebulaSpots) {
            val cx = targetW * fx
            val cy = targetH * fy
            val radius = max(targetW, targetH) * fr
            val centerColor = ((nebulaAlpha * 0.55f).toInt().coerceIn(0, 255) shl 24) or nebulaRgb
            val midColor = ((nebulaAlpha * 0.20f).toInt().coerceIn(0, 255) shl 24) or nebulaRgb
            val edgeColor = nebulaRgb // alpha 0
            paint.shader = RadialGradient(
                cx,
                cy,
                radius,
                intArrayOf(centerColor, midColor, edgeColor),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(cx, cy, radius, paint)
        }
    }

    // 3. Estrellas deterministas (cantidad, tamaño e intensidad configurables)
    paint.shader = null
    val effectiveStarsAlpha = colors.starsVisibleAlpha * starIntensity
    if (effectiveStarsAlpha > 0.02f) {
        val rng = Random(20140420)
        for (i in 0 until starCount) {
            val sx = rng.nextFloat() * targetW
            val sy = rng.nextFloat() * targetH
            val radius = (0.6f + rng.nextFloat() * 1.2f) * starSizeScale
            val brightness = (0.25f + rng.nextFloat() * 0.75f) * effectiveStarsAlpha
            val alpha = (brightness * 255f).toInt().coerceIn(0, 255)
            val starColor = if (i % 7 == 0) {
                (alpha shl 24) or 0xC8E0FF
            } else {
                (alpha shl 24) or 0xEAF1FB
            }
            paint.color = starColor
            canvas.drawCircle(sx, sy, radius, paint)
        }
    }

    return bitmap
}
