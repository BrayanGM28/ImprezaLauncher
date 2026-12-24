package com.bguerrero.imprezalauncher.core

import android.content.Context
import android.os.Build
import android.os.Environment
import com.bguerrero.imprezalauncher.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Registro rotativo de eventos en archivo pequeño (máx. ~2 MB, 2 archivos de 1 MB, §14).
 * Incluye exportación directa a un archivo .log en Descargas para reportar fallos.
 */
class RollingLogger(context: Context) {

    private val appContext = context.applicationContext
    private val lock = Any()
    private val logsDir = File(appContext.filesDir, "logs")
    private val currentFile = File(logsDir, "launcher.log")
    private val backupFile = File(logsDir, "launcher.log.1")
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    fun log(tag: String, message: String) {
        synchronized(lock) {
            try {
                if (!logsDir.exists()) logsDir.mkdirs()
                if (currentFile.exists() && currentFile.length() >= MAX_FILE_BYTES) {
                    if (backupFile.exists()) backupFile.delete()
                    currentFile.renameTo(backupFile)
                }
                val line = "${dateFmt.format(Date())} [$tag] $message\n"
                currentFile.appendText(line, Charsets.UTF_8)
            } catch (_: Throwable) {
            }
        }
    }

    fun readRecentLines(maxLines: Int = 80): List<String> {
        synchronized(lock) {
            return try {
                val lines = mutableListOf<String>()
                if (backupFile.exists()) {
                    lines += backupFile.readLines(Charsets.UTF_8)
                }
                if (currentFile.exists()) {
                    lines += currentFile.readLines(Charsets.UTF_8)
                }
                lines.takeLast(maxLines)
            } catch (_: Throwable) {
                emptyList()
            }
        }
    }

    fun exportToDownloads(extraHeader: String = ""): Pair<Boolean, String> {
        synchronized(lock) {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "ImprezaLauncher_$stamp.log"
            val dm = appContext.resources.displayMetrics
            val content = buildString {
                appendLine("=== ImprezaLauncher Diagnostic Log ===")
                appendLine("Fecha: ${dateFmt.format(Date())}")
                appendLine("App: ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})")
                appendLine("Dispositivo: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
                appendLine("Android API: ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})")
                appendLine("Pantalla: ${dm.widthPixels}x${dm.heightPixels} px · density=${dm.density} (${dm.densityDpi} dpi)")
                if (extraHeader.isNotBlank()) appendLine(extraHeader)
                appendLine("======================================")
                if (backupFile.exists()) {
                    appendLine("--- launcher.log.1 ---")
                    appendLine(backupFile.readText(Charsets.UTF_8))
                }
                if (currentFile.exists()) {
                    appendLine("--- launcher.log ---")
                    appendLine(currentFile.readText(Charsets.UTF_8))
                }
            }

            @Suppress("DEPRECATION")
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val targets = buildList {
                if (downloadsDir != null) add(File(downloadsDir, fileName))
                appContext.getExternalFilesDir("logs")?.let { add(File(it, fileName)) }
            }
            for (target in targets) {
                try {
                    target.parentFile?.mkdirs()
                    target.writeText(content, Charsets.UTF_8)
                    val shownLoc = if (target.parentFile == downloadsDir) {
                        "Descargas/$fileName"
                    } else {
                        target.absolutePath
                    }
                    return true to "Log guardado en $shownLoc"
                } catch (_: Throwable) {
                }
            }
            return false to "No se pudo escribir el archivo .log (verifica permiso de almacenamiento)"
        }
    }

    fun clear() {
        synchronized(lock) {
            try {
                if (currentFile.exists()) currentFile.delete()
                if (backupFile.exists()) backupFile.delete()
            } catch (_: Throwable) {
            }
        }
    }

    companion object {
        private const val MAX_FILE_BYTES = 1024L * 1024L // 1 MB × 2 = máx. ~2 MB
    }
}
