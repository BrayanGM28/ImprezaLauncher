package com.bguerrero.imprezalauncher.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID
import kotlin.concurrent.thread

/**
 * Enlace Bluetooth Clásico (SPP / RFCOMM) con 3 estrategias de socket para clones ELM327
 * (portado de OBDPulse).
 */
@SuppressLint("MissingPermission")
class ClassicTransport(
    private val adapter: BluetoothAdapter,
    override val device: ObdDevice,
) : ObdTransport {

    override val incoming = Channel<ByteArray>(Channel.UNLIMITED)

    @Volatile
    private var socket: BluetoothSocket? = null

    @Volatile
    private var open = false

    override val isOpen: Boolean
        get() = open

    override suspend fun open() {
        withContext(Dispatchers.IO) {
            val remote: BluetoothDevice = adapter.getRemoteDevice(device.address)
            try {
                adapter.cancelDiscovery()
            } catch (_: SecurityException) {
            }

            val strategies: List<() -> BluetoothSocket> = listOf(
                { remote.createRfcommSocketToServiceRecord(SPP_UUID) },
                { remote.createInsecureRfcommSocketToServiceRecord(SPP_UUID) },
                {
                    // Canal RFCOMM 1 directo (compatible con clones ELM327 económicos)
                    val method = remote.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                    method.invoke(remote, 1) as BluetoothSocket
                },
            )

            var lastError: Exception? = null
            for (make in strategies) {
                val candidate: BluetoothSocket = try {
                    make()
                } catch (e: Exception) {
                    lastError = e
                    continue
                }
                try {
                    candidate.connect()
                    socket = candidate
                    break
                } catch (e: Exception) {
                    lastError = e
                    try {
                        candidate.close()
                    } catch (_: Exception) {
                    }
                }
            }

            val connected = socket ?: throw TransportException(
                "No se pudo conectar por Bluetooth Clásico (${lastError?.message ?: "error"})",
                lastError,
            )
            open = true
            startReader(connected)
        }
    }

    private fun startReader(s: BluetoothSocket) {
        thread(name = "obd-spp-reader", isDaemon = true) {
            val buffer = ByteArray(1024)
            var cause: Exception? = null
            try {
                val input = s.inputStream
                while (open) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (n > 0) incoming.trySend(buffer.copyOf(n))
                }
            } catch (e: IOException) {
                cause = e
            } finally {
                if (open) {
                    open = false
                    incoming.close(TransportException("Se perdió la conexión Bluetooth OBD", cause))
                }
            }
        }
    }

    override suspend fun write(data: ByteArray) {
        withContext(Dispatchers.IO) {
            val s = socket ?: throw TransportException("Sin conexión OBD")
            try {
                s.outputStream.write(data)
                s.outputStream.flush()
            } catch (e: IOException) {
                throw TransportException("Error al escribir en OBD: ${e.message}", e)
            }
        }
    }

    override fun close() {
        open = false
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        socket = null
        incoming.close()
    }

    companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
