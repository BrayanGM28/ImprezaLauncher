package com.bguerrero.imprezalauncher.core

import com.bguerrero.imprezalauncher.data.LauncherSettings
import java.util.Calendar

/**
 * Evaluación 100 % local de pico y placa (§13.3).
 * No asume reglas de ninguna ciudad; usa exclusivamente los dígitos configurados por el usuario.
 */
object PicoYPlaca {

    val orderedDays: List<Pair<Int, String>> = listOf(
        Calendar.MONDAY to "Lun",
        Calendar.TUESDAY to "Mar",
        Calendar.WEDNESDAY to "Mié",
        Calendar.THURSDAY to "Jue",
        Calendar.FRIDAY to "Vie",
        Calendar.SATURDAY to "Sáb",
        Calendar.SUNDAY to "Dom",
    )

    /** Extrae el último dígito numérico de la placa (null si no hay dígitos). */
    fun lastDigit(plate: String): Char? = plate.lastOrNull { it.isDigit() }

    /** Parsea dígitos separados por coma o espacios en un conjunto de chars '0'..'9'. */
    fun parseDigits(raw: String): Set<Char> = raw.filter { it.isDigit() }.toSet()

    fun toggleDigit(raw: String, digit: Char): String {
        val current = parseDigits(raw).toMutableSet()
        if (!current.add(digit)) {
            current.remove(digit)
        }
        return current.sorted().joinToString(",")
    }

    fun hasPicoYPlacaToday(
        settings: LauncherSettings,
        calendar: Calendar = Calendar.getInstance(),
    ): Boolean {
        if (!settings.picoYPlacaEnabled) return false
        val digit = lastDigit(settings.plate) ?: return false
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
        val rawDigits = settings.picoYPlacaDigitsByDay[dayOfWeek].orEmpty()
        return digit in parseDigits(rawDigits)
    }
}
