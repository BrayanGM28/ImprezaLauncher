package com.bguerrero.imprezalauncher.maintenance

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import com.bguerrero.imprezalauncher.core.AlertSeverity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit

data class MaintenanceAlertChip(
    val id: String,
    val label: String,
    val severity: AlertSeverity,
)

data class MaintenanceUiState(
    val odometer: OdometerStateEntity = OdometerStateEntity(),
    val events: List<MaintenanceEventEntity> = emptyList(),
    val reminders: List<MaintenanceReminderEntity> = emptyList(),
    val documents: List<VehicleDocumentEntity> = emptyList(),
    val activeAlerts: List<MaintenanceAlertChip> = emptyList(),
)

/**
 * Repositorio de odómetros calculados, registros, recordatorios y SOAT/Tecnomecánica (§13).
 * - Integra velocidad OBD (o GPS como respaldo) mientras el motor está encendido.
 * - Guarda en Room cada ~30 s y al pausar/apagar.
 */
class MaintenanceRepository(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val db = MaintenanceDatabase.build(context)
    private val dao = db.dao()
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val _liveOdometer = MutableStateFlow(OdometerStateEntity())
    val liveOdometer: StateFlow<OdometerStateEntity> = _liveOdometer.asStateFlow()

    private val _advanceDays = MutableStateFlow(15)

    @Volatile
    private var seeded = false
    @Volatile
    private var lastSampleMs: Long = 0L
    @Volatile
    private var lastPersistedMs: Long = 0L
    @Volatile
    private var lastGpsSpeedKmh: Double = 0.0
    @Volatile
    private var lastGpsUpdateMs: Long = 0L
    @Volatile
    private var gpsRegistered: Boolean = false

    private val gpsListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (location.hasSpeed()) {
                lastGpsSpeedKmh = (location.speed * 3.6).coerceIn(0.0, 250.0)
                lastGpsUpdateMs = System.currentTimeMillis()
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    val state: StateFlow<MaintenanceUiState> = combine(
        _liveOdometer,
        dao.observeEvents(),
        dao.observeReminders(),
        dao.observeDocuments(),
        _advanceDays,
    ) { odo, events, reminders, docs, advDays ->
        val alerts = evaluateAlerts(
            totalKm = odo.totalKm,
            reminders = reminders,
            documents = docs,
            advanceDays = advDays,
        )
        MaintenanceUiState(
            odometer = odo,
            events = events,
            reminders = reminders,
            documents = docs,
            activeAlerts = alerts,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = MaintenanceUiState(),
    )

    init {
        scope.launch {
            seedDefaultsIfNeeded()
        }
    }

    fun setReminderAdvanceDays(days: Int) {
        _advanceDays.value = days.coerceIn(1, 90)
    }

    /**
     * Integra distancia recorrida usando velocidad OBD o GPS como respaldo.
     * Persiste en Room cada ~30 s para no desgastar almacenamiento ni bloquear el hilo principal.
     */
    fun onTelemetrySample(obdSpeedKmh: Double?, obdRpm: Double?, obdConnected: Boolean) {
        val now = System.currentTimeMillis()
        val prev = lastSampleMs
        lastSampleMs = now
        if (prev <= 0L) return

        val dtHours = (now - prev) / 3_600_000.0
        if (dtHours <= 0.0 || dtHours > 0.02) return // ignorar saltos > 72 s

        val engineRunning = !obdConnected || (obdRpm == null || obdRpm >= 350.0)
        if (!engineRunning) return

        val speedKmh = when {
            obdConnected && obdSpeedKmh != null -> obdSpeedKmh
            now - lastGpsUpdateMs <= 5_000L -> lastGpsSpeedKmh
            else -> 0.0
        }.coerceIn(0.0, 260.0)

        if (speedKmh < 1.0) return

        val deltaKm = speedKmh * dtHours
        val cur = _liveOdometer.value
        val updated = cur.copy(
            totalKm = cur.totalKm + deltaKm,
            tripAKm = cur.tripAKm + deltaKm,
            tripBKm = cur.tripBKm + deltaKm,
            updatedAtMs = now,
        )
        _liveOdometer.value = updated

        if (now - lastPersistedMs >= 30_000L) {
            lastPersistedMs = now
            scope.launch { dao.upsertOdometer(updated) }
        }
    }

    fun flushOdometer() {
        val snapshot = _liveOdometer.value
        lastPersistedMs = System.currentTimeMillis()
        scope.launch { dao.upsertOdometer(snapshot) }
    }

    fun setGpsFallbackActive(active: Boolean) {
        val lm = locationManager ?: return
        if (active && !gpsRegistered) {
            val granted = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) return
            try {
                if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    lm.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        2_000L,
                        5f,
                        gpsListener,
                        Looper.getMainLooper(),
                    )
                    gpsRegistered = true
                }
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        } else if (!active && gpsRegistered) {
            try {
                lm.removeUpdates(gpsListener)
            } catch (_: Exception) {
            }
            gpsRegistered = false
        }
    }

    fun calibrateTotalOdometer(newTotalKm: Double) {
        val target = newTotalKm.coerceAtLeast(0.0)
        val updated = _liveOdometer.value.copy(
            totalKm = target,
            updatedAtMs = System.currentTimeMillis(),
        )
        _liveOdometer.value = updated
        scope.launch { dao.upsertOdometer(updated) }
    }

    fun resetTripA() {
        val updated = _liveOdometer.value.copy(tripAKm = 0.0, updatedAtMs = System.currentTimeMillis())
        _liveOdometer.value = updated
        scope.launch { dao.upsertOdometer(updated) }
    }

    fun resetTripB() {
        val updated = _liveOdometer.value.copy(tripBKm = 0.0, updatedAtMs = System.currentTimeMillis())
        _liveOdometer.value = updated
        scope.launch { dao.upsertOdometer(updated) }
    }

    fun addMaintenanceEvent(
        type: MaintenanceType,
        title: String,
        odometerKm: Double,
        notes: String,
        cost: Double?,
        tireFlPsi: Float? = null,
        tireFrPsi: Float? = null,
        tireRlPsi: Float? = null,
        tireRrPsi: Float? = null,
        dateEpochMs: Long = System.currentTimeMillis(),
        updateMatchingReminder: Boolean = true,
    ) {
        scope.launch {
            dao.insertEvent(
                MaintenanceEventEntity(
                    typeName = type.name,
                    title = title.ifBlank { type.label },
                    dateEpochMs = dateEpochMs,
                    odometerKm = odometerKm.coerceAtLeast(0.0),
                    notes = notes.trim(),
                    cost = cost,
                    tireFlPsi = tireFlPsi,
                    tireFrPsi = tireFrPsi,
                    tireRlPsi = tireRlPsi,
                    tireRrPsi = tireRrPsi,
                ),
            )
            // Actualizar recordatorio asociado si existe y el usuario lo dejó activo
            if (updateMatchingReminder) {
                val matching = state.value.reminders.firstOrNull { it.typeName == type.name }
                if (matching != null) {
                    dao.updateReminder(
                        matching.copy(
                            lastDoneKm = odometerKm.coerceAtLeast(0.0),
                            lastDoneEpochMs = dateEpochMs,
                        ),
                    )
                }
            }
        }
    }

    fun deleteEvent(id: Long) {
        scope.launch { dao.deleteEvent(id) }
    }

    fun updateReminder(reminder: MaintenanceReminderEntity) {
        scope.launch { dao.updateReminder(reminder) }
    }

    fun markReminderDoneNow(reminder: MaintenanceReminderEntity) {
        val now = System.currentTimeMillis()
        val km = _liveOdometer.value.totalKm
        scope.launch {
            dao.updateReminder(
                reminder.copy(
                    lastDoneKm = km,
                    lastDoneEpochMs = now,
                ),
            )
        }
    }

    fun updateDocumentExpiry(docType: String, label: String, expiryEpochMs: Long?) {
        scope.launch {
            dao.upsertDocument(
                VehicleDocumentEntity(
                    docType = docType,
                    label = label,
                    expiryEpochMs = expiryEpochMs,
                ),
            )
        }
    }

    suspend fun importAll(
        odometer: OdometerStateEntity,
        events: List<MaintenanceEventEntity>,
        reminders: List<MaintenanceReminderEntity>,
        documents: List<VehicleDocumentEntity>,
    ) {
        _liveOdometer.value = odometer
        dao.upsertOdometer(odometer)
        dao.clearEvents()
        for (ev in events) dao.insertEvent(ev)
        if (reminders.isNotEmpty()) {
            dao.clearReminders()
            dao.insertReminders(reminders)
        }
        if (documents.isNotEmpty()) {
            dao.clearDocuments()
            for (doc in documents) dao.upsertDocument(doc)
        }
    }

    private suspend fun seedDefaultsIfNeeded() {
        if (seeded) return
        seeded = true

        val existingOdo = dao.getOdometerOnce()
        if (existingOdo != null) {
            _liveOdometer.value = existingOdo
        } else {
            val initial = OdometerStateEntity()
            dao.upsertOdometer(initial)
            _liveOdometer.value = initial
        }

        val now = System.currentTimeMillis()
        val baseKm = _liveOdometer.value.totalKm

        if (dao.countReminders() == 0) {
            dao.insertReminders(
                listOf(
                    MaintenanceReminderEntity(
                        typeName = MaintenanceType.OIL_CHANGE.name,
                        label = "Aceite y filtro",
                        intervalKm = 5000,
                        intervalMonths = 6,
                        lastDoneKm = baseKm,
                        lastDoneEpochMs = now,
                    ),
                    MaintenanceReminderEntity(
                        typeName = MaintenanceType.BRAKES.name,
                        label = "Frenos (pastillas/discos)",
                        intervalKm = 20000,
                        intervalMonths = 12,
                        lastDoneKm = baseKm,
                        lastDoneEpochMs = now,
                    ),
                    MaintenanceReminderEntity(
                        typeName = MaintenanceType.AIR_FILTER.name,
                        label = "Filtro de aire",
                        intervalKm = 10000,
                        intervalMonths = 12,
                        lastDoneKm = baseKm,
                        lastDoneEpochMs = now,
                    ),
                    MaintenanceReminderEntity(
                        typeName = MaintenanceType.COOLANT.name,
                        label = "Refrigerante",
                        intervalMonths = 6,
                        lastDoneKm = baseKm,
                        lastDoneEpochMs = now,
                    ),
                    MaintenanceReminderEntity(
                        typeName = MaintenanceType.WIPER_FLUID.name,
                        label = "Agua limpiaparabrisas",
                        intervalMonths = 1,
                        lastDoneKm = baseKm,
                        lastDoneEpochMs = now,
                    ),
                    MaintenanceReminderEntity(
                        typeName = MaintenanceType.WIPER_BLADES.name,
                        label = "Plumillas",
                        intervalMonths = 12,
                        lastDoneKm = baseKm,
                        lastDoneEpochMs = now,
                    ),
                    MaintenanceReminderEntity(
                        typeName = MaintenanceType.TIRE_PRESSURE.name,
                        label = "Presión de llantas",
                        intervalDays = 15,
                        lastDoneKm = baseKm,
                        lastDoneEpochMs = now,
                    ),
                ),
            )
        }

        if (dao.countDocuments() == 0) {
            dao.upsertDocument(VehicleDocumentEntity("SOAT", "SOAT", null))
            dao.upsertDocument(VehicleDocumentEntity("TECNO", "Técnico-mecánica", null))
        }
    }

    companion object {
        fun evaluateAlerts(
            totalKm: Double,
            reminders: List<MaintenanceReminderEntity>,
            documents: List<VehicleDocumentEntity>,
            advanceDays: Int,
            nowMs: Long = System.currentTimeMillis(),
        ): List<MaintenanceAlertChip> {
            val alerts = mutableListOf<MaintenanceAlertChip>()

            for (doc in documents) {
                val exp = doc.expiryEpochMs ?: continue
                val daysLeft = TimeUnit.MILLISECONDS.toDays(exp - nowMs)
                when {
                    daysLeft < 0 -> alerts += MaintenanceAlertChip(
                        id = "doc_${doc.docType}",
                        label = "${doc.label} vencido",
                        severity = AlertSeverity.CRITICAL,
                    )
                    daysLeft <= advanceDays -> alerts += MaintenanceAlertChip(
                        id = "doc_${doc.docType}",
                        label = "${doc.label} en ${daysLeft}d",
                        severity = AlertSeverity.WARNING,
                    )
                }
            }

            for (rem in reminders) {
                if (!rem.enabled) continue
                val kmDue = rem.intervalKm != null && totalKm >= rem.lastDoneKm + rem.intervalKm
                val dateDue = when {
                    rem.intervalDays != null -> {
                        nowMs >= rem.lastDoneEpochMs + TimeUnit.DAYS.toMillis(rem.intervalDays.toLong())
                    }
                    rem.intervalMonths != null -> {
                        val cal = Calendar.getInstance().apply {
                            timeInMillis = rem.lastDoneEpochMs
                            add(Calendar.MONTH, rem.intervalMonths)
                        }
                        nowMs >= cal.timeInMillis
                    }
                    else -> false
                }
                if (kmDue || dateDue) {
                    alerts += MaintenanceAlertChip(
                        id = "rem_${rem.id}",
                        label = "${rem.label} pendiente",
                        severity = AlertSeverity.WARNING,
                    )
                }
            }

            return alerts
        }
    }
}
