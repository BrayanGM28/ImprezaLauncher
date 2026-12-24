package com.bguerrero.imprezalauncher.media

import android.app.Notification
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.widget.RemoteViews
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Servicio de acceso a notificaciones necesario para usar MediaSessionManager.getActiveSessions
 * en Android 10 (§12). Además extrae frecuencia/estación de Radio FM desde notificaciones y
 * RemoteViews de firmas TS10/QF.
 */
class MediaListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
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
        val pkg = sbn?.packageName ?: return
        if (isRadioPackage(pkg)) {
            _fmFrequencyText.value = null
            _fmStationText.value = null
        }
    }

    private fun isRadioPackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return lower == FM_RADIO_PACKAGE ||
            lower.contains("fmradio") ||
            lower.contains("qf.radio") ||
            (lower.startsWith("com.qf.") && lower.contains("radio"))
    }

    private fun maybeExtractFmFrequency(sbn: StatusBarNotification) {
        if (!isRadioPackage(sbn.packageName)) return
        val notif = sbn.notification ?: return
        val chunks = mutableListOf<String>()
        notif.tickerText?.toString()?.takeIf { it.isNotBlank() }?.let { chunks += it }

        val extras: Bundle? = notif.extras
        if (extras != null) {
            val keys = listOf(
                Notification.EXTRA_TITLE,
                Notification.EXTRA_TEXT,
                Notification.EXTRA_SUB_TEXT,
                Notification.EXTRA_INFO_TEXT,
                Notification.EXTRA_SUMMARY_TEXT,
                Notification.EXTRA_BIG_TEXT,
                Notification.EXTRA_TITLE_BIG,
            )
            for (k in keys) {
                extras.getCharSequence(k)?.toString()?.takeIf { it.isNotBlank() }?.let { chunks += it }
            }
        }

        // Algunos firmwares TS10/QF muestran la frecuencia solo dentro de RemoteViews
        extractTextsFromRemoteViews(notif.contentView, chunks)
        extractTextsFromRemoteViews(notif.bigContentView, chunks)

        val combined = chunks.distinct().joinToString(" | ")
        if (combined.isNotBlank()) {
            onFmDebugEvent?.invoke("Notif[${sbn.packageName}]: $combined")
        }

        val match = FM_FREQ_REGEX.find(combined)
        if (match != null) {
            val raw = match.groupValues[1].ifBlank { match.groupValues[2] }
            val freq = "${raw.replace(',', '.')} MHz"
            _fmFrequencyText.value = freq
            val remainder = combined.replace(match.value, "").replace("|", " ").trim()
            if (remainder.length in 2..40 && !remainder.equals("Radio FM", ignoreCase = true)) {
                _fmStationText.value = remainder
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractTextsFromRemoteViews(rv: RemoteViews?, out: MutableList<String>) {
        if (rv == null) return
        try {
            val actionsField = RemoteViews::class.java.getDeclaredField("mActions")
            actionsField.isAccessible = true
            val actions = actionsField.get(rv) as? List<*> ?: return
            for (action in actions) {
                if (action == null) continue
                val cls = action.javaClass
                val valueField = runCatching { cls.getDeclaredField("value") }.getOrNull() ?: continue
                valueField.isAccessible = true
                val v = valueField.get(action)
                if (v is CharSequence && v.isNotBlank()) {
                    out += v.toString().trim()
                }
            }
        } catch (_: Throwable) {
        }
    }

    companion object {
        const val FM_RADIO_PACKAGE = "com.android.fmradio.ext"
        private val FM_FREQ_REGEX = Regex(
            """\b((?:8[7-9]|9\d|10[0-8])[.,]\d{1,2})\s*(?:MHz|FM)?\b|\b((?:8[7-9]|9\d|10[0-8]))\s*(?:MHz|FM)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _fmFrequencyText = MutableStateFlow<String?>(null)
        val fmFrequencyText: StateFlow<String?> = _fmFrequencyText.asStateFlow()

        private val _fmStationText = MutableStateFlow<String?>(null)
        val fmStationText: StateFlow<String?> = _fmStationText.asStateFlow()

        var onConnectionChanged: ((Boolean) -> Unit)? = null
        var onFmDebugEvent: ((String) -> Unit)? = null
    }
}
