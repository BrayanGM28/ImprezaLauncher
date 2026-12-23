package com.bguerrero.imprezalauncher.core

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Registro rotativo de eventos en archivo pequeño (máx. ~2 MB, 2 archivos de 1 MB, §14).
 */
class RollingLogger(context: Context) {

    private val lock = Any()
    private val logsDir = File(context.filesDir, "logs")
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
