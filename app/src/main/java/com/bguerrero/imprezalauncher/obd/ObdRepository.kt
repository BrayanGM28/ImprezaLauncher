package com.bguerrero.imprezalauncher.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.media.ToneGenerator
import com.bguerrero.imprezalauncher.core.AlertSeverity
import com.bguerrero.imprezalauncher.core.CarAlertState
import com.bguerrero.imprezalauncher.core.CarZone
import com.bguerrero.imprezalauncher.core.RollingLogger
import com.bguerrero.imprezalauncher.data.LauncherSettings
import com.bguerrero.imprezalauncher.data.ObdLinkMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Repositorio central OBD2 (§4, §11 y §14).
 * - Soporta Demo, ELM327 Clásico (SPP) y BLE (GATT) reutilizando la capa de OBDPulse.
 * - Consulta solo variables visibles + alertas, máx. 4 Hz hacia la UI con filtro épsilon.
 * - Pausa polling con pantalla apagada/en segundo plano o motor apagado (RPM = 0).
 * - Alertas con histéresis (~2 unidades) y potencia estimada FB20 2.0i.
 */
class ObdRepository(
    private val context: Context,
    private val logger: RollingLogger? = null,
) : ObdDataSource {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val btAdapter: BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private val _snapshot = MutableStateFlow(ObdSnapshot())
    override val snapshot: StateFlow<ObdSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var settings: LauncherSettings = LauncherSettings()

    @Volatile
    private var isUiVisible: Boolean = true

    @Volatile
    private var simulateDemoAlert: Boolean = false

    @Volatile
    private var silencedAlertKey: String? = null
    private var lastSoundAlertKey: String? = null

    @Volatile
    private var manualConnectRequested: Boolean = false

    private var connectionJob: Job? = null
    private var activeTransport: ObdTransport? = null
    private var aclReceiverRegistered: Boolean = false

    // Estado de histéresis por tipo de alerta
    private val severityByAlert = mutableMapOf<String, AlertSeverity>()
    private val lastValues = mutableMapOf<String, Double>()
    private var lastUiEmitMs: Long = 0L

    private val aclReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != BluetoothDevice.ACTION_ACL_CONNECTED) return
            val dev = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
            val targetMac = settings.obdAdapterMac
            if (
                settings.obdAutoConnect &&
                !settings.obdDemoMode &&
                targetMac.isNotBlank() &&
                dev.address.equals(targetMac, ignoreCase = true)
            ) {
                restart()
            }
        }
    }

    fun applySettings(newSettings: LauncherSettings) {
        val needsRestart =
            newSettings.obdDemoMode != settings.obdDemoMode ||
                newSettings.obdLinkMode != settings.obdLinkMode ||
                newSettings.obdAdapterMac != settings.obdAdapterMac ||
                newSettings.obdAutoConnect != settings.obdAutoConnect
        settings = newSettings
        if (needsRestart && isUiVisible) {
            restart()
        }
    }

    fun setUiVisible(visible: Boolean) {
        isUiVisible = visible
        if (visible) {
            registerAclReceiverIfNeeded()
            if (connectionJob?.isActive != true) {
                start()
            }
        } else {
            // Detener polling cuando la pantalla o el launcher no están visibles (§14)
            stop()
        }
    }

    fun setSimulateDemoAlert(enabled: Boolean) {
        simulateDemoAlert = enabled
        silencedAlertKey = null
        lastSoundAlertKey = null
    }

    fun silenceCurrentAlert() {
        val alert = _snapshot.value.activeAlert ?: return
        silencedAlertKey = "${alert.id}:${alert.severity.name}"
        _snapshot.value = _snapshot.value.copy(activeAlert = null)
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<ObdDevice> {
        val adapter = btAdapter
        if (adapter == null) {
            _snapshot.value = _snapshot.value.copy(
                connectionState = ObdConnectionState.ERROR,
                statusMessage = "Bluetooth no disponible",
            )
            return emptyList()
        }
        return try {
            adapter.bondedDevices.orEmpty()
                .map { dev ->
                    val type = when (dev.type) {
                        BluetoothDevice.DEVICE_TYPE_LE -> LinkType.BLE
                        else -> LinkType.CLASSIC
                    }
                    ObdDevice(
                        name = dev.name ?: dev.address,
                        address = dev.address,
                        type = type,
                        bonded = true,
                    )
                }
                .sortedWith(compareByDescending<ObdDevice> { it.looksLikeObd }.thenBy { it.name.lowercase() })
        } catch (e: SecurityException) {
            _snapshot.value = _snapshot.value.copy(
                connectionState = ObdConnectionState.ERROR,
                statusMessage = "Falta permiso para consultar dispositivos Bluetooth: ${e.message}",
            )
            emptyList()
        }
    }

    fun connectNow() {
        manualConnectRequested = true
        restart()
    }

    override fun start() {
        if (connectionJob?.isActive == true) return
        val cfg = settings
        if (!cfg.obdDemoMode && cfg.obdAdapterMac.isBlank()) {
            _snapshot.value = ObdSnapshot(
                connectionState = ObdConnectionState.DISCONNECTED,
                statusMessage = "Sin adaptador guardado",
                isDemo = false,
            )
            return
        }
        if (!cfg.obdDemoMode && !cfg.obdAutoConnect && !manualConnectRequested) {
            _snapshot.value = ObdSnapshot(
                connectionState = ObdConnectionState.DISCONNECTED,
                statusMessage = "Conexión automática desactivada",
                isDemo = false,
            )
            return
        }

        connectionJob = scope.launch {
            var backoffMs = 2_000L
            while (isActive && isUiVisible) {
                val cur = settings
                if (!cur.obdDemoMode && !cur.obdAutoConnect && !manualConnectRequested) break
                if (!cur.obdDemoMode && cur.obdAdapterMac.isBlank()) {
                    _snapshot.value = ObdSnapshot(ObdConnectionState.DISCONNECTED, statusMessage = "Elige un adaptador OBD")
                    break
                }

                val transport = createTransport(cur)
                if (transport == null) {
                    _snapshot.value = ObdSnapshot(
                        connectionState = ObdConnectionState.ERROR,
                        statusMessage = "Bluetooth no disponible",
                        isDemo = cur.obdDemoMode,
                    )
                    delay(backoffMs)
                    backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
                    continue
                }

                activeTransport = transport
                _snapshot.value = _snapshot.value.copy(
                    connectionState = ObdConnectionState.CONNECTING,
                    statusMessage = if (cur.obdDemoMode) "Iniciando modo demo…" else "Conectando a ${cur.obdAdapterName.ifBlank { cur.obdAdapterMac }}…",
                    isDemo = cur.obdDemoMode,
                )

                try {
                    transport.open()
                    val elm = Elm327(transport)
                    val init = elm.initialize("0")
                    if (!init.ecuOk) {
                        _snapshot.value = ObdSnapshot(
                            connectionState = ObdConnectionState.ERROR,
                            statusMessage = init.message ?: "ECU sin respuesta",
                            protocol = init.protocol,
                            isDemo = cur.obdDemoMode,
                        )
                        transport.close()
                        delay(backoffMs)
                        backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
                        continue
                    }

                    // Éxito: reiniciar backoff y mapear IDs soportados
                    backoffMs = 2_000L
                    lastValues.clear()
                    severityByAlert.clear()

                    val supportedIds = buildSupportedIds(init.supportedPids)
                    logger?.log(
                        "OBD",
                        "Conectado (${if (cur.obdDemoMode) "DEMO" else cur.obdAdapterMac}) proto=${init.protocol} pids=${supportedIds.size}",
                    )
                    _snapshot.value = ObdSnapshot(
                        connectionState = ObdConnectionState.CONNECTED,
                        supportedIds = supportedIds,
                        protocol = init.protocol,
                        statusMessage = init.elmVersion,
                        isDemo = cur.obdDemoMode,
                        lastUpdateMs = System.currentTimeMillis(),
                    )
                    manualConnectRequested = false

                    runPollingLoop(elm, supportedIds)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logger?.log("OBD", "Desconectado/error: ${e.message}")
                    _snapshot.value = _snapshot.value.copy(
                        connectionState = if (cur.obdDemoMode) ObdConnectionState.DISCONNECTED else ObdConnectionState.ERROR,
                        statusMessage = e.message ?: "Error de conexión OBD",
                        activeAlert = null,
                    )
                } finally {
                    transport.close()
                    if (activeTransport === transport) activeTransport = null
                }

                if (!isActive || !isUiVisible) break
                if (!settings.obdDemoMode && !settings.obdAutoConnect && !manualConnectRequested) break
                delay(backoffMs)
                backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
            }
        }
    }

    fun restart() {
        stop()
        if (isUiVisible) start()
    }

    override fun stop() {
        connectionJob?.cancel()
        connectionJob = null
        activeTransport?.close()
        activeTransport = null
        silencedAlertKey = null
        _snapshot.value = _snapshot.value.copy(
            connectionState = ObdConnectionState.DISCONNECTED,
            values = emptyMap(),
            lastUpdateMs = 0L,
            activeAlert = null,
        )
    }

    private fun createTransport(cfg: LauncherSettings): ObdTransport? {
        if (cfg.obdDemoMode) {
            return DemoTransport(simulateOverheatProvider = { simulateDemoAlert })
        }
        val adapter = btAdapter ?: return null
        if (!adapter.isEnabled) return null
        val dev = ObdDevice(
            name = cfg.obdAdapterName.ifBlank { cfg.obdAdapterMac },
            address = cfg.obdAdapterMac,
            type = if (cfg.obdLinkMode == ObdLinkMode.BLE) LinkType.BLE else LinkType.CLASSIC,
            bonded = true,
        )
        return if (cfg.obdLinkMode == ObdLinkMode.BLE) {
            BleTransport(context, adapter, dev)
        } else {
            ClassicTransport(adapter, dev)
        }
    }

    private fun buildSupportedIds(supportedPids: Set<Int>): Set<String> {
        val ids = mutableSetOf("battery") // ATRV siempre disponible en ELM327
        for (v in ObdCatalog.all) {
            if (v.pid != null && v.pid in supportedPids) {
                ids.add(v.id)
            }
        }
        if (("load" in ids && "rpm" in ids) || "maf" in ids || ("torque_actual" in ids && "torque_ref" in ids)) {
            ids.add("est_power_hp")
            ids.add("est_torque_nm")
        }
        if ("maf" in ids) {
            ids.add("fuel_rate")
            if ("speed" in ids) ids.add("economy")
        }
        if ("baro" in ids) {
            ids.add("altitude_baro")
        }
        return ids
    }

    private suspend fun runPollingLoop(elm: Elm327, supportedIds: Set<String>) {
        var cycle = 0
        var fastCursor = 0
        var slowCursor = 0
        var engineOffSinceMs = 0L

        while (isUiVisible && activeTransport?.isOpen == true) {
            val cur = settings
            val wantPowerOrTorque = "est_power_hp" in cur.dialVariableIds ||
                "est_torque_nm" in cur.dialVariableIds
            val needMaf = wantPowerOrTorque ||
                "fuel_rate" in cur.dialVariableIds ||
                "economy" in cur.dialVariableIds
            val needSpeed = "economy" in cur.dialVariableIds
            val needBaro = "altitude_baro" in cur.dialVariableIds
            val derivedIds = setOf("est_power_hp", "est_torque_nm", "fuel_rate", "economy", "altitude_baro")

            // Solo pedir variables visibles en diales + alertas básicas de seguridad
            val desiredIds = (cur.dialVariableIds + listOf(
                "coolant",
                "battery",
                "rpm",
                "load",
                "iat",
                "oil_temp",
                "fuel_level",
            ) + (if (needMaf) listOf("maf") else emptyList()) +
                (if (needSpeed) listOf("speed") else emptyList()) +
                (if (needBaro) listOf("baro") else emptyList()) +
                (if (wantPowerOrTorque) listOf("torque_actual", "torque_ref") else emptyList()))
                .filter { it in supportedIds && it !in derivedIds }
                .distinct()
            val dialSet = cur.dialVariableIds.toSet()
            val fastIds = desiredIds.filter { ObdCatalog.get(it).fast }
            val slowDialIds = desiredIds.filter { !ObdCatalog.get(it).fast && it in dialSet }
            val slowBgIds = desiredIds.filter { !ObdCatalog.get(it).fast && it !in dialSet }

            // Modo reposo si RPM == 0 durante más de 20 s
            val currentRpm = lastValues["rpm"]
            if (currentRpm != null && currentRpm < 100.0) {
                if (engineOffSinceMs == 0L) engineOffSinceMs = System.currentTimeMillis()
                if (System.currentTimeMillis() - engineOffSinceMs > 20_000L) {
                    val rpmCheck = elm.readVariable(ObdCatalog.get("rpm"))
                    if (rpmCheck != null) {
                        lastValues["rpm"] = rpmCheck
                        if (rpmCheck >= 100.0) engineOffSinceMs = 0L
                    }
                    delay(2_000L)
                    continue
                }
            } else {
                engineOffSinceMs = 0L
            }

            // En el primer ciclo lee todos los diales visibles para no dejar ninguno en "-"; luego rota
            var changed = false
            val idsToRead = if (cycle == 0) {
                desiredIds
            } else {
                buildList {
                    if (fastIds.isNotEmpty()) {
                        add(fastIds[fastCursor % fastIds.size])
                        fastCursor++
                    }
                    if (slowDialIds.isNotEmpty()) {
                        add(slowDialIds[slowCursor % slowDialIds.size])
                        slowCursor++
                    } else if (cycle % 3 == 0 && slowBgIds.isNotEmpty()) {
                        add(slowBgIds[slowCursor % slowBgIds.size])
                        slowCursor++
                    }
                    if (cycle % 4 == 0 && slowBgIds.isNotEmpty() && slowDialIds.isNotEmpty()) {
                        add(slowBgIds[(slowCursor + cycle) % slowBgIds.size])
                    }
                }
            }
            for (id in idsToRead) {
                if (!isUiVisible || activeTransport?.isOpen != true) break
                val variable = ObdCatalog.get(id)

                val reading = if (id == "battery") {
                    elm.readVoltage()
                } else {
                    elm.readVariable(variable)
                }

                if (reading != null) {
                    val prev = lastValues[id]
                    if (prev == null || abs(reading - prev) >= variable.epsilon) {
                        lastValues[id] = reading
                        changed = true
                    }
                }

                if (elm.consecutiveTimeouts >= 5) {
                    throw TransportException("El adaptador dejó de responder")
                }

            }

            // Calcular potencia, torque, consumo y rendimiento (modelo OBDPulse v1.2)
            if (wantPowerOrTorque) {
                val pair = ObdCatalog.estimatePowerAndTorque(
                    loadPct = lastValues["load"],
                    rpm = lastValues["rpm"],
                    mafGps = lastValues["maf"],
                    maxPowerHp = cur.maxPowerHp,
                    maxPowerRpm = cur.maxPowerRpm,
                    maxTorqueNm = cur.maxTorqueNm,
                    maxTorqueRpm = cur.maxTorqueRpm,
                    redlineRpm = cur.rpmCrit,
                    nativeTorquePct = lastValues["torque_actual"],
                    nativeTorqueRefNm = lastValues["torque_ref"],
                )
                if (pair != null) {
                    val (estTorqueNm, estHp) = pair
                    if ("est_power_hp" in cur.dialVariableIds) {
                        val prevHp = lastValues["est_power_hp"]
                        if (prevHp == null || abs(estHp - prevHp) >= 1.0) {
                            lastValues["est_power_hp"] = estHp
                            changed = true
                        }
                    }
                    if ("est_torque_nm" in cur.dialVariableIds) {
                        val prevNm = lastValues["est_torque_nm"]
                        if (prevNm == null || abs(estTorqueNm - prevNm) >= 2.0) {
                            lastValues["est_torque_nm"] = estTorqueNm
                            changed = true
                        }
                    }
                }
            }
            val mafVal = lastValues["maf"]
            if (mafVal != null && ("fuel_rate" in cur.dialVariableIds || "economy" in cur.dialVariableIds)) {
                // Gasolina estequiométrica 14.7:1, densidad ~737 g/L
                val lph = (mafVal * 3600.0 / (14.7 * 737.0)).coerceIn(0.0, 40.0)
                val prevFuel = lastValues["fuel_rate"]
                if (prevFuel == null || abs(lph - prevFuel) >= 0.1) {
                    lastValues["fuel_rate"] = lph
                    changed = true
                }
                val spd = lastValues["speed"]
                if (spd != null && lph > 0.05 && "economy" in cur.dialVariableIds) {
                    val kml = (spd / lph).coerceIn(0.0, 35.0)
                    val prevEcon = lastValues["economy"]
                    if (prevEcon == null || abs(kml - prevEcon) >= 0.2) {
                        lastValues["economy"] = kml
                        changed = true
                    }
                }
            }
            val baroVal = lastValues["baro"]
            if (baroVal != null && "altitude_baro" in cur.dialVariableIds) {
                val altMeters = ObdCatalog.estimateAltitudeMeters(baroVal)
                val prevAlt = lastValues["altitude_baro"]
                if (prevAlt == null || abs(altMeters - prevAlt) >= 10.0) {
                    lastValues["altitude_baro"] = altMeters
                    changed = true
                }
            }

            // Limitar actualización de UI a máx. 4 Hz (250 ms) (§14)
            val now = System.currentTimeMillis()
            if (changed || now - lastUiEmitMs >= 1_000L) {
                if (now - lastUiEmitMs >= 250L) {
                    lastUiEmitMs = now
                    val alert = evaluateAlerts(cur)
                    _snapshot.value = _snapshot.value.copy(
                        values = lastValues.toMap(),
                        lastUpdateMs = now,
                        activeAlert = alert,
                    )
                }
            }

            cycle++
            delay(cur.obdPollIntervalMs.coerceIn(125, 1000).toLong())
        }
    }

    /**
     * Evalúa umbrales con histéresis (~2 unidades) para evitar parpadeo (§11).
     */
    private fun evaluateAlerts(cur: LauncherSettings): CarAlertState? {
        val candidates = mutableListOf<CarAlertState>()
        val rpm = lastValues["rpm"] ?: 0.0

        lastValues["coolant"]?.let { c ->
            val prev = severityByAlert["coolant"] ?: AlertSeverity.NORMAL
            val sev = when {
                c >= cur.coolantCritC -> AlertSeverity.CRITICAL
                prev == AlertSeverity.CRITICAL && c >= cur.coolantCritC - 2f -> AlertSeverity.CRITICAL
                c >= cur.coolantWarnC -> AlertSeverity.WARNING
                prev == AlertSeverity.WARNING && c >= cur.coolantWarnC - 2f -> AlertSeverity.WARNING
                else -> AlertSeverity.NORMAL
            }
            severityByAlert["coolant"] = sev
            if (sev != AlertSeverity.NORMAL) {
                val (txt, unit) = ObdCatalog.formatValue(ObdCatalog.get("coolant"), c, cur)
                candidates += CarAlertState(
                    id = "coolant",
                    shortBadge = "$txt $unit",
                    pillText = if (sev == AlertSeverity.CRITICAL) "Temp. crítica · $txt $unit" else "Temp. alta · $txt $unit",
                    severity = sev,
                    zone = CarZone.HOOD,
                )
            }
        }

        lastValues["battery"]?.let { v ->
            val prev = severityByAlert["battery"] ?: AlertSeverity.NORMAL
            val outOfRange = rpm > 500.0 && (v < cur.batteryLowWarnV || v > cur.batteryHighWarnV)
            val recovered =
                v >= cur.batteryLowWarnV + 0.2 && v <= cur.batteryHighWarnV - 0.2 || rpm <= 450.0
            val sev = when {
                outOfRange -> AlertSeverity.WARNING
                prev == AlertSeverity.WARNING && !recovered -> AlertSeverity.WARNING
                else -> AlertSeverity.NORMAL
            }
            severityByAlert["battery"] = sev
            if (sev != AlertSeverity.NORMAL) {
                val (txt, unit) = ObdCatalog.formatValue(ObdCatalog.get("battery"), v, cur)
                candidates += CarAlertState(
                    id = "battery",
                    shortBadge = "$txt $unit",
                    pillText = "Batería · $txt $unit",
                    severity = sev,
                    zone = CarZone.BATTERY,
                )
            }
        }

        lastValues["load"]?.let { load ->
            val prev = severityByAlert["load"] ?: AlertSeverity.NORMAL
            val sev = when {
                load > cur.engineLoadWarnPct -> AlertSeverity.WARNING
                prev == AlertSeverity.WARNING && load >= cur.engineLoadWarnPct - 2.0 -> AlertSeverity.WARNING
                else -> AlertSeverity.NORMAL
            }
            severityByAlert["load"] = sev
            if (sev != AlertSeverity.NORMAL) {
                candidates += CarAlertState(
                    id = "load",
                    shortBadge = "${load.toInt()} %",
                    pillText = "Carga alta · ${load.toInt()} %",
                    severity = sev,
                    zone = CarZone.HOOD,
                )
            }
        }

        lastValues["iat"]?.let { t ->
            val prev = severityByAlert["iat"] ?: AlertSeverity.NORMAL
            val sev = when {
                t > cur.intakeTempWarnC -> AlertSeverity.WARNING
                prev == AlertSeverity.WARNING && t >= cur.intakeTempWarnC - 2f -> AlertSeverity.WARNING
                else -> AlertSeverity.NORMAL
            }
            severityByAlert["iat"] = sev
            if (sev != AlertSeverity.NORMAL) {
                val (txt, unit) = ObdCatalog.formatValue(ObdCatalog.get("iat"), t, cur)
                candidates += CarAlertState(
                    id = "iat",
                    shortBadge = "$txt $unit",
                    pillText = "Admisión alta · $txt $unit",
                    severity = sev,
                    zone = CarZone.GRILLE,
                )
            }
        }

        lastValues["oil_temp"]?.let { o ->
            val prev = severityByAlert["oil_temp"] ?: AlertSeverity.NORMAL
            val sev = when {
                o > cur.oilTempWarnC -> AlertSeverity.WARNING
                prev == AlertSeverity.WARNING && o >= cur.oilTempWarnC - 2f -> AlertSeverity.WARNING
                else -> AlertSeverity.NORMAL
            }
            severityByAlert["oil_temp"] = sev
            if (sev != AlertSeverity.NORMAL) {
                val (txt, unit) = ObdCatalog.formatValue(ObdCatalog.get("oil_temp"), o, cur)
                candidates += CarAlertState(
                    id = "oil_temp",
                    shortBadge = "$txt $unit",
                    pillText = "Aceite alto · $txt $unit",
                    severity = sev,
                    zone = CarZone.HOOD,
                )
            }
        }

        lastValues["rpm"]?.let { r ->
            val prev = severityByAlert["rpm"] ?: AlertSeverity.NORMAL
            val sev = when {
                r >= cur.rpmCrit -> AlertSeverity.CRITICAL
                prev == AlertSeverity.CRITICAL && r >= cur.rpmCrit - 150 -> AlertSeverity.CRITICAL
                r >= cur.rpmWarn -> AlertSeverity.WARNING
                prev == AlertSeverity.WARNING && r >= cur.rpmWarn - 150 -> AlertSeverity.WARNING
                else -> AlertSeverity.NORMAL
            }
            severityByAlert["rpm"] = sev
            if (sev != AlertSeverity.NORMAL) {
                candidates += CarAlertState(
                    id = "rpm",
                    shortBadge = "${r.toInt()} rpm",
                    pillText = "RPM altas · ${r.toInt()}",
                    severity = sev,
                    zone = CarZone.HOOD,
                )
            }
        }

        lastValues["fuel_level"]?.let { f ->
            val prev = severityByAlert["fuel_level"] ?: AlertSeverity.NORMAL
            val sev = when {
                f < cur.fuelLevelWarnPct -> AlertSeverity.WARNING
                prev == AlertSeverity.WARNING && f <= cur.fuelLevelWarnPct + 2f -> AlertSeverity.WARNING
                else -> AlertSeverity.NORMAL
            }
            severityByAlert["fuel_level"] = sev
            if (sev != AlertSeverity.NORMAL) {
                candidates += CarAlertState(
                    id = "fuel_level",
                    shortBadge = "${f.toInt()} %",
                    pillText = "Combustible bajo · ${f.toInt()} %",
                    severity = sev,
                    zone = CarZone.HOOD,
                )
            }
        }

        // Prioridad: crítica antes que advertencia
        val chosen = candidates.maxByOrNull { it.severity.ordinal } ?: run {
            silencedAlertKey = null
            lastSoundAlertKey = null
            return null
        }

        val key = "${chosen.id}:${chosen.severity.name}"
        if (key == silencedAlertKey) return null
        silencedAlertKey = null
        if (cur.alertSoundEnabled && key != lastSoundAlertKey) {
            playAlertTone()
        }
        lastSoundAlertKey = key
        return chosen
    }

    private fun playAlertTone() {
        val tone = try {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
        } catch (e: RuntimeException) {
            _snapshot.value = _snapshot.value.copy(
                statusMessage = "No se pudo iniciar el sonido de alerta: ${e.message}",
            )
            return
        }
        if (tone.startTone(ToneGenerator.TONE_PROP_BEEP, 180)) {
            scope.launch {
                delay(250L)
                tone.release()
            }
        } else {
            tone.release()
        }
    }

    private fun registerAclReceiverIfNeeded() {
        if (aclReceiverRegistered) return
        try {
            context.registerReceiver(aclReceiver, IntentFilter(BluetoothDevice.ACTION_ACL_CONNECTED))
            aclReceiverRegistered = true
        } catch (e: SecurityException) {
            _snapshot.value = _snapshot.value.copy(
                connectionState = ObdConnectionState.ERROR,
                statusMessage = "No se pudo registrar la reconexión Bluetooth: ${e.message}",
            )
        }
    }
}
