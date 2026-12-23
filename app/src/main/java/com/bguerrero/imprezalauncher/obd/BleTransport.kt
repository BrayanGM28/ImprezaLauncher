package com.bguerrero.imprezalauncher.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * Enlace Bluetooth Low Energy (GATT) compatible con API 29 (Android 10).
 * Soporta pares conocidos (FFF0, FFE0, 18F0, OBDLink/Veepeak) y detección genérica
 * (portado de OBDPulse).
 */
@SuppressLint("MissingPermission")
@Suppress("DEPRECATION")
class BleTransport(
    private val context: Context,
    private val adapter: BluetoothAdapter,
    override val device: ObdDevice,
) : ObdTransport {

    override val incoming = Channel<ByteArray>(Channel.UNLIMITED)

    @Volatile
    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var notifyChar: BluetoothGattCharacteristic? = null

    @Volatile
    private var open = false

    override val isOpen: Boolean
        get() = open

    private val connected = CompletableDeferred<Unit>()
    private val servicesReady = CompletableDeferred<Unit>()

    @Volatile
    private var descriptorWritten = CompletableDeferred<Unit>()

    @Volatile
    private var chunkWritten: CompletableDeferred<Unit>? = null

    private val writeMutex = Mutex()

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                connected.complete(Unit)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                val error = TransportException("Adaptador BLE desconectado ($status)")
                connected.completeExceptionally(error)
                servicesReady.completeExceptionally(error)
                descriptorWritten.completeExceptionally(error)
                chunkWritten?.completeExceptionally(error)
                if (open) {
                    open = false
                    incoming.close(error)
                }
                try {
                    g.close()
                } catch (_: Exception) {
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                servicesReady.complete(Unit)
            } else {
                servicesReady.completeExceptionally(TransportException("Falló descubrimiento GATT ($status)"))
            }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            descriptorWritten.complete(Unit)
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            chunkWritten?.complete(Unit)
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            val value = c.value ?: return
            incoming.trySend(value.copyOf())
        }
    }

    override suspend fun open() {
        val remote: BluetoothDevice = adapter.getRemoteDevice(device.address)
        try {
            adapter.cancelDiscovery()
        } catch (_: SecurityException) {
        }

        val g = remote.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
            ?: throw TransportException("No se pudo iniciar la conexión BLE")
        gatt = g

        try {
            withTimeout(15_000) { connected.await() }
            delay(300)
            if (!g.discoverServices()) throw TransportException("No se pudo descubrir servicios BLE")
            withTimeout(15_000) { servicesReady.await() }

            selectCharacteristics(g)
            val notify = notifyChar
                ?: throw TransportException("Dispositivo BLE sin puerto serie ELM327")
            if (writeChar == null) throw TransportException("Característica de escritura BLE no encontrada")

            enableNotifications(g, notify)
            open = true
        } catch (e: TimeoutCancellationException) {
            close()
            throw TransportException("Tiempo agotado al conectar por BLE", e)
        } catch (e: TransportException) {
            close()
            throw e
        } catch (e: SecurityException) {
            close()
            throw TransportException("Falta permiso Bluetooth", e)
        }
    }

    private fun selectCharacteristics(g: BluetoothGatt) {
        for ((service, notify, write) in KNOWN_PAIRS) {
            val s = g.getService(service) ?: continue
            val n = s.getCharacteristic(notify) ?: continue
            val w = s.getCharacteristic(write) ?: continue
            notifyChar = n
            writeChar = w
            return
        }
        for (s in g.services) {
            if (s.uuid in IGNORED_SERVICES) continue
            val n = s.characteristics.firstOrNull { (it.properties and (PROP_NOTIFY or PROP_INDICATE)) != 0 }
            val w = s.characteristics.firstOrNull { (it.properties and (PROP_WRITE or PROP_WRITE_NR)) != 0 }
            if (n != null && w != null) {
                notifyChar = n
                writeChar = w
                return
            }
        }
    }

    private suspend fun enableNotifications(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
        g.setCharacteristicNotification(c, true)
        val cccd = c.getDescriptor(CCCD_UUID) ?: return
        cccd.value = if ((c.properties and PROP_NOTIFY) != 0) {
            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        } else {
            BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        }
        descriptorWritten = CompletableDeferred()
        if (g.writeDescriptor(cccd)) {
            withTimeoutOrNull(5_000) { descriptorWritten.await() }
        }
    }

    override suspend fun write(data: ByteArray) {
        val g = gatt ?: throw TransportException("Sin conexión BLE")
        val c = writeChar ?: throw TransportException("Sin característica de escritura BLE")
        val type = if ((c.properties and PROP_WRITE_NR) != 0) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }

        writeMutex.withLock {
            var offset = 0
            while (offset < data.size) {
                val end = minOf(offset + 20, data.size)
                val chunk = data.copyOfRange(offset, end)
                val done = CompletableDeferred<Unit>()
                chunkWritten = done
                c.writeType = type
                c.value = chunk
                var started = g.writeCharacteristic(c)
                if (!started) {
                    delay(40)
                    c.writeType = type
                    c.value = chunk
                    started = g.writeCharacteristic(c)
                    if (!started) throw TransportException("Error al escribir en adaptador BLE")
                }
                withTimeoutOrNull(300) { done.await() }
                offset = end
            }
        }
    }

    override fun close() {
        open = false
        val g = gatt
        gatt = null
        try {
            g?.disconnect()
        } catch (_: Exception) {
        }
        try {
            g?.close()
        } catch (_: Exception) {
        }
        incoming.close()
    }

    companion object {
        private const val PROP_NOTIFY = BluetoothGattCharacteristic.PROPERTY_NOTIFY
        private const val PROP_INDICATE = BluetoothGattCharacteristic.PROPERTY_INDICATE
        private const val PROP_WRITE = BluetoothGattCharacteristic.PROPERTY_WRITE
        private const val PROP_WRITE_NR = BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE

        private fun uuid16(short: String): UUID = UUID.fromString("0000$short-0000-1000-8000-00805f9b34fb")

        val CCCD_UUID: UUID = uuid16("2902")

        private val KNOWN_PAIRS: List<Triple<UUID, UUID, UUID>> = listOf(
            Triple(uuid16("fff0"), uuid16("fff1"), uuid16("fff2")),
            Triple(uuid16("ffe0"), uuid16("ffe1"), uuid16("ffe1")),
            Triple(uuid16("18f0"), uuid16("2af0"), uuid16("2af1")),
            Triple(
                UUID.fromString("e7810a71-73ae-499d-8c15-faa9aef0c3f2"),
                UUID.fromString("bef8d6c9-9c21-4c9e-b632-bd58c1009f9f"),
                UUID.fromString("bef8d6c9-9c21-4c9e-b632-bd58c1009f9f"),
            ),
        )

        private val IGNORED_SERVICES: Set<UUID> = setOf(
            uuid16("1800"),
            uuid16("1801"),
            uuid16("180a"),
            uuid16("180f"),
        )
    }
}
