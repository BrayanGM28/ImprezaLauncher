package com.bguerrero.imprezalauncher.core

import com.bguerrero.imprezalauncher.data.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PicoYPlacaTest {

    @Test
    fun extractsLastNumericDigitFromPlate() {
        assertEquals('3', PicoYPlaca.lastDigit("ABC123"))
        assertEquals('8', PicoYPlaca.lastDigit("XYZ98A"))
        assertEquals(null, PicoYPlaca.lastDigit("ABCDEF"))
    }

    @Test
    fun matchesConfiguredDayAndDigit() {
        val monday = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 21, 9, 0) // Lunes
        }
        val settings = LauncherSettings(
            picoYPlacaEnabled = true,
            plate = "ABC124",
            picoYPlacaDigitsByDay = mapOf(
                Calendar.MONDAY to "3,4",
                Calendar.TUESDAY to "1,2",
            ),
        )
        assertTrue(PicoYPlaca.hasPicoYPlacaToday(settings, monday))

        val tuesday = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 22, 9, 0) // Martes
        }
        assertFalse(PicoYPlaca.hasPicoYPlacaToday(settings, tuesday))
    }

    @Test
    fun disabledNeverTriggers() {
        val monday = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 21, 9, 0)
        }
        val settings = LauncherSettings(
            picoYPlacaEnabled = false,
            plate = "ABC124",
            picoYPlacaDigitsByDay = mapOf(Calendar.MONDAY to "4"),
        )
        assertFalse(PicoYPlaca.hasPicoYPlacaToday(settings, monday))
    }
}
