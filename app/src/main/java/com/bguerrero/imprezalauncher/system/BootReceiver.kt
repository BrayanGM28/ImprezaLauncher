package com.bguerrero.imprezalauncher.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Arranca el servicio en primer plano al encender el radio TS10 (§14).
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null) return
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                LauncherForegroundService.start(context)
            }
        }
    }
}
