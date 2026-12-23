package com.bguerrero.imprezalauncher.obd

import com.bguerrero.imprezalauncher.core.CarAlertState
import kotlinx.coroutines.flow.StateFlow

enum class ObdConnectionState(val label: String) {
    DISCONNECTED("Desconectado"),
    CONNECTING("Conectando…"),
    CONNECTED("Conectado"),
    ERROR("Error"),
}

data class ObdSnapshot(
    val connectionState: ObdConnectionState = ObdConnectionState.DISCONNECTED,
    val values: Map<String, Double> = emptyMap(),
    val supportedIds: Set<String> = emptySet(),
    val lastUpdateMs: Long = 0L,
    val protocol: String = "",
    val statusMessage: String = "",
    val activeAlert: CarAlertState? = null,
    val isDemo: Boolean = false,
) {
    val isConnected: Boolean
        get() = connectionState == ObdConnectionState.CONNECTED
}

/**
 * Interfaz común de la fuente de datos OBD2 (§11).
 * Permite intercambiar Demo, ELM327 Clásico, BLE o futura integración ampliada de OBDPulse.
 */
interface ObdDataSource {
    val snapshot: StateFlow<ObdSnapshot>
    fun start()
    fun stop()
}
