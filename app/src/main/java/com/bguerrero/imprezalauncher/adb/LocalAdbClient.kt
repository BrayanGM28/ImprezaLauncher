package com.bguerrero.imprezalauncher.adb

import android.content.Context
import android.graphics.Rect
import dadb.AdbKeyPair
import dadb.Dadb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException

data class AdbTaskInfo(
    val taskId: Int,
    val packageName: String,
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

    private val keyDirectory = File(context.noBackupFilesDir, "local-adb")
    private val privateKeyFile = File(keyDirectory, "adbkey")
    private val publicKeyFile = File(keyDirectory, "adbkey.pub")

    suspend fun testConnection(port: Int): String = withDevice(port) { device ->
        val result = runShell(device, "echo IMPREZA_ADB_OK")
        if (result.trim() != "IMPREZA_ADB_OK") {
            throw IOException("El dispositivo no devolvió la respuesta esperada")
        }
        result.trim()
    }

    suspend fun listTasks(port: Int, log: (String) -> Unit = {}): List<AdbTaskInfo> = withDevice(port) { device ->
        queryTasks(device, log)
    }

    suspend fun resizeTask(port: Int, taskId: Int, bounds: Rect): String = withDevice(port) { device ->
        resizeTask(device, taskId, bounds)
    }

    suspend fun setWifiEnabled(port: Int, enabled: Boolean): String = withDevice(port) { device ->
        runCheckedShell(device, "svc wifi ${if (enabled) "enable" else "disable"}")
    }

    suspend fun setBluetoothEnabled(port: Int, enabled: Boolean): String = withDevice(port) { device ->
        runCheckedShell(device, "svc bluetooth ${if (enabled) "enable" else "disable"}")
    }

    suspend fun setZlinkOverlayBlocked(port: Int, blocked: Boolean): String = withDevice(port) { device ->
        val mode = if (blocked) "deny" else "allow"
        runCheckedShell(device, "appops set $ZLINK_PACKAGE SYSTEM_ALERT_WINDOW $mode")
    }

    suspend fun forceStopZlink(port: Int): String = withDevice(port) { device ->
        runCheckedShell(device, "am force-stop $ZLINK_PACKAGE")
    }

    suspend fun applyWindowLayouts(
        port: Int,
        targets: List<AdbResizeTarget>,
        componentResolver: (String) -> String? = { null },
        log: (String) -> Unit = {},
    ): AdbWindowBatchResult = withDevice(port) { device ->
        // Paso 1: iniciar cada app en ventana freeform (--windowingMode 5)
        for (target in targets) {
            val comp = componentResolver(target.packageName)
            val startCmd = if (comp != null) {
                "am start -n $comp -f 0x10200000 --windowingMode 5"
            } else {
                "am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p ${target.packageName} -f 0x10200000 --windowingMode 5"
            }
            try {
                val startOut = runShell(device, startCmd).trim()
                log("start ${target.packageName}: $startOut")
            } catch (e: IOException) {
                log("start ${target.packageName} ERR: ${e.message}")
            }
        }

        // Esperar hasta que todas las apps objetivo registren su TaskId en Android 10 (máx ~1.6 s)
        var tasks: List<AdbTaskInfo> = emptyList()
        val delays = listOf(450L, 500L, 650L)
        for ((attempt, waitMs) in delays.withIndex()) {
            Thread.sleep(waitMs)
            tasks = queryTasks(device, if (attempt == delays.lastIndex) log else { _ -> })
            val allFound = targets.all { target ->
                tasks.any { it.packageName == target.packageName }
            }
            if (allFound) break
        }

        var successfulResizes = 0
        val messages = targets.map { target ->
            val task = tasks.firstOrNull { it.packageName == target.packageName }
            if (task == null) {
                log("task missing for ${target.packageName}; found=${tasks.joinToString { "${it.taskId}:${it.packageName}" }}")
                "${target.packageName}: tarea no encontrada"
            } else {
                try {
                    val resizeOut = resizeTask(device, task.taskId, target.bounds)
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

    private fun queryTasks(device: Dadb, log: (String) -> Unit): List<AdbTaskInfo> {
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
        val parsed = parseTasks("$stackOut\n$activitiesOut")
        if (parsed.isEmpty()) {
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
        return parsed
    }

    private suspend fun <T> withDevice(port: Int, action: (Dadb) -> T): T =
        withContext(Dispatchers.IO) {
            require(port in 1..65535) { "Puerto ADB fuera de rango" }
            val keyPair = loadOrCreateKeyPair()
            val portsToTry = listOf(port, if (port == 5555) 9876 else 5555).distinct()
            var lastError: IOException? = null
            for (candidatePort in portsToTry) {
                try {
                    return@withContext Dadb.create(
                        "127.0.0.1",
                        candidatePort,
                        keyPair = keyPair,
                        connectTimeout = 2_500,
                        socketTimeout = 5_000,
                    ).use(action)
                } catch (error: IOException) {
                    lastError = error
                }
            }
            throw (lastError ?: IOException("No se pudo conectar por ADB local en los puertos 5555/9876"))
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

    private fun resizeTask(device: Dadb, taskId: Int, bounds: Rect): String {
        require(taskId > 0) { "ID de tarea inválido" }
        require(bounds.left >= 0 && bounds.top >= 0) { "Los límites no pueden ser negativos" }
        require(bounds.right > bounds.left && bounds.bottom > bounds.top) {
            "El rectángulo de la ventana no es válido"
        }

        val boundsArgument = "${bounds.left},${bounds.top},${bounds.right},${bounds.bottom}"
        val output = runShell(device, "am task resize $taskId $boundsArgument")
        if (output.contains("Error:", ignoreCase = true)) {
            throw IOException(output.trim())
        }
        return output.trim().ifBlank { "Redimensionada a $boundsArgument" }
    }

    internal fun parseTasks(output: String): List<AdbTaskInfo> {
        val result = linkedMapOf<Int, AdbTaskInfo>()

        // 1. Formato `am stack list`: `taskId=410: com.google.android.apps.maps/com.google.android.maps.MapsActivity ...`
        for (match in stackTaskRegex.findAll(output)) {
            val taskId = match.groups[1]?.value?.toIntOrNull() ?: continue
            val packageName = match.groups[2]?.value.orEmpty()
            if (packageName.isNotBlank()) {
                result[taskId] = AdbTaskInfo(taskId, packageName)
            }
        }

        // 2. Formato `dumpsys activity activities`: `TaskRecord{... #410 ...}` o `Task{... #410 ...}`
        val headers = taskHeaderRegex.findAll(output).toList()
        for ((index, match) in headers.withIndex()) {
            val taskId = match.groups[1]?.value?.toIntOrNull() ?: continue
            if (result.containsKey(taskId) && result[taskId]?.packageName?.isNotBlank() == true) continue
            val blockEnd = headers.getOrNull(index + 1)?.range?.first
                ?: (match.range.first + 500).coerceAtMost(output.length)
            val block = output.substring(match.range.first, blockEnd)
            val packageName = packageRegex.find(block)?.groups?.get(1)?.value
                ?: activityPkgRegex.find(block)?.groups?.get(1)?.value
                ?: ""
            val existing = result[taskId]
            if (existing == null || (existing.packageName.isBlank() && packageName.isNotBlank())) {
                result[taskId] = AdbTaskInfo(taskId, packageName)
            }
        }

        return result.values.toList()
    }

    internal companion object {
        const val ZLINK_PACKAGE = "com.zjinnova.zlink"
        val stackTaskRegex = Regex("""\btaskId=(\d+):\s*([A-Za-z0-9._]+)(?:/[^\s]*)?""")
        val taskHeaderRegex = Regex("""Task(?:Record)?\{[^\}]*#(\d+)[^\}]*\}""")
        val packageRegex = Regex("""\bA=(?:\d+:)?([A-Za-z0-9._]+)""")
        val activityPkgRegex = Regex("""\b(?:realActivity|origActivity)=([A-Za-z0-9._]+)/""")
    }
}
