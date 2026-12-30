package com.bguerrero.imprezalauncher.adb

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Rect
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.provider.Settings
import com.bguerrero.imprezalauncher.windows.FreeformAnchorActivity
import dadb.AdbKeyPair
import dadb.Dadb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.security.GeneralSecurityException
import java.util.concurrent.atomic.AtomicBoolean

data class AdbEnvironmentReport(
    val adbEnabled: Boolean,
    val adbWifiEnabled: Boolean,
    val sysPropsPorts: List<Int>,
    val procListeningPorts: List<Int>,
    val writeSecureGranted: Boolean,
    val rawPropsSummary: String,
)

data class AdbDiscoveryResult(
    val port: Int?,
    val env: AdbEnvironmentReport,
    val mDnsPorts: List<Int>,
    val message: String,
)

data class AdbTaskInfo(
    val taskId: Int,
    val packageName: String,
    val stackId: Int? = null,
    val windowingMode: String? = null,
)

data class AdbStackInfo(
    val stackId: Int,
    val windowingMode: String,
    val taskIds: List<Int>,
    val packageNames: List<String>,
)

data class AdbResizeTarget(
    val packageName: String,
    val bounds: Rect,
)

data class AdbWindowBatchResult(
    val tasks: List<AdbTaskInfo>,
    val messages: List<String>,
    val successfulResizes: Int,
)

class LocalAdbClient(context: Context) {

    private val appContext = context.applicationContext
    private val keyDirectory = File(context.noBackupFilesDir, "local-adb")
    private val privateKeyFile = File(keyDirectory, "adbkey")
    private val publicKeyFile = File(keyDirectory, "adbkey.pub")

    @Volatile
    private var lastWorkingPort: Int? = null

    fun inspectEnvironment(): AdbEnvironmentReport {
        val resolver = appContext.contentResolver
        val adbEnabled = runCatching {
            Settings.Global.getInt(resolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)
        val adbWifiEnabled = runCatching {
            Settings.Global.getInt(resolver, "adb_wifi_enabled", 0) == 1
        }.getOrDefault(false)
        val writeSecureGranted = appContext.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

        val propKeys = listOf(
            "service.adb.tcp.port",
            "persist.adb.tcp.port",
            "ro.adb.tcp.port",
            "sys.adb.tcp.port",
            "persist.sys.usb.config",
        )
        val propPairs = propKeys.mapNotNull { key ->
            val v = readSystemProperty(key)?.takeIf { it.isNotBlank() }
            if (v != null) key to v else null
        }
        val sysPorts = propPairs.mapNotNull { (_, value) ->
            value.toIntOrNull()?.takeIf { it in 1..65535 }
        }.distinct()
        val procPorts = readListeningPortsFromProc()
        return AdbEnvironmentReport(
            adbEnabled = adbEnabled,
            adbWifiEnabled = adbWifiEnabled,
            sysPropsPorts = sysPorts,
            procListeningPorts = procPorts,
            writeSecureGranted = writeSecureGranted,
            rawPropsSummary = propPairs.joinToString(", ") { "${it.first}=${it.second}" }.ifBlank { "sin acceso" },
        )
    }

    suspend fun discoverOpenAdbPort(
        preferredPort: Int,
        log: (String) -> Unit = {},
    ): AdbDiscoveryResult = withContext(Dispatchers.IO) {
        val env = inspectEnvironment()
        log(
            "ADB env: adb_enabled=${env.adbEnabled}, adb_wifi=${env.adbWifiEnabled}, " +
                "writeSecure=${env.writeSecureGranted}, props=[${env.rawPropsSummary}], " +
                "procPorts=${env.procListeningPorts}",
        )

        if (!env.adbEnabled && env.writeSecureGranted) {
            runCatching {
                Settings.Global.putInt(appContext.contentResolver, Settings.Global.ADB_ENABLED, 1)
                log("Intentado activar ADB_ENABLED=1 vía WRITE_SECURE_SETTINGS")
            }
        }

        val mDnsPorts = discoverMdnsAdbPorts(log)
        val keyPair = loadOrCreateKeyPair()

        // Fase 1: propiedades del sistema, /proc/net/tcp, mDNS y rangos típicos de radio/Android
        val fastPool = (
            listOfNotNull(lastWorkingPort, preferredPort) +
                env.sysPropsPorts +
                env.procListeningPorts +
                mDnsPorts +
                COMMON_ADB_PORTS +
                (5550..5570) +
                (9870..9890)
            ).filter { it in 1..65535 }.distinct()

        val foundFast = findFirstAuthorizablePort(fastPool, keyPair, timeoutMs = 130, log = log)
        if (foundFast != null) {
            applyPostDiscoveryPersistence(foundFast, keyPair, log)
            val msg = "ADB encontrado y autorizado en 127.0.0.1:$foundFast"
            return@withContext AdbDiscoveryResult(foundFast, inspectEnvironment(), mDnsPorts, msg)
        }

        // Fase 2: escaneo rápido del rango dinámico Android (30000..49999) cuando el puerto cambia en cada arranque
        log("Escaneando puertos ADB dinámicos (30000..49999)…")
        val dynamicOpen = scanOpenLocalPorts((30000..49999).toList(), timeoutMs = 60, batchSize = 128)
        log("Puertos abiertos locales detectados en rango dinámico: $dynamicOpen")
        val foundDynamic = findFirstAuthorizablePort(dynamicOpen, keyPair, timeoutMs = 250, log = log)
        if (foundDynamic != null) {
            applyPostDiscoveryPersistence(foundDynamic, keyPair, log)
            val msg = "ADB dinámico encontrado y autorizado en 127.0.0.1:$foundDynamic"
            return@withContext AdbDiscoveryResult(foundDynamic, inspectEnvironment(), mDnsPorts, msg)
        }

        val reason = if (!env.adbEnabled) {
            "Depuración USB está desactivada en Android (adb_enabled=0). Actívala en Opciones de desarrollador."
        } else {
            "Depuración USB está activa, pero el demonio adbd no escucha por TCP tras este reinicio (${env.rawPropsSummary})."
        }
        AdbDiscoveryResult(null, env, mDnsPorts, reason)
    }

    private suspend fun findFirstAuthorizablePort(
        candidates: List<Int>,
        keyPair: AdbKeyPair,
        timeoutMs: Int,
        log: (String) -> Unit,
    ): Int? {
        if (candidates.isEmpty()) return null
        val openPorts = scanOpenLocalPorts(candidates, timeoutMs = timeoutMs, batchSize = 32)
        for (candidate in openPorts) {
            try {
                Dadb.create(
                    "127.0.0.1",
                    candidate,
                    keyPair = keyPair,
                    connectTimeout = 2_000,
                    socketTimeout = 4_000,
                ).use { live ->
                    val out = runShell(live, "echo IMPREZA_ADB_OK").trim()
                    if (out == "IMPREZA_ADB_OK") {
                        lastWorkingPort = candidate
                        return candidate
                    }
                }
            } catch (error: IOException) {
                log("Puerto abierto $candidate no respondió como ADB autorizado: ${error.message?.take(80)}")
            }
        }
        return null
    }

    private suspend fun scanOpenLocalPorts(
        ports: List<Int>,
        timeoutMs: Int,
        batchSize: Int,
    ): List<Int> = withContext(Dispatchers.IO) {
        val open = mutableListOf<Int>()
        for (chunk in ports.chunked(batchSize)) {
            val hits = chunk.map { p ->
                async {
                    if (isLocalPortReachable(p, timeoutMs)) p else null
                }
            }.awaitAll().filterNotNull()
            open.addAll(hits)
        }
        open
    }

    private fun applyPostDiscoveryPersistence(port: Int, keyPair: AdbKeyPair, log: (String) -> Unit) {
        runCatching {
            Dadb.create("127.0.0.1", port, keyPair = keyPair, connectTimeout = 1_500, socketTimeout = 3_000).use { live ->
                val grant = runCatching {
                    runShell(live, "pm grant $LAUNCHER_PACKAGE ${Manifest.permission.WRITE_SECURE_SETTINGS}").trim()
                }.getOrElse { it.message.orEmpty() }
                val persistOut = runCatching {
                    runShell(live, "setprop persist.adb.tcp.port $port").trim()
                }.getOrElse { it.message.orEmpty() }
                log("post-discovery port=$port grant=[$grant] persist=[$persistOut]")
            }
        }
    }

    private suspend fun discoverMdnsAdbPorts(log: (String) -> Unit): List<Int> {
        val found = mutableSetOf<Int>()
        val nsd = runCatching {
            appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
        }.getOrNull() ?: return emptyList()

        val types = listOf("_adb._tcp.", "_adb-tls-connect._tcp.")
        val listeners = mutableListOf<NsdManager.DiscoveryListener>()
        for (serviceType in types) {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {}
                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    @Suppress("DEPRECATION")
                    runCatching {
                        nsd.resolveService(
                            serviceInfo,
                            object : NsdManager.ResolveListener {
                                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {}
                                override fun onServiceResolved(resolved: NsdServiceInfo) {
                                    if (resolved.port in 1..65535) {
                                        found.add(resolved.port)
                                    }
                                }
                            },
                        )
                    }
                }
                override fun onServiceLost(serviceInfo: NsdServiceInfo) {}
                override fun onDiscoveryStopped(serviceType: String) {}
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            }
            if (runCatching { nsd.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener) }.isSuccess) {
                listeners.add(listener)
            }
        }
        if (listeners.isEmpty()) return emptyList()
        delay(850L)
        for (l in listeners) {
            runCatching { nsd.stopServiceDiscovery(l) }
        }
        if (found.isNotEmpty()) log("mDNS ADB ports: $found")
        return found.toList()
    }

    private fun readSystemProperty(key: String): String? {
        return runCatching {
            val sp = Class.forName("android.os.SystemProperties")
            val get = sp.getMethod("get", String::class.java, String::class.java)
            (get.invoke(null, key, "") as? String)?.trim()
        }.getOrNull()
    }

    private fun readListeningPortsFromProc(): List<Int> {
        val ports = linkedSetOf<Int>()
        for (path in listOf("/proc/net/tcp", "/proc/net/tcp6")) {
            runCatching {
                File(path).useLines { lines ->
                    for (line in lines.drop(1)) {
                        val parts = line.trim().split(Regex("\\s+"))
                        if (parts.size < 4) continue
                        if (parts[3] != "0A") continue // TCP_LISTEN
                        val local = parts[1]
                        val hexPort = local.substringAfter(':', "")
                        val port = hexPort.toIntOrNull(16) ?: continue
                        if (port in 1024..65535) ports.add(port)
                    }
                }
            }
        }
        return ports.toList()
    }

    private fun isLocalPortReachable(port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress("127.0.0.1", port), timeoutMs)
                true
            }
        } catch (_: IOException) {
            false
        }
    }

    suspend fun testConnection(port: Int): Int = withDevice(port) { device, actualPort ->
        val result = runShell(device, "echo IMPREZA_ADB_OK")
        if (result.trim() != "IMPREZA_ADB_OK") {
            throw IOException("El dispositivo no devolvió la respuesta esperada")
        }
        actualPort
    }

    suspend fun listTasks(port: Int, log: (String) -> Unit = {}): List<AdbTaskInfo> = withDevice(port) { device, _ ->
        queryTasks(device, log)
    }

    suspend fun resizeTask(
        port: Int,
        taskId: Int,
        bounds: Rect,
        componentResolver: (String) -> String? = { null },
        log: (String) -> Unit = {},
    ): String = withDevice(port) { device, _ ->
        val (stacks, tasks) = queryStacksAndTasks(device, log)
        val task = tasks.firstOrNull { it.taskId == taskId }
        resizeTaskWithRescue(
            device = device,
            taskId = taskId,
            packageName = task?.packageName.orEmpty(),
            bounds = bounds,
            initialStacks = stacks,
            claimedStackIds = mutableSetOf(),
            allowCleanRestart = false,
            componentResolver = componentResolver,
            log = log,
        )
    }

    suspend fun setPackagePipAllowed(
        port: Int,
        packageName: String,
        allowed: Boolean,
        log: (String) -> Unit = {},
    ): String = withDevice(port) { device, _ ->
        setPackagePipAllowed(device, packageName, allowed, log)
    }

    suspend fun movePackageToFullscreen(
        port: Int,
        packageName: String,
        componentResolver: (String) -> String? = { null },
        log: (String) -> Unit = {},
    ): String = withDevice(port) { device, _ ->
        val comp = componentResolver(packageName)
        val startCmd = if (comp != null) {
            "am start -n $comp -f 0x10200000 --windowingMode 1"
        } else {
            "am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p $packageName -f 0x10200000 --windowingMode 1"
        }
        val out = runCatching { runShell(device, startCmd).trim() }.getOrDefault("")
        log("fullscreen $packageName start: $out")
        Thread.sleep(220L)
        val (stacks, tasks) = queryStacksAndTasks(device, log)
        val task = tasks.firstOrNull { it.packageName == packageName }
        if (task != null && task.windowingMode != "fullscreen") {
            val fullscreenStack = stacks.firstOrNull { it.windowingMode == "fullscreen" }?.stackId
            if (fullscreenStack != null) {
                runCatching {
                    val mv = runShell(device, "am stack move-task ${task.taskId} $fullscreenStack true")
                    log("fullscreen move-task #${task.taskId} -> stack $fullscreenStack: ${mv.trim()}")
                }
                Thread.sleep(200L)
            }
            val (_, afterTasks) = queryStacksAndTasks(device) { _ -> }
            val stillSmall = afterTasks.firstOrNull { it.packageName == packageName }
            if (stillSmall != null && stillSmall.windowingMode != "fullscreen") {
                val restartFullscreen = if (comp != null) {
                    "am start -S -n $comp -f 0x10200000 --windowingMode 1"
                } else {
                    "am start -S -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p $packageName -f 0x10200000 --windowingMode 1"
                }
                val restartOut = runCatching { runShell(device, restartFullscreen).trim() }.getOrDefault("")
                log("fullscreen restart -S $packageName: $restartOut")
            }
        }
        "Pantalla completa aplicada para $packageName"
    }

    suspend fun setWifiEnabled(port: Int, enabled: Boolean): String = withDevice(port) { device, _ ->
        runCheckedShell(device, "svc wifi ${if (enabled) "enable" else "disable"}")
    }

    suspend fun setBluetoothEnabled(port: Int, enabled: Boolean): String = withDevice(port) { device, _ ->
        runCheckedShell(device, "svc bluetooth ${if (enabled) "enable" else "disable"}")
    }

    suspend fun setZlinkOverlayBlocked(port: Int, blocked: Boolean): String = withDevice(port) { device, _ ->
        val mode = if (blocked) "deny" else "allow"
        runCheckedShell(device, "appops set $ZLINK_PACKAGE SYSTEM_ALERT_WINDOW $mode")
    }

    suspend fun forceStopZlink(port: Int): String = withDevice(port) { device, _ ->
        runCheckedShell(device, "am force-stop $ZLINK_PACKAGE")
    }

    suspend fun applyWindowLayouts(
        port: Int,
        targets: List<AdbResizeTarget>,
        blockMapsPip: Boolean = true,
        componentResolver: (String) -> String? = { null },
        log: (String) -> Unit = {},
    ): AdbWindowBatchResult = withDevice(port) { device, _ ->
        ensureFreeformSupport(device, log)
        if (blockMapsPip && targets.any { it.packageName == MAPS_PACKAGE }) {
            setPackagePipAllowed(device, MAPS_PACKAGE, allowed = false, log = log)
        }

        // Paso 1: iniciar cada app solicitando ventana freeform (--windowingMode 5)
        for (target in targets) {
            val comp = componentResolver(target.packageName)
            val startCmd = buildStartCommand(target.packageName, comp, stopFirst = false)
            try {
                val startOut = runShell(device, startCmd).trim()
                log("start ${target.packageName}: $startOut")
            } catch (e: IOException) {
                log("start ${target.packageName} ERR: ${e.message}")
            }
        }

        // Esperar hasta que todas las apps objetivo registren su TaskId en Android 10 (máx ~1.5 s)
        var stacks: List<AdbStackInfo> = emptyList()
        var tasks: List<AdbTaskInfo> = emptyList()
        val delays = listOf(400L, 450L, 600L)
        for ((attempt, waitMs) in delays.withIndex()) {
            Thread.sleep(waitMs)
            val pair = queryStacksAndTasks(device, if (attempt == delays.lastIndex) log else { _ -> })
            stacks = pair.first
            tasks = pair.second
            val allFound = targets.all { target ->
                tasks.any { it.packageName == target.packageName }
            }
            if (allFound) break
        }

        val claimedStackIds = mutableSetOf<Int>()
        var successfulResizes = 0
        val messages = targets.map { target ->
            val task = tasks.firstOrNull { it.packageName == target.packageName }
            if (task == null) {
                log("task missing for ${target.packageName}; found=${tasks.joinToString { "${it.taskId}:${it.packageName}" }}")
                "${target.packageName}: tarea no encontrada"
            } else {
                try {
                    val resizeOut = resizeTaskWithRescue(
                        device = device,
                        taskId = task.taskId,
                        packageName = target.packageName,
                        bounds = target.bounds,
                        initialStacks = stacks,
                        claimedStackIds = claimedStackIds,
                        allowCleanRestart = true,
                        componentResolver = componentResolver,
                        log = log,
                    )
                    val refreshed = queryStacksAndTasks(device) { _ -> }
                    stacks = refreshed.first
                    tasks = refreshed.second
                    tasks.firstOrNull { it.packageName == target.packageName }?.stackId?.let { claimedStackIds.add(it) }
                    successfulResizes++
                    log("resize #${task.taskId} (${target.packageName}) -> ${target.bounds}: $resizeOut")
                    "${target.packageName} (#${task.taskId}): límites aplicados"
                } catch (error: IOException) {
                    log("resize #${task.taskId} (${target.packageName}) ERR: ${error.message}")
                    "${target.packageName} (#${task.taskId}): ${error.message ?: "falló el redimensionado"}"
                }
            }
        }
        AdbWindowBatchResult(tasks, messages, successfulResizes)
    }

    private fun buildStartCommand(packageName: String, component: String?, stopFirst: Boolean): String {
        val stopFlag = if (stopFirst) "-S " else ""
        return if (component != null) {
            "am start $stopFlag-n $component -f 0x10200000 --windowingMode 5"
        } else {
            "am start $stopFlag-a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p $packageName -f 0x10200000 --windowingMode 5"
        }
    }

    private fun ensureFreeformSupport(device: Dadb, log: (String) -> Unit) {
        if (!freeformGlobalsEnsured.compareAndSet(false, true)) return
        runCatching { runShell(device, "settings put global enable_freeform_support 1") }
            .onFailure { log("enable_freeform_support warn: ${it.message}") }
        runCatching { runShell(device, "settings put global force_resizable_activities 1") }
            .onFailure { log("force_resizable_activities warn: ${it.message}") }
    }

    private fun setPackagePipAllowed(
        device: Dadb,
        packageName: String,
        allowed: Boolean,
        log: (String) -> Unit,
    ): String {
        val mode = if (allowed) "allow" else "ignore"
        val primary = runCatching { runCheckedShell(device, "appops set $packageName PICTURE_IN_PICTURE $mode") }
        if (primary.isSuccess) {
            log("PiP $packageName -> $mode")
            return primary.getOrDefault("PiP $packageName -> $mode")
        }
        val alt = runCatching { runCheckedShell(device, "appops set $packageName android:picture_in_picture $mode") }
        return if (alt.isSuccess) {
            log("PiP(alt) $packageName -> $mode")
            alt.getOrDefault("PiP $packageName -> $mode")
        } else {
            val msg = "PiP $packageName ($mode) warn: ${primary.exceptionOrNull()?.message}"
            log(msg)
            msg
        }
    }

    private fun queryStacksAndTasks(
        device: Dadb,
        log: (String) -> Unit,
    ): Pair<List<AdbStackInfo>, List<AdbTaskInfo>> {
        val stackOut = try {
            runShell(device, "am stack list")
        } catch (e: IOException) {
            log("am stack list ERR: ${e.message}")
            ""
        }
        val activitiesOut = try {
            runShell(device, "dumpsys activity activities")
        } catch (e: IOException) {
            log("dumpsys activities ERR: ${e.message}")
            ""
        }
        val combined = "$stackOut\n$activitiesOut"
        val stacks = parseStacks(combined)
        val tasks = parseTasks(combined, stacks)
        if (tasks.isEmpty()) {
            val sample = (stackOut.lines() + activitiesOut.lines())
                .filter {
                    it.contains("Task", ignoreCase = true) ||
                        it.contains("taskId", ignoreCase = true) ||
                        it.contains("Stack", ignoreCase = true)
                }
                .take(16)
                .joinToString(" | ")
            log("parseTasks empty; sample=$sample")
        }
        return stacks to tasks
    }

    private fun queryTasks(
        device: Dadb,
        log: (String) -> Unit,
    ): List<AdbTaskInfo> = queryStacksAndTasks(device, log).second

    private suspend fun <T> withDevice(port: Int, action: (Dadb, Int) -> T): T =
        withContext(Dispatchers.IO) {
            require(port in 1..65535) { "Puerto ADB fuera de rango" }
            val keyPair = loadOrCreateKeyPair()
            val env = inspectEnvironment()
            val portsToTry = (
                listOfNotNull(lastWorkingPort, port) +
                    env.sysPropsPorts +
                    env.procListeningPorts +
                    COMMON_ADB_PORTS
                ).filter { it in 1..65535 }.distinct()

            var connectedDevice: Dadb? = null
            var connectedPort = port
            var lastConnectError: IOException? = null
            for (candidatePort in portsToTry) {
                if (!isLocalPortReachable(candidatePort, 110)) continue
                try {
                    connectedDevice = Dadb.create(
                        "127.0.0.1",
                        candidatePort,
                        keyPair = keyPair,
                        connectTimeout = 2_000,
                        socketTimeout = 5_000,
                    )
                    connectedPort = candidatePort
                    lastWorkingPort = candidatePort
                    break
                } catch (error: IOException) {
                    lastConnectError = error
                }
            }
            val device = connectedDevice
                ?: throw (
                    lastConnectError
                        ?: IOException("Sin puerto ADB local abierto (adb_enabled=${env.adbEnabled}, props=${env.rawPropsSummary})")
                    )
            device.use { live ->
                action(live, connectedPort)
            }
        }

    @Synchronized
    private fun loadOrCreateKeyPair(): AdbKeyPair {
        return try {
            if (!keyDirectory.exists()) keyDirectory.mkdirs()
            if (!privateKeyFile.exists() || !publicKeyFile.exists()) {
                AdbKeyPair.generate(privateKeyFile, publicKeyFile)
            }
            AdbKeyPair.read(privateKeyFile, publicKeyFile)
        } catch (error: GeneralSecurityException) {
            throw IOException("No se pudo crear o leer la clave RSA de ADB", error)
        }
    }

    private fun runShell(device: Dadb, command: String): String {
        val response = device.shell(command)
        if (response.exitCode != 0) {
            throw IOException(
                "ADB shell terminó con código ${response.exitCode}: ${response.allOutput.take(400)}",
            )
        }
        return response.allOutput
    }

    private fun runCheckedShell(device: Dadb, command: String): String {
        val output = runShell(device, command).trim()
        if (output.contains("Error:", ignoreCase = true) ||
            output.contains("Exception", ignoreCase = true)
        ) {
            throw IOException(output)
        }
        return output.ifBlank { "Comando aplicado" }
    }

    private fun resizeTaskWithRescue(
        device: Dadb,
        taskId: Int,
        packageName: String,
        bounds: Rect,
        initialStacks: List<AdbStackInfo>,
        claimedStackIds: MutableSet<Int>,
        allowCleanRestart: Boolean,
        componentResolver: (String) -> String?,
        log: (String) -> Unit,
    ): String {
        require(taskId > 0) { "ID de tarea inválido" }
        require(bounds.left >= 0 && bounds.top >= 0) { "Los límites no pueden ser negativos" }
        require(bounds.right > bounds.left && bounds.bottom > bounds.top) {
            "El rectángulo de la ventana no es válido"
        }

        val boundsArgs = "${bounds.left} ${bounds.top} ${bounds.right} ${bounds.bottom}"
        val cmd = "am task resize $taskId $boundsArgs"

        val taskStack = initialStacks.firstOrNull { taskId in it.taskIds }
        val needsDedicatedStackMove = taskStack != null && (
            taskStack.windowingMode in NON_FREEFORM_MODES ||
                (taskStack.windowingMode == "freeform" && taskStack.stackId in claimedStackIds)
            )

        if (!needsDedicatedStackMove) {
            runCatching { executeResizeCommand(device, cmd, boundsArgs) }
                .onSuccess { return it }
                .onFailure { firstErr ->
                    log("resize primary failed for #$taskId (mode=${taskStack?.windowingMode}, stack=${taskStack?.stackId}): ${firstErr.message?.take(140)}")
                }
        } else {
            log("task #$taskId ($packageName) is in ${taskStack?.windowingMode} stack #${taskStack?.stackId}; moving to dedicated freeform stack")
        }

        // Plan B: habilitar resizeable y mover la tarea a un stack freeform dedicado (sin matar ruta activa)
        runCatching { runShell(device, "am task resizeable $taskId 2") }
        val targetStackId = acquireDedicatedFreeformStackId(
            device = device,
            taskId = taskId,
            stacksBefore = initialStacks,
            claimedStackIds = claimedStackIds,
            log = log,
        )
        if (targetStackId != null) {
            runCatching {
                val mv = runShell(device, "am stack move-task $taskId $targetStackId true")
                log("move-task #$taskId -> stack $targetStackId: ${mv.trim().ifBlank { "OK" }}")
            }.onFailure { mvErr ->
                log("move-task #$taskId -> stack $targetStackId ERR: ${mvErr.message}")
            }
            finishAnchorActivity(device)
            Thread.sleep(220L)
            claimedStackIds.add(targetStackId)
        } else {
            finishAnchorActivity(device)
        }

        val afterMove = runCatching { executeResizeCommand(device, cmd, boundsArgs) }
        if (afterMove.isSuccess) return afterMove.getOrThrow()

        val afterMoveErr = afterMove.exceptionOrNull()
        val liveStacks = queryStacksAndTasks(device) { _ -> }.first
        log("stacks after move-task attempt: ${liveStacks.joinToString { "#${it.stackId}(${it.windowingMode}):tasks=${it.taskIds}" }}")

        // Plan C: reiniciar limpiamente en modo freeform (-S) si Android 10 rechazó redimensionar la tarea activa
        if (allowCleanRestart && packageName.isNotBlank()) {
            val comp = componentResolver(packageName)
            log("Plan C clean freeform restart for $packageName (reason=${afterMoveErr?.message?.take(100)})")
            val restartCmd = buildStartCommand(packageName, comp, stopFirst = true)
            runCatching {
                val out = runShell(device, restartCmd).trim()
                log("restart -S $packageName: $out")
            }
            var restartedTaskId: Int? = null
            for (waitMs in listOf(550L, 500L)) {
                Thread.sleep(waitMs)
                val (_, freshTasks) = queryStacksAndTasks(device) { _ -> }
                restartedTaskId = freshTasks.firstOrNull { it.packageName == packageName }?.taskId
                if (restartedTaskId != null && restartedTaskId != taskId) break
            }
            val finalId = restartedTaskId ?: taskId
            return executeResizeCommand(device, "am task resize $finalId $boundsArgs", boundsArgs)
        }

        throw (afterMoveErr as? IOException ?: IOException(afterMoveErr?.message ?: "No se pudo redimensionar #$taskId"))
    }

    private fun executeResizeCommand(device: Dadb, cmd: String, boundsArgs: String): String {
        val output = runShell(device, cmd)
        if (output.contains("Error:", ignoreCase = true) ||
            output.contains("Exception", ignoreCase = true)
        ) {
            throw IOException(output.trim())
        }
        return output.trim().ifBlank { "Redimensionada a $boundsArgs" }
    }

    private fun acquireDedicatedFreeformStackId(
        device: Dadb,
        taskId: Int,
        stacksBefore: List<AdbStackInfo>,
        claimedStackIds: Set<Int>,
        log: (String) -> Unit,
    ): Int? {
        val existingFree = stacksBefore.firstOrNull { stack ->
            stack.windowingMode == "freeform" &&
                stack.stackId !in claimedStackIds &&
                (stack.taskIds.isEmpty() || stack.taskIds == listOf(taskId))
        }
        if (existingFree != null) return existingFree.stackId

        val knownIds = stacksBefore.map { it.stackId }.toSet()
        val anchorCmd = "am start -n $ANCHOR_COMPONENT -f 0x18000000 --windowingMode 5"
        runCatching {
            val out = runShell(device, anchorCmd).trim()
            log("anchor start: $out")
        }.onFailure { err ->
            log("anchor start ERR: ${err.message}")
            return parseFreeformStackId(stacksBefore, claimedStackIds)
        }

        for (waitMs in listOf(160L, 180L, 220L, 260L)) {
            Thread.sleep(waitMs)
            val (liveStacks, _) = queryStacksAndTasks(device) { _ -> }
            val byPkg = liveStacks.firstOrNull { stack ->
                stack.windowingMode == "freeform" &&
                    stack.stackId !in claimedStackIds &&
                    stack.stackId !in knownIds &&
                    stack.packageNames.any { it == LAUNCHER_PACKAGE }
            }
            if (byPkg != null) return byPkg.stackId

            val newFree = liveStacks.firstOrNull { stack ->
                stack.windowingMode == "freeform" &&
                    stack.stackId !in knownIds &&
                    stack.stackId !in claimedStackIds
            }
            if (newFree != null) return newFree.stackId
        }
        return parseFreeformStackId(queryStacksAndTasks(device) { _ -> }.first, claimedStackIds)
    }

    private fun finishAnchorActivity(device: Dadb) {
        runCatching {
            runShell(device, "am broadcast -a ${FreeformAnchorActivity.ACTION_FINISH_ANCHOR} -p $LAUNCHER_PACKAGE")
        }
    }

    internal companion object {
        const val ZLINK_PACKAGE = "com.zjinnova.zlink"
        const val MAPS_PACKAGE = "com.google.android.apps.maps"
        const val LAUNCHER_PACKAGE = "com.bguerrero.imprezalauncher"
        const val ANCHOR_COMPONENT = "$LAUNCHER_PACKAGE/.windows.FreeformAnchorActivity"
        private val NON_FREEFORM_MODES = setOf("fullscreen", "pinned", "split-screen-primary", "split-screen-secondary")
        private val freeformGlobalsEnsured = AtomicBoolean(false)
        private val COMMON_ADB_PORTS = listOf(
            9876, 5555, 5554, 5556, 5557, 5558,
            4444, 6666, 7777, 8888, 9999, 5037, 3368, 6543,
        )

        val stackIdRegex = Regex("""\bStack id=(\d+)""")
        val dumpsysStackHeaderRegex = Regex("""\bStack #(\d+):""")
        val mWindowingModeRegex = Regex("""\bmWindowingMode=([A-Za-z0-9_-]+)""")
        val dumpsysModeRegex = Regex("""\bmode=([A-Za-z0-9_-]+)""")
        val numericWindowingModeRegex = Regex("""\bwindowingMode=(\d+)""")
        val stackTaskRegex = Regex("""\btaskId=(\d+):\s*([A-Za-z0-9._]+)(?:/[^\s]*)?""")
        val taskHeaderRegex = Regex("""Task(?:Record)?\{[^\}]*#(\d+)[^\}]*\}""")
        val taskStackIdRegex = Regex("""\bStackId=(\d+)""")
        val packageRegex = Regex("""\bA=(?:\d+:)?([A-Za-z0-9._]+)""")
        val intentPkgRegex = Regex("""\bI=([A-Za-z0-9._]+)/""")
        val activityPkgRegex = Regex("""\b(?:realActivity|origActivity)=([A-Za-z0-9._]+)/""")

        internal fun parseFreeformStackId(
            stacks: List<AdbStackInfo>,
            excludedIds: Set<Int> = emptySet(),
        ): Int? {
            return stacks.firstOrNull {
                it.windowingMode == "freeform" && it.stackId !in excludedIds
            }?.stackId
        }

        internal fun parseFreeformStackId(stackOutput: String): Int? =
            parseFreeformStackId(parseStacks(stackOutput))

        internal fun parseStacks(output: String): List<AdbStackInfo> {
            val merged = linkedMapOf<Int, MutableStackAccumulator>()
            var current: MutableStackAccumulator? = null

            fun flushCurrent() {
                val acc = current ?: return
                val target = merged.getOrPut(acc.stackId) { MutableStackAccumulator(acc.stackId) }
                target.mergeMode(acc.windowingMode)
                target.taskIds.addAll(acc.taskIds)
                target.packageNames.addAll(acc.packageNames)
                current = null
            }

            for (rawLine in output.lines()) {
                val line = rawLine.trim()
                if (line.startsWith("ACTIVITY MANAGER") || line.startsWith("Display #")) {
                    flushCurrent()
                    continue
                }

                val dumpsysMatch = dumpsysStackHeaderRegex.find(line)
                if (dumpsysMatch != null) {
                    flushCurrent()
                    val id = dumpsysMatch.groups[1]?.value?.toIntOrNull()
                    if (id != null) {
                        val acc = MutableStackAccumulator(id)
                        acc.mergeMode(extractWindowingModeFromLine(line))
                        current = acc
                    }
                    continue
                }

                val stackListMatch = stackIdRegex.find(line)
                if (stackListMatch != null) {
                    flushCurrent()
                    val id = stackListMatch.groups[1]?.value?.toIntOrNull()
                    if (id != null) {
                        val acc = MutableStackAccumulator(id)
                        acc.mergeMode(extractWindowingModeFromLine(line))
                        current = acc
                    }
                    continue
                }

                val acc = current ?: continue
                val detectedMode = extractWindowingModeFromLine(line)
                if (detectedMode != "unknown") {
                    acc.mergeMode(detectedMode)
                }
                for (m in stackTaskRegex.findAll(line)) {
                    m.groups[1]?.value?.toIntOrNull()?.let { acc.taskIds.add(it) }
                    m.groups[2]?.value?.takeIf { it.isNotBlank() }?.let { acc.packageNames.add(it) }
                }
                for (m in taskHeaderRegex.findAll(line)) {
                    m.groups[1]?.value?.toIntOrNull()?.let { acc.taskIds.add(it) }
                }
                packageRegex.find(line)?.groups?.get(1)?.value?.takeIf { it.isNotBlank() }?.let {
                    acc.packageNames.add(it)
                }
                intentPkgRegex.find(line)?.groups?.get(1)?.value?.takeIf { it.isNotBlank() }?.let {
                    acc.packageNames.add(it)
                }
                activityPkgRegex.find(line)?.groups?.get(1)?.value?.takeIf { it.isNotBlank() }?.let {
                    acc.packageNames.add(it)
                }
            }
            flushCurrent()

            return merged.values.map {
                AdbStackInfo(
                    stackId = it.stackId,
                    windowingMode = it.windowingMode,
                    taskIds = it.taskIds.toList(),
                    packageNames = it.packageNames.toList(),
                )
            }
        }

        internal fun parseTasks(
            output: String,
            precomputedStacks: List<AdbStackInfo>? = null,
        ): List<AdbTaskInfo> {
            val stacks = precomputedStacks ?: parseStacks(output)
            val stackByTaskId = mutableMapOf<Int, AdbStackInfo>()
            for (stack in stacks) {
                for (tid in stack.taskIds) {
                    stackByTaskId[tid] = stack
                }
            }
            val modeByStackId = stacks.associate { it.stackId to it.windowingMode }
            val result = linkedMapOf<Int, AdbTaskInfo>()

            // 1. Formato `am stack list`: `taskId=410: com.google.android.apps.maps/com.google.android.maps.MapsActivity ...`
            for (match in stackTaskRegex.findAll(output)) {
                val taskId = match.groups[1]?.value?.toIntOrNull() ?: continue
                val packageName = match.groups[2]?.value.orEmpty()
                val stack = stackByTaskId[taskId]
                if (packageName.isNotBlank()) {
                    result[taskId] = AdbTaskInfo(
                        taskId = taskId,
                        packageName = packageName,
                        stackId = stack?.stackId,
                        windowingMode = stack?.windowingMode,
                    )
                }
            }

            // 2. Formato `dumpsys activity activities`: `TaskRecord{... #410 ... StackId=351}` o `Task{... #410 ...}`
            val headers = taskHeaderRegex.findAll(output).toList()
            for ((index, match) in headers.withIndex()) {
                val taskId = match.groups[1]?.value?.toIntOrNull() ?: continue
                val blockEnd = headers.getOrNull(index + 1)?.range?.first
                    ?: (match.range.first + 500).coerceAtMost(output.length)
                val block = output.substring(match.range.first, blockEnd)
                val headerStackId = taskStackIdRegex.find(match.value)?.groups?.get(1)?.value?.toIntOrNull()
                    ?: stackByTaskId[taskId]?.stackId
                val mode = headerStackId?.let { modeByStackId[it] } ?: stackByTaskId[taskId]?.windowingMode
                val packageName = packageRegex.find(block)?.groups?.get(1)?.value
                    ?: intentPkgRegex.find(block)?.groups?.get(1)?.value
                    ?: activityPkgRegex.find(block)?.groups?.get(1)?.value
                    ?: ""
                val existing = result[taskId]
                if (existing == null ||
                    (existing.packageName.isBlank() && packageName.isNotBlank()) ||
                    (existing.stackId == null && headerStackId != null)
                ) {
                    result[taskId] = AdbTaskInfo(
                        taskId = taskId,
                        packageName = packageName.ifBlank { existing?.packageName.orEmpty() },
                        stackId = headerStackId ?: existing?.stackId,
                        windowingMode = mode ?: existing?.windowingMode,
                    )
                }
            }

            return result.values.toList()
        }

        private fun extractWindowingModeFromLine(line: String): String {
            val mWindowMode = mWindowingModeRegex.find(line)?.groups?.get(1)?.value?.lowercase()
            if (mWindowMode != null && mWindowMode != "undefined") return mWindowMode
            val modeMatch = dumpsysModeRegex.find(line)?.groups?.get(1)?.value?.lowercase()
            if (modeMatch != null && modeMatch != "undefined") return modeMatch
            val numMatch = numericWindowingModeRegex.find(line)?.groups?.get(1)?.value
            when (numMatch) {
                "5" -> return "freeform"
                "2" -> return "pinned"
                "1" -> return "fullscreen"
            }
            return when {
                line.contains("freeform", ignoreCase = true) -> "freeform"
                line.contains("pinned", ignoreCase = true) -> "pinned"
                line.contains("fullscreen", ignoreCase = true) -> "fullscreen"
                else -> "unknown"
            }
        }

        private class MutableStackAccumulator(val stackId: Int) {
            var windowingMode: String = "unknown"
            val taskIds = linkedSetOf<Int>()
            val packageNames = linkedSetOf<String>()

            fun mergeMode(candidate: String) {
                if (candidate == "unknown") return
                if (windowingMode == "unknown" || candidate == "freeform" || candidate == "pinned") {
                    windowingMode = candidate
                }
            }
        }
    }
}
