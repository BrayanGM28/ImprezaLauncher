package com.bguerrero.imprezalauncher.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bguerrero.imprezalauncher.R
import com.bguerrero.imprezalauncher.core.AlertSeverity
import com.bguerrero.imprezalauncher.core.CarAlertState
import com.bguerrero.imprezalauncher.core.CarZone
import com.bguerrero.imprezalauncher.ui.theme.ImprezaThemeTokens
import kotlin.math.roundToInt

/**
 * Vista del Impreza negro con foco radial tenue, luz de piso y brillo de borde reducido
 * precomponidos en un Bitmap cacheado (§6, §7.2 y §15).
 *
 * - Sin OBD: atenuado (opacidad 45 % y sin saturación).
 * - Con alerta: brillo ámbar/rojo recortado estrictamente a la silueta del carro,
 *   pin en la zona y píldora interactiva a la izquierda unida por una línea fina.
 */
@Composable
fun CarStatusView(
    isObdConnected: Boolean,
    activeAlert: CarAlertState?,
    onDismissAlert: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = ImprezaThemeTokens.colors
    val density = LocalDensity.current

    // Imagen base + efectos precomponidos una sola vez
    val carBundle = remember(context) {
        buildPrecompositedCar(context)
    }

    val alertGlowBitmap: ImageBitmap? = remember(carBundle, activeAlert?.zone, activeAlert?.severity) {
        if (activeAlert == null || activeAlert.severity == AlertSeverity.NORMAL || carBundle == null) {
            null
        } else {
            val glowColor = if (activeAlert.severity == AlertSeverity.CRITICAL) {
                colors.crit.toArgb()
            } else {
                colors.warn.toArgb()
            }
            buildSilhouetteAlertGlow(
                carBitmap = carBundle.rawCar,
                zone = activeAlert.zone,
                glowColor = glowColor,
            ).asImageBitmap()
        }
    }

    val desaturatedFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val totalW = maxWidth
        val totalH = maxHeight
        // El carro ocupa el centro/derecha dejando espacio a la izquierda para píldoras de alerta
        val carFraction = if (activeAlert != null) 0.72f else 0.78f
        val carAspect = if (carBundle != null) {
            carBundle.composited.width.toFloat() / carBundle.composited.height.toFloat()
        } else {
            1.83f
        }

        val maxCarW = totalW * carFraction
        val maxCarH = totalH * 0.98f
        val computedW = if (maxCarW / carAspect <= maxCarH) maxCarW else maxCarH * carAspect
        val computedH = computedW / carAspect

        val alignBias = if (activeAlert != null) Alignment.CenterEnd else Alignment.Center
        val endPad = if (activeAlert != null) 4.dp else 0.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(end = endPad),
            contentAlignment = alignBias,
        ) {
            Box(
                modifier = Modifier
                    .size(width = computedW, height = computedH),
            ) {
                if (carBundle != null) {
                    Image(
                        bitmap = carBundle.compositedImage,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        alpha = if (isObdConnected) 1f else 0.45f,
                        colorFilter = if (isObdConnected) null else desaturatedFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .aspectRatio(carAspect),
                    )

                    if (isObdConnected && alertGlowBitmap != null) {
                        Image(
                            bitmap = alertGlowBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        // Pin + línea + píldora de alerta (solo si OBD está conectado y hay alerta)
        if (isObdConnected && activeAlert != null && carBundle != null) {
            val alertColor = if (activeAlert.severity == AlertSeverity.CRITICAL) {
                colors.crit
            } else {
                colors.warn
            }

            val totalWPx = with(density) { totalW.toPx() }
            val totalHPx = with(density) { totalH.toPx() }
            val carWPx = with(density) { computedW.toPx() }
            val carHPx = with(density) { computedH.toPx() }
            val endPadPx = with(density) { endPad.toPx() }

            // Posición real del auto dentro del BoxWithConstraints (alineado CenterEnd)
            val compLeft = totalWPx - endPadPx - carWPx
            val compTop = (totalHPx - carHPx) / 2f

            // Mapear coordenada normalizada de la imagen cruda al espacio del bitmap precomponido
            val rawXInComp = carBundle.carLeftNorm + activeAlert.zone.normX * carBundle.carWidthNorm
            val rawYInComp = carBundle.carTopNorm + activeAlert.zone.normY * carBundle.carHeightNorm
            val pinX = compLeft + rawXInComp * carWPx
            val pinY = compTop + rawYInComp * carHPx

            val pillAnchorX = (pinX - with(density) { 46.dp.toPx() }).coerceAtLeast(with(density) { 100.dp.toPx() })
            val pillAnchorY = (pinY - with(density) { 26.dp.toPx() }).coerceAtLeast(with(density) { 18.dp.toPx() })

            Canvas(modifier = Modifier.fillMaxSize()) {
                // Línea fina conectando píldora y pin
                drawLine(
                    color = alertColor.copy(alpha = 0.85f),
                    start = Offset(pillAnchorX, pillAnchorY + 12.dp.toPx()),
                    end = Offset(pinX, pinY),
                    strokeWidth = 1.4.dp.toPx(),
                )
                // Anillo exterior del pin
                drawCircle(
                    color = alertColor.copy(alpha = 0.35f),
                    radius = 9.dp.toPx(),
                    center = Offset(pinX, pinY),
                )
                drawCircle(
                    color = alertColor,
                    radius = 6.5.dp.toPx(),
                    center = Offset(pinX, pinY),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
                // Centro sólido
                drawCircle(
                    color = Color.White,
                    radius = 2.6.dp.toPx(),
                    center = Offset(pinX, pinY),
                )
            }

            // Píldora interactiva a la izquierda (tocarla silencia la alerta hasta cambio de severidad)
            val pillShape = RoundedCornerShape(999.dp)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        IntOffset(
                            x = (with(density) { 4.dp.toPx() }).roundToInt(),
                            y = (pillAnchorY - with(density) { 2.dp.toPx() }).roundToInt(),
                        )
                    }
                    .clip(pillShape)
                    .background(Color(0xD80A1426), pillShape)
                    .border(1.dp, alertColor.copy(alpha = 0.85f), pillShape)
                    .clickable(onClick = onDismissAlert)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(alertColor),
                )
                Spacer(modifier = Modifier.width(6.dp))
                BasicText(
                    text = activeAlert.pillText,
                    style = androidx.compose.ui.text.TextStyle(
                        color = colors.text,
                        fontSize = 11.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    ),
                )
            }
        }
    }
}

private class CarBitmapBundle(
    val rawCar: Bitmap,
    val composited: Bitmap,
    val compositedImage: ImageBitmap,
    val carLeftNorm: Float,
    val carTopNorm: Float,
    val carWidthNorm: Float,
    val carHeightNorm: Float,
)

private fun buildPrecompositedCar(context: Context): CarBitmapBundle? {
    val opts = BitmapFactory.Options().apply {
        inScaled = false
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val rawCar = BitmapFactory.decodeResource(context.resources, R.drawable.car_impreza, opts)
        ?: return null

    val padX = (rawCar.width * 0.08f).roundToInt()
    val padTop = (rawCar.height * 0.12f).roundToInt()
    val padBottom = (rawCar.height * 0.12f).roundToInt()

    val outW = rawCar.width + padX * 2
    val outH = rawCar.height + padTop + padBottom
    val composited = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(composited)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // 1. Foco radial tenue detrás del carro
    paint.shader = RadialGradient(
        outW * 0.48f,
        outH * 0.56f,
        outW * 0.46f,
        intArrayOf(0x302A66C4, 0x101C408C, 0x00000000),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP,
    )
    canvas.drawCircle(outW * 0.48f, outH * 0.56f, outW * 0.46f, paint)
    paint.shader = null

    // 2. Elipse de luz suave en el piso
    val floorRect = RectF(outW * 0.08f, outH * 0.72f, outW * 0.92f, outH * 0.96f)
    paint.shader = RadialGradient(
        floorRect.centerX(),
        floorRect.centerY(),
        floorRect.width() * 0.5f,
        intArrayOf(0x423A82F6, 0x181E4C9A, 0x00000000),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP,
    )
    canvas.save()
    canvas.scale(1f, floorRect.height() / floorRect.width(), floorRect.centerX(), floorRect.centerY())
    canvas.drawCircle(floorRect.centerX(), floorRect.centerY(), floorRect.width() * 0.5f, paint)
    canvas.restore()
    paint.shader = null

    // 3. Resplandor azul de borde reducido (opacidad ≈ 0.35, radio pequeño)
    try {
        val alphaMask = rawCar.extractAlpha()
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x594AA3FF // ~35 %
            maskFilter = BlurMaskFilter(18f, BlurMaskFilter.Blur.OUTER)
        }
        canvas.drawBitmap(alphaMask, padX.toFloat(), padTop.toFloat(), rimPaint)
        alphaMask.recycle()
    } catch (_: Throwable) {
        // Si fallara extractAlpha en algún dispositivo, continuar sin halo de borde.
    }

    // 4. Carro original encima
    canvas.drawBitmap(rawCar, padX.toFloat(), padTop.toFloat(), null)

    return CarBitmapBundle(
        rawCar = rawCar,
        composited = composited,
        compositedImage = composited.asImageBitmap(),
        carLeftNorm = padX.toFloat() / outW,
        carTopNorm = padTop.toFloat() / outH,
        carWidthNorm = rawCar.width.toFloat() / outW,
        carHeightNorm = rawCar.height.toFloat() / outH,
    )
}

/**
 * Genera el brillo de alerta recortado estrictamente a la silueta del carro
 * usando PorterDuff.Mode.SRC_ATOP, alineado con el lienzo precomponido.
 */
private fun buildSilhouetteAlertGlow(
    carBitmap: Bitmap,
    zone: CarZone,
    glowColor: Int,
): Bitmap {
    val padX = (carBitmap.width * 0.08f).roundToInt()
    val padTop = (carBitmap.height * 0.12f).roundToInt()
    val padBottom = (carBitmap.height * 0.12f).roundToInt()
    val outW = carBitmap.width + padX * 2
    val outH = carBitmap.height + padTop + padBottom

    val glowOnly = Bitmap.createBitmap(carBitmap.width, carBitmap.height, Bitmap.Config.ARGB_8888)
    val gc = AndroidCanvas(glowOnly)

    // Máscara de silueta
    gc.drawBitmap(carBitmap, 0f, 0f, null)

    val rgb = glowColor and 0x00FFFFFF
    val cx = carBitmap.width * zone.normX
    val cy = carBitmap.height * zone.normY
    val radius = carBitmap.width * 0.28f

    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        shader = RadialGradient(
            cx,
            cy,
            radius,
            intArrayOf((0xB8 shl 24) or rgb, (0x55 shl 24) or rgb, rgb),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    gc.drawRect(0f, 0f, carBitmap.width.toFloat(), carBitmap.height.toFloat(), glowPaint)

    val aligned = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val ac = AndroidCanvas(aligned)
    ac.drawBitmap(glowOnly, padX.toFloat(), padTop.toFloat(), null)
    glowOnly.recycle()
    return aligned
}
