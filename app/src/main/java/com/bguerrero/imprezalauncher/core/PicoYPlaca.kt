package com.bguerrero.imprezalauncher.core

import com.bguerrero.imprezalauncher.data.LauncherSettings
import com.bguerrero.imprezalauncher.data.PicoYPlacaMode
import java.util.Calendar

/**
 * Evaluación 100 % local de pico y placa (§13.3).
 * Soporta tabla personalizada por día de la semana y modo par/impar según día del mes.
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

    val caliDefaultPreset: Map<Int, String> = mapOf(
        Calendar.MONDAY to "1,2",
        Calendar.TUESDAY to "3,4",
        Calendar.WEDNESDAY to "5,6",
        Calendar.THURSDAY to "7,8",
        Calendar.FRIDAY to "9,0",
        Calendar.SATURDAY to "",
        Calendar.SUNDAY to "",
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

    /** Devuelve los días de la semana donde el dígito de la placa tiene restricción configurada. */
    fun daysForDigit(settings: LauncherSettings, digit: Char): Set<Int> {
        return orderedDays.map { it.first }
            .filter { day -> digit in parseDigits(settings.picoYPlacaDigitsByDay[day].orEmpty()) }
            .toSet()
    }

    fun hasPicoYPlacaToday(
        settings: LauncherSettings,
        calendar: Calendar = Calendar.getInstance(),
    ): Boolean {
        if (!settings.picoYPlacaEnabled) return false
        val digit = lastDigit(settings.plate) ?: return false
        return when (settings.picoYPlacaMode) {
            PicoYPlacaMode.WEEKLY_DIGITS -> {
                val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
                val rawDigits = settings.picoYPlacaDigitsByDay[dayOfWeek].orEmpty()
                digit in parseDigits(rawDigits)
            }
            PicoYPlacaMode.EVEN_ODD_DAY -> {
                val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
                val isEvenDay = dayOfMonth % 2 == 0
                if (isEvenDay) {
                    digit in setOf('6', '7', '8', '9', '0')
                } else {
                    digit in setOf('1', '2', '3', '4', '5')
                }
            }
        }
    }

    fun statusSummary(
        settings: LauncherSettings,
        calendar: Calendar = Calendar.getInstance(),
    ): String {
        if (!settings.picoYPlacaEnabled) {
            return "Aviso desactivado. Actívalo para ver el chip cuando te aplique."
        }
        val plateNorm = settings.plate.trim().uppercase()
        val digit = lastDigit(plateNorm)
            ?: return "Falta el número de la placa (ej: ABC123) para saber tu último dígito."
        val scheduleNote = settings.picoYPlacaSchedule.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
        val cityNote = settings.picoYPlacaCity.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        val applies = hasPicoYPlacaToday(settings, calendar)
        return if (applies) {
            "HOY TIENES PICO Y PLACA$cityNote — Placa $plateNorm (dígito $digit)$scheduleNote"
        } else if (settings.picoYPlacaMode == PicoYPlacaMode.WEEKLY_DIGITS && daysForDigit(settings, digit).isEmpty()) {
            "Placa $plateNorm (dígito $digit) registrada, pero aún no has marcado qué días le aplica."
        } else {
            "Hoy NO tienes pico y placa$cityNote — Placa $plateNorm (dígito $digit)"
        }
    }
}
