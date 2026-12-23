package com.bguerrero.imprezalauncher.connectivity

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import com.bguerrero.imprezalauncher.adb.LocalAdbClient
import com.bguerrero.imprezalauncher.data.ConnectivityStrategy
import com.bguerrero.imprezalauncher.data.ZlinkBlockStrategy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

data class ConnectivitySnapshot(
    val wifiEnabled: Boolean = false,
    val wifiConnected: Boolean = false,
    val wifiName: String? = null,
    val wifiMessage: String = "Consultando red Wi-Fi…",
    val locationPermissionGranted: Boolean = false,
    val locationEnabled: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val bluetoothDeviceNames: List<String> = emptyList(),
    val bluetoothMessage: String = "Consultando Bluetooth…",
    val isBusy: Boolean = false,
    val zlinkMessage: String = "Protección de inicio automático desactivada",
    val zlinkMessageId: Long = 0L,
)

data class ConnectivityOperationResult(
    val success: Boolean,
    val message: String,
)

class ConnectivityRepository(context: Context) {

    private val appContext = context.applicationContext
    private val wifiManager =
        appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val bluetoothAdapter =
        (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val adbClient = LocalAdbClient(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val profileProxies = mutableMapOf<Int, BluetoothProfile>()
    private val _state = MutableStateFlow(ConnectivitySnapshot())
    val state: StateFlow<ConnectivitySnapshot> = _state.asStateFlow()

    @Volatile
    private var zlinkProtectionEnabled = false

    @Volatile
    private var zlinkStrategy = ZlinkBlockStrategy.NONE

    @Volatile
    private var adbPort = 5555

    private var overlayApplied: Boolean? = null
    private var overlayAppliedPort: Int? = null
    private var lastForceStopAtMs = 0L
    private var nextZlinkMessageId = 0L

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            profileProxies[profile] = proxy
            refresh()
        }

        override fun onServiceDisconnected(profile: Int) {
            profileProxies.remove(profile)
            refresh()
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (
                action == BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED ||
                action == BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED
            ) {
                if (
                    intent.getIntExtra(BluetoothProfile.EXTRA_STATE, BluetoothProfile.STATE_DISCONNECTED) ==
                    BluetoothProfile.STATE_CONNECTED
                ) {
                    onPhoneAudioConnected()
                }
            }
            refresh()
        }
    }

    init {
        try {
            registerReceiver()
            requestBluetoothProfiles()
            refresh()
        } catch (_: Throwable) {
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private fun registerReceiver() {
        val filter = IntentFilter().apply {
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            appContext.registerReceiver(receiver, filter)
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestBluetoothProfiles() {
        val adapter = bluetoothAdapter ?: return
        try {
            adapter.getProfileProxy(appContext, profileListener, BluetoothProfile.A2DP)
            adapter.getProfileProxy(appContext, profileListener, BluetoothProfile.HEADSET)
        } catch (error: SecurityException) {
            updateBluetoothMessage(
                "No se pudieron consultar perfiles Bluetooth: ${error.message ?: "permiso denegado"}",
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun refresh() {
        val locationPermissionGranted =
            appContext.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        val locationEnabled = try {
            locationManager?.isLocationEnabled == true
        } catch (_: SecurityException) {
            false
        }

        var wifiEnabled = false
        val wifiConnected = try {
            val network = connectivityManager?.activeNetworkInfo
            network?.let { it.isConnected && it.type == ConnectivityManager.TYPE_WIFI } == true
        } catch (_: SecurityException) {
            false
        }
        var wifiName: String? = null
        var wifiMessage = "Wi-Fi no disponible"
        try {
            wifiEnabled = wifiManager?.isWifiEnabled == true
            wifiMessage = when {
                wifiManager == null -> "Wi-Fi no disponible"
                !wifiEnabled -> "Wi-Fi apagado"
                !locationPermissionGranted -> "Permite ubicación para mostrar el nombre de la red"
                !locationEnabled -> "Activa Ubicación para mostrar el nombre de la red"
                else -> {
                    val info = wifiManager.connectionInfo
                    val ssid = info?.ssid
                        ?.trim('"')
                        ?.takeIf { it.isNotBlank() && !it.equals("<unknown ssid>", ignoreCase = true) }
                    if (info != null && info.networkId != -1 && ssid != null) {
                        wifiName = ssid
                        "Conectado"
                    } else {
                        "Sin red Wi-Fi conectada"
                    }
                }
            }
        } catch (error: SecurityException) {
            wifiMessage = "No se pudo leer la red Wi-Fi: ${error.message ?: "permiso denegado"}"
        }

        var bluetoothEnabled = false
        var bluetoothMessage = "Bluetooth no disponible"
        var deviceNames = emptyList<String>()
        try {
            bluetoothEnabled = bluetoothAdapter?.isEnabled == true
            bluetoothMessage = when {
                bluetoothAdapter == null -> "Bluetooth no disponible"
                !bluetoothEnabled -> "Bluetooth apagado"
                else -> "Bluetooth activo"
            }
            if (bluetoothEnabled) deviceNames = connectedBluetoothDeviceNames()
        } catch (error: SecurityException) {
            bluetoothMessage =
                "No se pudieron leer dispositivos Bluetooth: ${error.message ?: "permiso denegado"}"
        }

        _state.value = _state.value.copy(
            wifiEnabled = wifiEnabled,
            wifiConnected = wifiConnected,
            wifiName = wifiName,
            wifiMessage = wifiMessage,
            locationPermissionGranted = locationPermissionGranted,
            locationEnabled = locationEnabled,
            bluetoothEnabled = bluetoothEnabled,
            bluetoothDeviceNames = deviceNames,
            bluetoothMessage = bluetoothMessage,
        )
    }

    @SuppressLint("MissingPermission")
    private fun connectedBluetoothDeviceNames(): List<String> =
        profileProxies.values
            .flatMap { proxy -> proxy.connectedDevices.orEmpty() }
            .map { device -> device.name?.takeIf(String::isNotBlank) ?: device.address }
            .distinct()
            .sorted()

    suspend fun setWifiEnabled(
        enabled: Boolean,
        strategy: ConnectivityStrategy,
        port: Int,
    ): ConnectivityOperationResult = performOperation("Wi-Fi") {
        when (strategy) {
            ConnectivityStrategy.PUBLIC_API -> {
                val manager = wifiManager ?: throw IOException("El servicio Wi-Fi no está disponible")
                @Suppress("DEPRECATION")
                if (manager.setWifiEnabled(enabled)) {
                    if (enabled) "Solicitud de encendido enviada" else "Solicitud de apagado enviada"
                } else {
                    // En targetSdk 29 Android restringe setWifiEnabled; intentar fallback vía ADB local
                    adbClient.setWifiEnabled(port, enabled)
                }
            }
            ConnectivityStrategy.LOCAL_ADB -> adbClient.setWifiEnabled(port, enabled)
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun setBluetoothEnabled(
        enabled: Boolean,
        strategy: ConnectivityStrategy,
        port: Int,
    ): ConnectivityOperationResult = performOperation("Bluetooth") {
        when (strategy) {
            ConnectivityStrategy.PUBLIC_API -> {
                val adapter = bluetoothAdapter ?: throw IOException("El adaptador Bluetooth no está disponible")
                @Suppress("DEPRECATION")
                val accepted = if (enabled) adapter.enable() else adapter.disable()
                if (accepted) {
                    if (enabled) "Solicitud de encendido enviada" else "Solicitud de apagado enviada"
                } else {
                    adbClient.setBluetoothEnabled(port, enabled)
                }
            }
            ConnectivityStrategy.LOCAL_ADB -> adbClient.setBluetoothEnabled(port, enabled)
        }
    }

    private suspend fun performOperation(
        label: String,
        operation: suspend () -> String,
    ): ConnectivityOperationResult {
        _state.value = _state.value.copy(isBusy = true)
        return try {
            val detail = operation()
            delay(350)
            refresh()
            val message = "$label: $detail"
            updateBluetoothMessageIfNeeded(label, message)
            ConnectivityOperationResult(true, message)
        } catch (error: IOException) {
            val message = "$label: ${error.message ?: "no se pudo cambiar el estado"}"
            updateOperationMessage(label, message)
            ConnectivityOperationResult(false, message)
        } catch (error: SecurityException) {
            val message = "$label: permiso denegado. ${error.message.orEmpty()}".trim()
            updateOperationMessage(label, message)
            ConnectivityOperationResult(false, message)
        } finally {
            _state.value = _state.value.copy(isBusy = false)
        }
    }

    private fun updateBluetoothMessageIfNeeded(label: String, message: String) {
        if (label == "Bluetooth") updateBluetoothMessage(message)
        else _state.value = _state.value.copy(wifiMessage = message)
    }

    private fun updateOperationMessage(label: String, message: String) {
        if (label == "Bluetooth") updateBluetoothMessage(message)
        else _state.value = _state.value.copy(wifiMessage = message)
    }

    private fun updateBluetoothMessage(message: String) {
        _state.value = _state.value.copy(bluetoothMessage = message)
    }

    suspend fun applyZlinkSettings(
        enabled: Boolean,
        strategy: ZlinkBlockStrategy,
        port: Int,
    ): ConnectivityOperationResult {
        val shouldBlockOverlay = enabled && strategy == ZlinkBlockStrategy.DENY_OVERLAY
        val messages = mutableListOf<String>()
        var success = true

        if (overlayApplied == true && (!shouldBlockOverlay || overlayAppliedPort != port)) {
            val previousPort = overlayAppliedPort
            try {
                if (previousPort != null) adbClient.setZlinkOverlayBlocked(previousPort, blocked = false)
                overlayApplied = false
                overlayAppliedPort = null
            } catch (error: IOException) {
                success = false
                messages += "No se pudo restaurar el permiso de superposición: ${error.message.orEmpty()}".trim()
            } catch (error: SecurityException) {
                success = false
                messages += "No se pudo restaurar el permiso de superposición: ${error.message.orEmpty()}".trim()
            }
        }

        if (
            shouldBlockOverlay &&
            overlayApplied != true &&
            (overlayAppliedPort == null || overlayAppliedPort == port)
        ) {
            try {
                adbClient.setZlinkOverlayBlocked(port, blocked = true)
                overlayApplied = true
                overlayAppliedPort = port
            } catch (error: IOException) {
                success = false
                messages += "No se pudo bloquear la superposición con ADB local: ${error.message.orEmpty()}".trim()
            } catch (error: SecurityException) {
                success = false
                messages += "No se pudo bloquear la superposición con ADB local: ${error.message.orEmpty()}".trim()
            }
        }

        zlinkProtectionEnabled = enabled && strategy != ZlinkBlockStrategy.NONE
        zlinkStrategy = strategy
        adbPort = port
        val status = when {
            messages.isNotEmpty() -> messages.joinToString(" ")
            !zlinkProtectionEnabled -> "Protección de inicio automático desactivada"
            strategy == ZlinkBlockStrategy.ZLINK_SETTING ->
                "Abre Zlink y desactiva el inicio automático desde sus ajustes; no se modifica automáticamente."
            strategy == ZlinkBlockStrategy.DENY_OVERLAY ->
                "Permiso SYSTEM_ALERT_WINDOW de Zlink denegado mediante ADB local."
            else -> "Zlink se detendrá al conectar un dispositivo de audio Bluetooth (A2DP/HFP)."
        }
        publishZlinkMessage(status)

        if (success && zlinkProtectionEnabled && strategy == ZlinkBlockStrategy.FORCE_STOP_ON_BT &&
            _state.value.bluetoothDeviceNames.isNotEmpty()
        ) {
            onPhoneAudioConnected()
        }
        return ConnectivityOperationResult(success, status)
    }

    private fun onPhoneAudioConnected() {
        if (!zlinkProtectionEnabled || zlinkStrategy != ZlinkBlockStrategy.FORCE_STOP_ON_BT) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastForceStopAtMs < 2_000L) return
        lastForceStopAtMs = now

        scope.launch {
            try {
                val detail = adbClient.forceStopZlink(adbPort)
                publishZlinkMessage("Conexión Bluetooth detectada; Zlink detenido. $detail", notifyUser = true)
            } catch (error: IOException) {
                publishZlinkMessage(
                    "No se pudo detener Zlink tras conectar Bluetooth: ${error.message.orEmpty()}".trim(),
                    notifyUser = true,
                )
            } catch (error: SecurityException) {
                publishZlinkMessage(
                    "No se pudo detener Zlink tras conectar Bluetooth: ${error.message.orEmpty()}".trim(),
                    notifyUser = true,
                )
            }
        }
    }

    private fun publishZlinkMessage(message: String, notifyUser: Boolean = false) {
        if (notifyUser) nextZlinkMessageId++
        _state.value = _state.value.copy(
            zlinkMessage = message,
            zlinkMessageId = if (notifyUser) nextZlinkMessageId else _state.value.zlinkMessageId,
        )
    }

    fun openZlink(): ConnectivityOperationResult {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(
                ZLINK_PACKAGE,
                "com.zjinnova.android.zlink.features.main.MainActivity",
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            appContext.startActivity(intent)
            ConnectivityOperationResult(true, "Zlink abierto")
        } catch (error: android.content.ActivityNotFoundException) {
            ConnectivityOperationResult(false, "No se encontró Zlink instalado")
        } catch (error: SecurityException) {
            ConnectivityOperationResult(false, "Android bloqueó la apertura de Zlink: ${error.message.orEmpty()}")
        }
    }

    private companion object {
        const val ZLINK_PACKAGE = "com.zjinnova.zlink"
    }
}
