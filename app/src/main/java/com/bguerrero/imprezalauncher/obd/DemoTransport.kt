package com.bguerrero.imprezalauncher.obd

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Simulador ELM327 completo con respuestas ASCII reales (portado de OBDPulse).
 * Incluye opción de simular temperatura alta para probar alertas visuales en el carro.
 */
class DemoTransport(
    private val simulateOverheatProvider: () -> Boolean = { false },
) : ObdTransport {

    override val device = ObdDevice("Simulador ELM327", "DEMO", LinkType.DEMO)
    override val incoming = Channel<ByteArray>(Channel.UNLIMITED)

    @Volatile
    private var open = false
    override val isOpen: Boolean
        get() = open

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val pending = StringBuilder()
    private val car = DemoCarPhysics()

    private var echo = true
    private var spaces = true

    override suspend fun open() {
        delay(350)
        open = true
    }

    override suspend fun write(data: ByteArray) {
        if (!open) throw TransportException("Simulador cerrado")
        pending.append(String(data, Charsets.US_ASCII))
        while (true) {
            val idx = pending.indexOf("\r")
            if (idx < 0) break
            val raw = pending.substring(0, idx)
            pending.delete(0, idx + 1)
            val cmd = raw.trim().uppercase(Locale.US).replace(" ", "")
            if (cmd.isEmpty()) continue
            val reply = respond(cmd)
            val echoed = if (echo) "$raw\r" else ""
            val latency = if (cmd.startsWith("AT")) 10L else 28L + Random.nextLong(0, 20)
            scope.launch {
                delay(latency)
                incoming.trySend("$echoed$reply\r\r>".toByteArray(Charsets.US_ASCII))
            }
        }
    }

    override fun close() {
        open = false
        scope.cancel()
        incoming.close()
    }

    private fun respond(cmd: String): String {
        if (cmd.startsWith("AT")) return respondAt(cmd.substring(2))
        car.update(simulateOverheatProvider())
        return when {
            cmd.length >= 4 && cmd.startsWith("01") -> mode01(cmd.substring(2, 4).toInt(16))
            else -> "NO DATA"
        }
    }

    private fun respondAt(at: String): String = when (at) {
        "Z" -> {
            echo = true
            spaces = true
            "\r\rELM327 v1.5"
        }
        "I" -> "ELM327 v1.5"
        "E0" -> { echo = false; "OK" }
        "E1" -> { echo = true; "OK" }
        "S0" -> { spaces = false; "OK" }
        "S1" -> { spaces = true; "OK" }
        "RV" -> String.format(Locale.US, "%.1fV", car.voltage)
        "DPN" -> "A6"
        "DP" -> "AUTO, ISO 15765-4 (CAN 11/500)"
        else -> "OK"
    }

    private val supported = sortedSetOf(
        0x04, 0x05, 0x06, 0x07, 0x0A, 0x0B, 0x0C, 0x0D, 0x0F, 0x10, 0x11,
        0x2F, 0x42, 0x46, 0x5C,
    )

    private fun mode01(pid: Int): String {
        if (pid % 0x20 == 0) return ("41" + hex(pid) + bitmap(pid)).spaced()
        if (pid !in supported) return "NO DATA"
        val data = pidData(pid) ?: return "NO DATA"
        return ("41" + hex(pid) + data).spaced()
    }

    private fun bitmap(base: Int): String {
        var mask = 0L
        for (i in 0 until 32) {
            val pid = base + i + 1
            val hasPid = pid in supported
            val hasNextRange = pid == base + 0x20 && supported.any { it > base + 0x20 }
            if (hasPid || hasNextRange) mask = mask or (1L shl (31 - i))
        }
        return String.format(Locale.US, "%08X", mask)
    }

    private fun pidData(pid: Int): String? = with(car) {
        when (pid) {
            0x04 -> hex((load * 2.55).toInt())
            0x05 -> hex((coolant + 40).toInt())
            0x06 -> hex(128 + Random.nextInt(-5, 6))
            0x07 -> hex(130)
            0x0A -> hex((350.0 / 3.0).toInt())
            0x0B -> hex(map.toInt())
            0x0C -> hex4((rpm * 4).toInt())
            0x0D -> hex(speed.toInt())
            0x0F -> hex((intakeTemp + 40).toInt())
            0x10 -> hex4((maf * 100).toInt())
            0x11 -> hex((throttle * 2.55).toInt())
            0x2F -> hex((fuel * 2.55).toInt())
            0x42 -> hex4((voltage * 1000).toInt())
            0x46 -> hex(21 + 40)
            0x5C -> hex((oilTemp + 40).toInt())
            else -> null
        }
    }

    private fun String.spaced(): String = if (spaces) chunked(2).joinToString(" ") else this
    private fun hex(v: Int): String = String.format(Locale.US, "%02X", v.coerceIn(0, 255))
    private fun hex4(v: Int): String = String.format(Locale.US, "%04X", v.coerceIn(0, 65535))
}

private class DemoCarPhysics {
    private val start = System.currentTimeMillis()
    private var last = start

    var speed = 0.0
    var rpm = 820.0
    var throttle = 14.0
    var load = 26.0
    var map = 34.0
    var maf = 2.8
    var coolant = 88.0
    var oilTemp = 92.0
    var intakeTemp = 34.0
    var fuel = 68.0
    var voltage = 14.1

    fun update(simulateOverheat: Boolean) {
        val now = System.currentTimeMillis()
        val dt = ((now - last) / 1000.0).coerceIn(0.0, 1.0)
        last = now
        val runtime = (now - start) / 1000.0
        val t = runtime % 70.0

        val targetSpeed = when {
            t < 6 -> 0.0
            t < 20 -> (t - 6) * 5.2
            t < 45 -> 72 + 8 * sin(runtime / 2.8)
            t < 58 -> 72 - (t - 45) * 5.5
            else -> 0.0
        }.coerceAtLeast(0.0)

        speed += (targetSpeed - speed) * min(1.0, dt * 1.4)
        if (speed < 0.5) speed = 0.0

        val accelerating = targetSpeed > speed + 1.0
        // Comportamiento suave CVT alrededor de 1400–3200 rpm
        val targetRpm = if (speed < 1.0) 800.0 else max(1250.0, 1100.0 + speed * 24.0 + if (accelerating) 650.0 else 0.0)
        rpm += (targetRpm - rpm) * min(1.0, dt * 2.5) + Random.nextDouble(-12.0, 12.0)

        throttle = if (accelerating) 42.0 + Random.nextDouble(0.0, 10.0) else if (speed > 2) 18.0 else 11.0
        load = (22.0 + throttle * 0.9 + if (simulateOverheat) 18.0 else 0.0).coerceIn(12.0, 96.0)
        map = (30.0 + throttle * 0.85).coerceIn(25.0, 95.0)
        maf = (rpm / 120.0) * 0.82 * (map * 1.6) / (8.314 * (intakeTemp + 273.15)) * 28.97
        coolant = if (simulateOverheat) 108.0 else 90.0 + 2.0 * sin(runtime / 11.0)
        oilTemp = if (simulateOverheat) 114.0 else 94.0 + 2.0 * sin(runtime / 15.0)
        intakeTemp = if (simulateOverheat) 54.0 else 36.0 + 3.0 * sin(runtime / 9.0)
        voltage = 14.0 + Random.nextDouble(-0.15, 0.2)
    }
}
