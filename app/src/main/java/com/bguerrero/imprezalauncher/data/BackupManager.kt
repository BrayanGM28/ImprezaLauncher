package com.bguerrero.imprezalauncher.data

import android.content.Context
import android.os.Environment
import com.bguerrero.imprezalauncher.core.RollingLogger
import com.bguerrero.imprezalauncher.maintenance.MaintenanceEventEntity
import com.bguerrero.imprezalauncher.maintenance.MaintenanceReminderEntity
import com.bguerrero.imprezalauncher.maintenance.MaintenanceRepository
import com.bguerrero.imprezalauncher.maintenance.OdometerStateEntity
import com.bguerrero.imprezalauncher.maintenance.VehicleDocumentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupResult(
    val success: Boolean,
    val message: String,
)

/**
 * Exportación e importación completa de configuración, odómetros, registros y documentos
 * en JSON dentro de la carpeta Descargas (§8).
 */
class BackupManager(
    private val context: Context,
    private val preferencesRepository: LauncherPreferencesRepository,
    private val maintenanceRepository: MaintenanceRepository,
    private val logger: RollingLogger,
) {

    @Suppress("DEPRECATION")
    private fun downloadsDir(): File {
        val pub = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!pub.exists()) pub.mkdirs()
        return pub
    }

    suspend fun exportToDownloads(): BackupResult = withContext(Dispatchers.IO) {
        try {
            val payload = buildBackupJson()
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val outFile = File(downloadsDir(), "ImprezaLauncher_backup_$stamp.json")
            outFile.writeText(payload, Charsets.UTF_8)
            // Mantener también sincronizado el respaldo automático
            runCatching { File(downloadsDir(), AUTO_BACKUP_FILE_NAME).writeText(payload, Charsets.UTF_8) }
            logger.log("BACKUP", "Exportado: ${outFile.name}")
            BackupResult(true, "Respaldo guardado en Descargas/${outFile.name}")
        } catch (e: Exception) {
            logger.log("BACKUP", "Error al exportar: ${e.message}")
            BackupResult(false, "Error al exportar (verifica permiso de almacenamiento): ${e.message}")
        }
    }

    suspend fun exportAutoBackupQuiet(): Boolean = withContext(Dispatchers.IO) {
        try {
            val payload = buildBackupJson()
            File(downloadsDir(), AUTO_BACKUP_FILE_NAME).writeText(payload, Charsets.UTF_8)
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun findLatestBackupNameInDownloads(): String? = withContext(Dispatchers.IO) {
        findLatestBackupFile()?.name
    }

    private fun findLatestBackupFile(): File? {
        val dir = runCatching { downloadsDir() }.getOrNull() ?: return null
        return dir.listFiles { _, name ->
            (name.startsWith("ImprezaLauncher_backup_") || name == AUTO_BACKUP_FILE_NAME) &&
                name.endsWith(".json")
        }?.maxByOrNull { it.lastModified() }
    }

    private suspend fun buildBackupJson(): String {
        val settings = preferencesRepository.settings.first()
        val maint = maintenanceRepository.state.first()

        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAtMs", System.currentTimeMillis())
        root.put("settings", JSONObject(settings.toJsonString()))

        val odo = JSONObject().apply {
            put("totalKm", maint.odometer.totalKm)
            put("tripAKm", maint.odometer.tripAKm)
            put("tripBKm", maint.odometer.tripBKm)
            put("updatedAtMs", maint.odometer.updatedAtMs)
        }
        root.put("odometer", odo)

        val eventsArr = JSONArray()
        for (ev in maint.events) {
            eventsArr.put(
                JSONObject().apply {
                    put("typeName", ev.typeName)
                    put("title", ev.title)
                    put("dateEpochMs", ev.dateEpochMs)
                    put("odometerKm", ev.odometerKm)
                    put("notes", ev.notes)
                    if (ev.cost != null) put("cost", ev.cost)
                    if (ev.tireFlPsi != null) put("tireFlPsi", ev.tireFlPsi.toDouble())
                    if (ev.tireFrPsi != null) put("tireFrPsi", ev.tireFrPsi.toDouble())
                    if (ev.tireRlPsi != null) put("tireRlPsi", ev.tireRlPsi.toDouble())
                    if (ev.tireRrPsi != null) put("tireRrPsi", ev.tireRrPsi.toDouble())
                },
            )
        }
        root.put("events", eventsArr)

        val remArr = JSONArray()
        for (r in maint.reminders) {
            remArr.put(
                JSONObject().apply {
                    put("typeName", r.typeName)
                    put("label", r.label)
                    if (r.intervalKm != null) put("intervalKm", r.intervalKm)
                    if (r.intervalMonths != null) put("intervalMonths", r.intervalMonths)
                    if (r.intervalDays != null) put("intervalDays", r.intervalDays)
                    put("lastDoneKm", r.lastDoneKm)
                    put("lastDoneEpochMs", r.lastDoneEpochMs)
                    put("enabled", r.enabled)
                },
            )
        }
        root.put("reminders", remArr)

        val docsArr = JSONArray()
        for (d in maint.documents) {
            docsArr.put(
                JSONObject().apply {
                    put("docType", d.docType)
                    put("label", d.label)
                    if (d.expiryEpochMs != null) put("expiryEpochMs", d.expiryEpochMs)
                },
            )
        }
        root.put("documents", docsArr)
        return root.toString(2)
    }

    suspend fun importLatestFromDownloads(): BackupResult = withContext(Dispatchers.IO) {
        try {
            val latest = findLatestBackupFile()
                ?: return@withContext BackupResult(false, "No se encontró ningún respaldo en Descargas")

            val root = JSONObject(latest.readText(Charsets.UTF_8))
            val settingsJson = root.optJSONObject("settings")?.toString()
            if (settingsJson != null) {
                preferencesRepository.replaceAll(LauncherSettings.fromJsonString(settingsJson))
            }

            val odoObj = root.optJSONObject("odometer")
            val odometer = OdometerStateEntity(
                id = 1,
                totalKm = odoObj?.optDouble("totalKm", 0.0) ?: 0.0,
                tripAKm = odoObj?.optDouble("tripAKm", 0.0) ?: 0.0,
                tripBKm = odoObj?.optDouble("tripBKm", 0.0) ?: 0.0,
                updatedAtMs = odoObj?.optLong("updatedAtMs", System.currentTimeMillis()) ?: System.currentTimeMillis(),
            )

            val events = mutableListOf<MaintenanceEventEntity>()
            val evArr = root.optJSONArray("events")
            if (evArr != null) {
                for (i in 0 until evArr.length()) {
                    val o = evArr.optJSONObject(i) ?: continue
                    events += MaintenanceEventEntity(
                        typeName = o.optString("typeName", "CUSTOM"),
                        title = o.optString("title", "Evento"),
                        dateEpochMs = o.optLong("dateEpochMs", System.currentTimeMillis()),
                        odometerKm = o.optDouble("odometerKm", 0.0),
                        notes = o.optString("notes", ""),
                        cost = if (o.has("cost")) o.optDouble("cost") else null,
                        tireFlPsi = if (o.has("tireFlPsi")) o.optDouble("tireFlPsi").toFloat() else null,
                        tireFrPsi = if (o.has("tireFrPsi")) o.optDouble("tireFrPsi").toFloat() else null,
                        tireRlPsi = if (o.has("tireRlPsi")) o.optDouble("tireRlPsi").toFloat() else null,
                        tireRrPsi = if (o.has("tireRrPsi")) o.optDouble("tireRrPsi").toFloat() else null,
                    )
                }
            }

            val reminders = mutableListOf<MaintenanceReminderEntity>()
            val remArr = root.optJSONArray("reminders")
            if (remArr != null) {
                for (i in 0 until remArr.length()) {
                    val o = remArr.optJSONObject(i) ?: continue
                    reminders += MaintenanceReminderEntity(
                        typeName = o.optString("typeName", "CUSTOM"),
                        label = o.optString("label", "Recordatorio"),
                        intervalKm = if (o.has("intervalKm")) o.optInt("intervalKm") else null,
                        intervalMonths = if (o.has("intervalMonths")) o.optInt("intervalMonths") else null,
                        intervalDays = if (o.has("intervalDays")) o.optInt("intervalDays") else null,
                        lastDoneKm = o.optDouble("lastDoneKm", 0.0),
                        lastDoneEpochMs = o.optLong("lastDoneEpochMs", System.currentTimeMillis()),
                        enabled = o.optBoolean("enabled", true),
                    )
                }
            }

            val documents = mutableListOf<VehicleDocumentEntity>()
            val docArr = root.optJSONArray("documents")
            if (docArr != null) {
                for (i in 0 until docArr.length()) {
                    val o = docArr.optJSONObject(i) ?: continue
                    documents += VehicleDocumentEntity(
                        docType = o.optString("docType"),
                        label = o.optString("label"),
                        expiryEpochMs = if (o.has("expiryEpochMs")) o.optLong("expiryEpochMs") else null,
                    )
                }
            }

            maintenanceRepository.importAll(odometer, events, reminders, documents)
            logger.log("BACKUP", "Importado: ${latest.name}")
            BackupResult(true, "Respaldo restaurado desde ${latest.name}")
        } catch (e: Exception) {
            logger.log("BACKUP", "Error al importar: ${e.message}")
            BackupResult(false, "Error al importar respaldo: ${e.message}")
        }
    }

    companion object {
        const val AUTO_BACKUP_FILE_NAME = "ImprezaLauncher_autobackup.json"
    }
}
