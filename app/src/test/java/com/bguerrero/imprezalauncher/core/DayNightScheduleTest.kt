package com.bguerrero.imprezalauncher.core

import com.bguerrero.imprezalauncher.data.DayNightMode
import com.bguerrero.imprezalauncher.data.LauncherSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class DayNightScheduleTest {

    @Test
    fun autoScheduleRespectsDayAndNightWindow() {
        val settings = LauncherSettings(
            dayNightMode = DayNightMode.AUTO_SCHEDULE,
            dayStartMinutes = 6 * 60,
            nightStartMinutes = 18 * 60,
        )
        val noon = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0) }
        val night = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 21); set(Calendar.MINUTE, 30) }

        assertTrue(DayNightSchedule.isDayNow(settings, noon))
        assertFalse(DayNightSchedule.isDayNow(settings, night))
    }

    @Test
    fun solarCalculationProducesReasonableBogotaTimes() {
        val tz = TimeZone.getTimeZone("America/Bogota")
        val cal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JUNE, 21, 12, 0)
        }
        val sun = DayNightSchedule.calculateSunTimes(cal, 4.7110, -74.0721, tz)
        assertNotNull(sun)
        // Amanecer ~05:30–06:30 (330..390 min), atardecer ~17:45–18:45 (1065..1125 min)
        assertTrue(sun!!.sunriseMinutes in 310..410)
        assertTrue(sun.sunsetMinutes in 1040..1150)
    }
}
