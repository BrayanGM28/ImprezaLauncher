package com.bguerrero.imprezalauncher.obd

import kotlinx.coroutines.channels.Channel

/** Tipo de enlace físico con el adaptador ELM327 (portado de OBDPulse). */
enum class LinkType(val label: String) {
    CLASSIC("Clásico"),
    BLE("BLE"),
    DEMO("Demo"),
}

/** Adaptador encontrado o guardado como último usado. */
data class ObdDevice(
    val name: String,
    val address: String,
    val type: LinkType,
    val bonded: Boolean = false,
) {
    val looksLikeObd: Boolean
        get() {
            val n = name.uppercase()
            return OBD_HINTS.any { n.contains(it) }
        }

    companion object {
        private val OBD_HINTS = listOf(
            "OBD", "ELM", "VLINK", "V-LINK", "VEEPEAK", "VGATE", "KONNWEI",
            "ICAR", "CARISTA", "OBDLINK", "SCAN", "KW90", "KW902", "BLE-OBD",
        )
    }
}

/** Canal de bytes crudos con el adaptador ELM327. */
interface ObdTransport {
    val device: ObdDevice
    val incoming: Channel<ByteArray>
    val isOpen: Boolean

    suspend fun open()
    suspend fun write(data: ByteArray)
    fun close()
}

class TransportException(message: String, cause: Throwable? = null) : Exception(message, cause)
