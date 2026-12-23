package com.bguerrero.imprezalauncher.maintenance

import com.bguerrero.imprezalauncher.core.AlertSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class MaintenanceAlertsTest {

    @Test
    fun detectsExpiredAndUpcomingDocuments() {
        val now = 1_700_000_000_000L
        val docs = listOf(
            VehicleDocumentEntity("SOAT", "SOAT", now - TimeUnit.DAYS.toMillis(2)),
            VehicleDocumentEntity("TECNO", "Técnico-mecánica", now + TimeUnit.DAYS.toMillis(10)),
        )
        val alerts = MaintenanceRepository.evaluateAlerts(
            totalKm = 100_000.0,
            reminders = emptyList(),
            documents = docs,
            advanceDays = 15,
            nowMs = now,
        )
        assertEquals(2, alerts.size)
        assertEquals(AlertSeverity.CRITICAL, alerts[0].severity)
        assertEquals(AlertSeverity.WARNING, alerts[1].severity)
    }

    @Test
    fun detectsKilometerReminderDue() {
        val now = 1_700_000_000_000L
        val rem = MaintenanceReminderEntity(
            id = 1,
            typeName = MaintenanceType.OIL_CHANGE.name,
            label = "Aceite y filtro",
            intervalKm = 5000,
            intervalMonths = 6,
            lastDoneKm = 90_000.0,
            lastDoneEpochMs = now,
            enabled = true,
        )
        val alerts = MaintenanceRepository.evaluateAlerts(
            totalKm = 95_100.0,
            reminders = listOf(rem),
            documents = emptyList(),
            advanceDays = 15,
            nowMs = now,
        )
        assertTrue(alerts.any { it.label.contains("Aceite") })
    }
}
