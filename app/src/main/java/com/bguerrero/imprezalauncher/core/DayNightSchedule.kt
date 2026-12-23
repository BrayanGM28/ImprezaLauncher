package com.bguerrero.imprezalauncher.core

import com.bguerrero.imprezalauncher.data.DayNightMode
import com.bguerrero.imprezalauncher.data.LauncherSettings
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Cálculo local de modo día / noche sin depender de red ni Google Play Services (§8).
 */
object DayNightSchedule {

    data class SunTimesMinutes(
        val sunriseMinutes: Int,
        val sunsetMinutes: Int,
    )

    fun isDayNow(
        settings: LauncherSettings,
        calendar: Calendar = Calendar.getInstance(),
    ): Boolean {
        val minuteOfDay = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        return when (settings.dayNightMode) {
            DayNightMode.ALWAYS_DAY -> true
            DayNightMode.ALWAYS_NIGHT -> false
            DayNightMode.AUTO_SCHEDULE -> isWithinRange(
                minute = minuteOfDay,
                startMinute = settings.dayStartMinutes,
                endMinute = settings.nightStartMinutes,
            )
            DayNightMode.AUTO_SUN -> {
                val sun = calculateSunTimes(
                    calendar = calendar,
                    latitudeDeg = settings.latitude,
                    longitudeDeg = settings.longitude,
                )
                if (sun != null) {
                    isWithinRange(
                        minute = minuteOfDay,
                        startMinute = sun.sunriseMinutes,
                        endMinute = sun.sunsetMinutes,
                    )
                } else {
                    isWithinRange(minuteOfDay, settings.dayStartMinutes, settings.nightStartMinutes)
                }
            }
        }
    }

    internal fun isWithinRange(minute: Int, startMinute: Int, endMinute: Int): Boolean {
        val m = ((minute % 1440) + 1440) % 1440
        val start = ((startMinute % 1440) + 1440) % 1440
        val end = ((endMinute % 1440) + 1440) % 1440
        return if (start <= end) {
            m in start until end
        } else {
            m >= start || m < end
        }
    }

    /**
     * Aproximación astronómica NOAA de amanecer/atardecer en minutos desde medianoche local.
     */
    fun calculateSunTimes(
        calendar: Calendar,
        latitudeDeg: Double,
        longitudeDeg: Double,
        timeZone: TimeZone = calendar.timeZone,
    ): SunTimesMinutes? {
        return try {
            val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)
            val tzOffsetHours = timeZone.getOffset(calendar.timeInMillis) / 3_600_000.0
            val gamma = 2.0 * PI / 365.0 * (dayOfYear - 1)

            // Ecuación del tiempo (minutos) y declinación solar (radianes)
            val eqTime = 229.18 * (
                0.000075 +
                    0.001868 * cos(gamma) -
                    0.032077 * sin(gamma) -
                    0.014615 * cos(2 * gamma) -
                    0.040849 * sin(2 * gamma)
                )
            val decl = 0.006918 -
                0.399912 * cos(gamma) +
                0.070257 * sin(gamma) -
                0.006758 * cos(2 * gamma) +
                0.000907 * sin(2 * gamma) -
                0.002697 * cos(3 * gamma) +
                0.00148 * sin(3 * gamma)

            val latRad = latitudeDeg * PI / 180.0
            val zenithRad = 90.833 * PI / 180.0
            val cosHa = (cos(zenithRad) / (cos(latRad) * cos(decl))) - (tan(latRad) * tan(decl))
            if (cosHa < -1.0 || cosHa > 1.0) return null

            val haDeg = acos(cosHa) * 180.0 / PI
            val sunriseUtcMin = 720.0 - 4.0 * (longitudeDeg + haDeg) - eqTime
            val sunsetUtcMin = 720.0 - 4.0 * (longitudeDeg - haDeg) - eqTime

            val sunriseLocal = ((sunriseUtcMin + tzOffsetHours * 60.0).toInt() % 1440 + 1440) % 1440
            val sunsetLocal = ((sunsetUtcMin + tzOffsetHours * 60.0).toInt() % 1440 + 1440) % 1440
            SunTimesMinutes(sunriseLocal, sunsetLocal)
        } catch (_: Exception) {
            null
        }
    }

    fun formatMinutes(minutes: Int): String {
        val norm = ((minutes % 1440) + 1440) % 1440
        val h = norm / 60
        val m = norm % 60
        return "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
    }
}
