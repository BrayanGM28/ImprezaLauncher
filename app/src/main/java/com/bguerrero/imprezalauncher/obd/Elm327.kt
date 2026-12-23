package com.bguerrero.imprezalauncher.obd

import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

data class ElmInitResult(
    val elmVersion: String,
    val protocol: String,
    val ecuOk: Boolean,
    val supportedPids: Set<Int>,
    val message: String?,
)

/**
 * Sesión ELM327 serializada con Mutex (portada de OBDPulse).
 * Maneja ATZ, ATE0, ATL0, ATS0, ATH0, ATAT1, ATSP0, 0100/0120/0140/0160 y ATRV.
 */
class Elm327(private val transport: ObdTransport) {

    private val mutex = Mutex()

    @Volatile
    var consecutiveTimeouts: Int = 0
        private set

    suspend fun send(command: String, timeoutMs: Long = 2_500): String = mutex.withLock {
        drainStale()
        transport.write((command + "\r").toByteArray(Charsets.US_ASCII))

        val received = StringBuilder()
        val gotPrompt = withTimeoutOrNull(timeoutMs) {
            while (true) {
                val chunk = try {
                    transport.incoming.receive()
                } catch (e: ClosedReceiveChannelException) {
                    throw TransportException("Conexión OBD perdida", e)
                }
                received.append(String(chunk, Charsets.ISO_8859_1))
                if (received.indexOf(">") >= 0) break
            }
            true
        }

        val text = received.toString().substringBefore('>').replace("\u0000", "")
        if (gotPrompt == null) {
            consecutiveTimeouts++
            delay(200)
            drainStale()
        } else {
            consecutiveTimeouts = 0
        }
        text
    }

    private fun drainStale() {
        while (true) {
            val r = transport.incoming.tryReceive()
            if (r.isClosed) throw TransportException("Conexión OBD perdida")
            if (r.isFailure) break
        }
    }

    suspend fun initialize(protocol: String = "0"): ElmInitResult {
        send("ATZ", 4_500)
        delay(350)
        for (cmd in listOf("ATE0", "ATL0", "ATS0", "ATH0", "ATAT1")) {
            send(cmd, 2_000)
        }
        val ati = lines(send("ATI", 2_000))
        val version = ati.lastOrNull { it.contains("ELM", ignoreCase = true) }
            ?: ati.lastOrNull()
            ?: "ELM327"
        send("ATSP$protocol", 2_000)

        val first = send("0100", 12_000)
        val upper = first.uppercase(Locale.US)
        val ecuOk = dataLines(first, "0100").any { it.startsWith("4100") }
        val protocolName = lines(send("ATDP", 2_000)).lastOrNull().orEmpty().ifEmpty { "AUTO" }

        val supported = if (ecuOk) supportedPids() else emptySet()
        val msg = if (ecuOk) null else when {
            "UNABLE" in upper -> "Sin comunicación con la ECU"
            "NO DATA" in upper -> "La ECU no respondió (encendido ON)"
            "CAN ERROR" in upper -> "Error en bus CAN"
            else -> "ECU sin respuesta"
        }

        return ElmInitResult(
            elmVersion = version,
            protocol = protocolName,
            ecuOk = ecuOk,
            supportedPids = supported,
            message = msg,
        )
    }

    suspend fun supportedPids(): Set<Int> {
        val result = sortedSetOf<Int>()
        var base = 0x00
        while (base <= 0x60) {
            val responses = queryMode01(base, timeoutMs = 3_500)
            if (responses.isEmpty()) break
            for (d in responses) {
                if (d.size < 4) continue
                val mask = (d[0].toLong() shl 24) or
                    (d[1].toLong() shl 16) or
                    (d[2].toLong() shl 8) or
                    d[3].toLong()
                for (i in 0 until 32) {
                    if (((mask ushr (31 - i)) and 1L) == 1L) {
                        result += base + i + 1
                    }
                }
            }
            if (!result.contains(base + 0x20)) break
            base += 0x20
        }
        return result
    }

    suspend fun queryMode01(pid: Int, timeoutMs: Long = 1_800): List<IntArray> {
        val cmd = String.format(Locale.US, "01%02X", pid)
        val prefix = String.format(Locale.US, "41%02X", pid)
        val raw = send(cmd, timeoutMs)
        return dataLines(raw, cmd)
            .filter { it.startsWith(prefix) }
            .map { hexToInts(it.substring(4)) }
    }

    suspend fun readVariable(variable: ObdVariable): Double? {
        val pid = variable.pid ?: return null
        val formula = variable.formula ?: return null
        val data = queryMode01(pid).firstOrNull { it.size >= variable.bytes } ?: return null
        val v = formula(data)
        return if (v.isNaN() || v.isInfinite()) null else v
    }

    suspend fun readVoltage(): Double? {
        val raw = send("ATRV", 1_800)
        val match = Regex("""(\d+(?:[.,]\d+)?)\s*V""", RegexOption.IGNORE_CASE).find(raw) ?: return null
        return match.groupValues[1].replace(',', '.').toDoubleOrNull()
    }

    companion object {
        private val HEX = Regex("^[0-9A-F]+$")
        private val FRAME_INDEX = Regex("^[0-9A-F]:(.*)$")

        fun lines(raw: String): List<String> =
            raw.split('\r', '\n').map { it.trim() }.filter { it.isNotEmpty() }

        fun dataLines(raw: String, command: String): List<String> {
            val cmd = command.replace(" ", "").uppercase(Locale.US)
            val out = mutableListOf<String>()
            for (original in lines(raw)) {
                var line = original.replace(" ", "").uppercase(Locale.US)
                if (line == cmd) continue
                val m = FRAME_INDEX.matchEntire(line)
                if (m != null) line = m.groupValues[1]
                if (line.isEmpty() || !HEX.matches(line) || line.length % 2 != 0) continue
                out += line
            }
            return out
        }

        fun hexToInts(hex: String): IntArray =
            IntArray(hex.length / 2) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16) }
    }
}
