package com.bguerrero.imprezalauncher.core

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

/** Modos principales de pantalla (§5 + modos dedicados solicitados). */
enum class ScreenMode(val label: String, val railLabel: String) {
    BASE("Base", "Base"),
    MULTIMEDIA("Multimedia + Maps", "Multim."),
    MAP("Solo Maps", "Mapa"),
    SOLO_MULTIMEDIA("Solo Multimedia", "Media"),
    ;

    fun next(): ScreenMode = when (this) {
        BASE -> MULTIMEDIA
        MULTIMEDIA -> MAP
        MAP -> SOLO_MULTIMEDIA
        SOLO_MULTIMEDIA -> BASE
    }
}

/** Severidad de alertas OBD y mantenimiento (§11). */
enum class AlertSeverity {
    NORMAL,
    WARNING,
    CRITICAL,
}

/** Zonas visuales sobre la imagen recortada del Impreza (coordenadas normalizadas 0..1). */
enum class CarZone(val normX: Float, val normY: Float) {
    /** Punto del capó calculado desde (700, 590) en pngwing.com.png tras recorte. */
    HOOD(0.3049f, 0.4103f),
    /** Parrilla / aire de admisión. */
    GRILLE(0.185f, 0.615f),
    /** Zona lateral bajo el capó / batería. */
    BATTERY(0.415f, 0.465f),
}

/** Variable mostrada en un dial circular de 270° (§7.2 y §11). */
@Immutable
data class GaugeMetricState(
    val id: String,
    val label: String,
    val valueText: String,
    val unit: String,
    val progress: Float, // 0f..1f
    val severity: AlertSeverity = AlertSeverity.NORMAL,
    val zone: CarZone = CarZone.HOOD,
)

/** Alerta visual activa sobre la silueta del carro (§7.2). */
@Immutable
data class CarAlertState(
    val id: String,
    val shortBadge: String,      // Ej: "108 °C" para el botón Inicio
    val pillText: String,        // Ej: "Temp. alta · 108 °C"
    val severity: AlertSeverity,
    val zone: CarZone,
)

/** Acceso directo en página 2 del panel superior derecho (§7.3). */
@Immutable
data class ShortcutItem(
    val id: String,
    val label: String,
    val packageName: String,
    val badgeColorHex: Long,
    val glyph: String,
    val icon: ImageBitmap? = null,
)

/** Fuentes multimedia seleccionables desde el botón Fuente (§7.4). */
enum class MediaSourceId(val label: String, val supportsSeek: Boolean) {
    YOUTUBE_MUSIC("YouTube Music", true),
    YOUTUBE("YouTube", true),
    SPOTIFY("Spotify", true),
    RADIO_FM("Radio FM", false),
    XUPER("Xuper", true),
    LOCAL_MUSIC("Música local", true),
}

/** Estado de reproducción para la UI del reproductor (§7.4 y §12). */
@Immutable
data class MediaUiState(
    val source: MediaSourceId = MediaSourceId.YOUTUBE_MUSIC,
    val title: String = "Sin reproducción",
    val artist: String = "Selecciona una fuente o pulsa reproducir",
    val artwork: ImageBitmap? = null,
    val isPlaying: Boolean = false,
    val positionSec: Int = 0,
    val durationSec: Int = 0,
    val canSeek: Boolean = true,
    val shuffleOn: Boolean = false,
    val repeatOn: Boolean = false,
    val hasActiveSession: Boolean = false,
    val hasNotificationAccess: Boolean = false,
    val activePackageName: String? = null,
    val hasShuffleAction: Boolean = false,
    val hasRepeatAction: Boolean = false,
)

/** Datos estáticos realistas para validar la UI en el hito M1. */
object M1SampleData {
    val defaultGauges = listOf(
        GaugeMetricState(
            id = "coolant",
            label = "Refrigerante",
            valueText = "91",
            unit = "°C",
            progress = (91f - 40f) / (130f - 40f),
            severity = AlertSeverity.NORMAL,
            zone = CarZone.HOOD,
        ),
        GaugeMetricState(
            id = "battery",
            label = "Batería",
            valueText = "14.1",
            unit = "V",
            progress = (14.1f - 10f) / (16f - 10f),
            severity = AlertSeverity.NORMAL,
            zone = CarZone.BATTERY,
        ),
        GaugeMetricState(
            id = "load",
            label = "Carga motor",
            valueText = "34",
            unit = "%",
            progress = 0.34f,
            severity = AlertSeverity.NORMAL,
            zone = CarZone.HOOD,
        ),
        GaugeMetricState(
            id = "iat",
            label = "Admisión",
            valueText = "38",
            unit = "°C",
            progress = 38f / 80f,
            severity = AlertSeverity.NORMAL,
            zone = CarZone.GRILLE,
        ),
    )

    val alertGauges = listOf(
        GaugeMetricState(
            id = "coolant",
            label = "Refrigerante",
            valueText = "108",
            unit = "°C",
            progress = (108f - 40f) / (130f - 40f),
            severity = AlertSeverity.WARNING,
            zone = CarZone.HOOD,
        ),
        GaugeMetricState(
            id = "battery",
            label = "Batería",
            valueText = "14.0",
            unit = "V",
            progress = (14.0f - 10f) / (16f - 10f),
            severity = AlertSeverity.NORMAL,
            zone = CarZone.BATTERY,
        ),
        GaugeMetricState(
            id = "load",
            label = "Carga motor",
            valueText = "78",
            unit = "%",
            progress = 0.78f,
            severity = AlertSeverity.NORMAL,
            zone = CarZone.HOOD,
        ),
        GaugeMetricState(
            id = "iat",
            label = "Admisión",
            valueText = "52",
            unit = "°C",
            progress = 52f / 80f,
            severity = AlertSeverity.NORMAL,
            zone = CarZone.GRILLE,
        ),
    )

    val sampleAlert = CarAlertState(
        id = "coolant_high",
        shortBadge = "108 °C",
        pillText = "Temp. alta · 108 °C",
        severity = AlertSeverity.WARNING,
        zone = CarZone.HOOD,
    )

    val defaultShortcuts = listOf(
        ShortcutItem("maps", "Maps", "com.google.android.apps.maps", 0xFF1F6FEB, "M"),
        ShortcutItem("waze", "Waze", "com.waze", 0xFF0099D6, "W"),
        ShortcutItem("ytm", "YT Music", "com.google.android.apps.youtube.music", 0xFFD93025, "♫"),
        ShortcutItem("obd", "OBDPulse", "com.nguevara.obdpulse", 0xFF1E8E68, "O"),
        ShortcutItem("youtube", "YouTube", "com.google.android.youtube", 0xFFB71C1C, "▶"),
        ShortcutItem("chrome", "Chrome", "com.android.chrome", 0xFF3949AB, "C"),
    )

    val sampleMedia = MediaUiState(
        source = MediaSourceId.YOUTUBE_MUSIC,
        title = "Midnight City",
        artist = "M83 · Hurry Up, We're Dreaming",
        isPlaying = true,
        positionSec = 94,
        durationSec = 243,
        canSeek = true,
        shuffleOn = false,
        repeatOn = true,
    )
}
