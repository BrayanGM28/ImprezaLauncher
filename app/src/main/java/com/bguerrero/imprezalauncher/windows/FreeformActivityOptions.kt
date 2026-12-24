package com.bguerrero.imprezalauncher.windows

import android.app.ActivityOptions
import android.graphics.Rect
import android.os.Bundle

/**
 * Construye `ActivityOptions` con límites iniciales y solicitud de modo ventana freeform (`5`)
 * mediante el método de plataforma disponible en Android 10 (API 29).
 */
object FreeformActivityOptions {

    private const val WINDOWING_MODE_FREEFORM = 5

    fun buildBundle(bounds: Rect): Bundle {
        val options = ActivityOptions.makeBasic()
            .setLaunchBounds(Rect(bounds))
        runCatching {
            val method = ActivityOptions::class.java.getMethod(
                "setLaunchWindowingMode",
                Int::class.javaPrimitiveType,
            )
            method.invoke(options, WINDOWING_MODE_FREEFORM)
        }
        return options.toBundle()
    }
}
