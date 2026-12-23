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

    suspend fun listTasks(port: Int): List<AdbTaskInfo> = withDevice(port) { device ->
        parseTasks(runShell(device, "dumpsys activity activities"))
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
    ): AdbWindowBatchResult = withDevice(port) { device ->
        // Paso 1: asegurar que cada app se inicie en modo freeform (--windowingMode 5)
        for (target in targets) {
            val comp = componentResolver(target.packageName)
            val startCmd = if (comp != null) {
                "am start -n $comp --windowingMode 5"
            } else {
                "am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p ${target.packageName} --windowingMode 5"
            }
            try {
                runShell(device, startCmd)
            } catch (_: IOException) {
            }
        }
        Thread.sleep(350)

        val tasks = parseTasks(runShell(device, "dumpsys activity activities"))
        var successfulResizes = 0
        val messages = targets.map { target ->
            val task = tasks.firstOrNull { it.packageName == target.packageName }
            if (task == null) {
                "${target.packageName}: tarea no encontrada"
            } else {
                try {
                    resizeTask(device, task.taskId, target.bounds)
                    successfulResizes++
                    "${target.packageName} (#${task.taskId}): límites aplicados"
                } catch (error: IOException) {
                    "${target.packageName} (#${task.taskId}): ${error.message ?: "falló el redimensionado"}"
                }
            }
        }
        AdbWindowBatchResult(tasks, messages, successfulResizes)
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
        return taskBlockRegex.findAll(output).mapNotNull { match ->
            val taskId = match.groups[1]?.value?.toIntOrNull() ?: return@mapNotNull null
            val packageName = packageRegex.find(match.value)?.groups?.get(1)?.value.orEmpty()
            AdbTaskInfo(taskId, packageName)
        }.distinctBy { it.taskId }.toList()
    }

    internal companion object {
        const val ZLINK_PACKAGE = "com.zjinnova.zlink"
        val taskBlockRegex = Regex("""Task\{[^\}]*#(\d+)[^\}]*\}""")
        val packageRegex = Regex("""\bA=([A-Za-z0-9._]+)""")
    }
}
