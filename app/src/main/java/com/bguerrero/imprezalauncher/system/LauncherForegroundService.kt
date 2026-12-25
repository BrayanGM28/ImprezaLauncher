package com.bguerrero.imprezalauncher.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import com.bguerrero.imprezalauncher.ImprezaApp
import com.bguerrero.imprezalauncher.MainActivity
import com.bguerrero.imprezalauncher.R

/**
 * Servicio en primer plano (`connectedDevice`) para evitar que el firmware cierre el launcher
 * y detener polling OBD/medios automáticamente cuando la pantalla se apaga (§14).
 */
class LauncherForegroundService : Service() {

    private var screenReceiverRegistered = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val app = application as? ImprezaApp ?: return
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    app.obdRepository.setUiVisible(false)
                    app.mediaRepository.setUiVisible(false)
                    app.maintenanceRepository.flushOdometer()
                    app.logger.log("POWER", "Pantalla apagada: polling pausado")
                }
                Intent.ACTION_SCREEN_ON -> {
                    app.obdRepository.setUiVisible(true)
                    app.mediaRepository.setUiVisible(true)
                    app.connectivityRepository.refresh()
                    app.notifyScreenWake()
                    app.logger.log("POWER", "Pantalla encendida: servicios reanudados")
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        try {
            ensureChannel()
            startForeground(NOTIFICATION_ID, buildNotification())
        } catch (_: Throwable) {
            stopSelf()
            return
        }
        registerScreenReceiver()
        (application as? ImprezaApp)?.logger?.log("SERVICE", "LauncherForegroundService iniciado")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        if (screenReceiverRegistered) {
            try {
                unregisterReceiver(screenReceiver)
            } catch (_: Exception) {
            }
            screenReceiverRegistered = false
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Servicio ImprezaLauncher",
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                setShowBadge(false)
                description = "Mantiene OBD2 y conectividad del vehículo activos"
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Launcher del vehículo activo")
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    private fun registerScreenReceiver() {
        if (screenReceiverRegistered) return
        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            registerReceiver(screenReceiver, filter)
            screenReceiverRegistered = true
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val CHANNEL_ID = "impreza_service"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, LauncherForegroundService::class.java)
            try {
                context.startForegroundService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
