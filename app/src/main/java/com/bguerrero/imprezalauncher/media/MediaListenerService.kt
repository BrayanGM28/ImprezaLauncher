package com.bguerrero.imprezalauncher.media

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Servicio de acceso a notificaciones necesario para usar MediaSessionManager.getActiveSessions
 * en Android 10 (§12). Además intenta leer la frecuencia de Radio FM desde su notificación
 * (POR VALIDAR en el radio TS10).
 */
class MediaListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        // Revisar notificaciones activas de Radio FM al conectar
        try {
            activeNotifications?.forEach { sbn ->
                maybeExtractFmFrequency(sbn)
            }
        } catch (_: Throwable) {
        }
        onConnectionChanged?.invoke(true)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
        onConnectionChanged?.invoke(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn != null) {
            maybeExtractFmFrequency(sbn)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn?.packageName == FM_RADIO_PACKAGE) {
            _fmFrequencyText.value = null
        }
    }

    private fun maybeExtractFmFrequency(sbn: StatusBarNotification) {
        if (sbn.packageName != FM_RADIO_PACKAGE) return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val combined = "$title $text $bigText"
        val match = FM_FREQ_REGEX.find(combined)
        if (match != null) {
            val raw = match.groupValues[1].ifBlank { match.groupValues[2] }
            val freq = raw.replace(',', '.')
            _fmFrequencyText.value = "$freq MHz"
        }
    }

    companion object {
        const val FM_RADIO_PACKAGE = "com.android.fmradio.ext"
        private val FM_FREQ_REGEX = Regex(
            """\b((?:8[7-9]|9\d|10[0-8])[.,]\d)\s*(?:MHz|FM)?\b|\b((?:8[7-9]|9\d|10[0-8]))\s*(?:MHz|FM)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _fmFrequencyText = MutableStateFlow<String?>(null)
        val fmFrequencyText: StateFlow<String?> = _fmFrequencyText.asStateFlow()

        var onConnectionChanged: ((Boolean) -> Unit)? = null
    }
}
