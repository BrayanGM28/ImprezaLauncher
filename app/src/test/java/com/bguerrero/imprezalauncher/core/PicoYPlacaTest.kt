package com.bguerrero.imprezalauncher.core

import com.bguerrero.imprezalauncher.data.LauncherSettings
import com.bguerrero.imprezalauncher.data.PicoYPlacaMode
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

    @Test
    fun evenOddDayModeEvaluatesCorrectly() {
        val evenDay = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 24, 9, 0) // día par -> restringe 6,7,8,9,0
        }
        val oddDay = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 25, 9, 0) // día impar -> restringe 1,2,3,4,5
        }
        val plate8 = LauncherSettings(
            picoYPlacaEnabled = true,
            picoYPlacaMode = PicoYPlacaMode.EVEN_ODD_DAY,
            plate = "ABC128",
        )
        assertTrue(PicoYPlaca.hasPicoYPlacaToday(plate8, evenDay))
        assertFalse(PicoYPlaca.hasPicoYPlacaToday(plate8, oddDay))
    }

    @Test
    fun listsConfiguredDaysForPlateDigit() {
        val settings = LauncherSettings(
            picoYPlacaEnabled = true,
            plate = "XYZ453",
            picoYPlacaDigitsByDay = mapOf(
                Calendar.TUESDAY to "3,4",
                Calendar.FRIDAY to "3,9",
            ),
        )
        assertEquals(setOf(Calendar.TUESDAY, Calendar.FRIDAY), PicoYPlaca.daysForDigit(settings, '3'))
    }
}
