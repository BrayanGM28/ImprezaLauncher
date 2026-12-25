package com.bguerrero.imprezalauncher.windows

import android.app.ActivityOptions
import android.graphics.Rect
import android.os.Bundle

/**
 * Construye `ActivityOptions` en Android 10 (API 29) solicitando modo ventana freeform (`5`)
 * o pantalla completa (`1`) mediante el método de plataforma correspondiente.
 */
object FreeformActivityOptions {

    private const val WINDOWING_MODE_FULLSCREEN = 1
    private const val WINDOWING_MODE_FREEFORM = 5

    fun buildBundle(bounds: Rect): Bundle = buildOptionsBundle(
        windowingMode = WINDOWING_MODE_FREEFORM,
        bounds = Rect(bounds),
    )

    fun buildFullscreenBundle(): Bundle = buildOptionsBundle(
        windowingMode = WINDOWING_MODE_FULLSCREEN,
        bounds = null,
    )

    private fun buildOptionsBundle(windowingMode: Int, bounds: Rect?): Bundle {
        val options = ActivityOptions.makeBasic()
        if (bounds != null) {
            options.setLaunchBounds(bounds)
        }
        runCatching {
            val method = ActivityOptions::class.java.getMethod(
                "setLaunchWindowingMode",
                Int::class.javaPrimitiveType,
            )
            method.invoke(options, windowingMode)
        }
        return options.toBundle()
    }
}
