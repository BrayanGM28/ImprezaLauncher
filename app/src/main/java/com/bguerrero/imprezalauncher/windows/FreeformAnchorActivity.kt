package com.bguerrero.imprezalauncher.windows

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper

/**
 * Actividad ancla translúcida y redimensionable usada para inicializar un stack freeform
 * dedicado (`--windowingMode 5`) en Android 10 cuando una tarea existente (por ejemplo en PiP
 * o pantalla completa) necesita ser reubicada con `am stack move-task` sin cerrarla.
 */
class FreeformAnchorActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private val autoFinishRunnable = Runnable { finishSafely() }
    private var receiverRegistered = false

    private val finishReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            finishSafely()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val filter = IntentFilter(ACTION_FINISH_ANCHOR)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(finishReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(finishReceiver, filter)
        }
        receiverRegistered = true
        handler.postDelayed(autoFinishRunnable, AUTO_FINISH_DELAY_MS)
    }

    override fun onDestroy() {
        handler.removeCallbacks(autoFinishRunnable)
        if (receiverRegistered) {
            runCatching { unregisterReceiver(finishReceiver) }
            receiverRegistered = false
        }
        super.onDestroy()
    }

    private fun finishSafely() {
        if (!isFinishing && !isDestroyed) {
            finish()
        }
    }

    companion object {
        const val ACTION_FINISH_ANCHOR = "com.bguerrero.imprezalauncher.FINISH_FREEFORM_ANCHOR"
        private const val AUTO_FINISH_DELAY_MS = 1_800L
    }
}
