package com.bguerrero.imprezalauncher.obd

import com.bguerrero.imprezalauncher.core.CarZone
import com.bguerrero.imprezalauncher.data.DistanceUnit
import com.bguerrero.imprezalauncher.data.LauncherSettings
import com.bguerrero.imprezalauncher.data.PressureUnit
import com.bguerrero.imprezalauncher.data.TempUnit
import java.util.Locale

/** Tipo de magnitud para conversión de unidades al mostrar. */
enum class ObdUnitKind {
    TEMPERATURE,
    SPEED,
    PRESSURE,
    OTHER,
}

/** Definición de una variable OBD2 (PID estándar, ATRV o calculada). */
data class ObdVariable(
    val id: String,
    val shortName: String,
    val fullName: String,
    val baseUnit: String,
    val min: Double,
    val max: Double,
    val decimals: Int = 0,
    val pid: Int? = null,
    val bytes: Int = 1,
    val fast: Boolean = false,
    val zone: CarZone = CarZone.HOOD,
    val unitKind: ObdUnitKind = ObdUnitKind.OTHER,
    val epsilon: Double = 0.5,
    val formula: ((IntArray) -> Double)? = null,
)

/**
 * Catálogo inicial de variables OBD2 (§4 y §11), alineado con las fórmulas de OBDPulse.
 */
object ObdCatalog {

    private fun ab(d: IntArray): Double = d[0] * 256.0 + d[1]

    val all: List<ObdVariable> = listOf(
        ObdVariable(
            id = "coolant", shortName = "Refrigerante", fullName = "Temperatura del refrigerante",
            baseUnit = "°C", min = 40.0, max = 130.0, decimals = 0, pid = 0x05, bytes = 1,
            zone = CarZone.HOOD, unitKind = ObdUnitKind.TEMPERATURE, epsilon = 0.5,
        ) { it[0] - 40.0 },
        ObdVariable(
            id = "battery", shortName = "Batería", fullName = "Voltaje de la batería (ATRV)",
            baseUnit = "V", min = 10.0, max = 16.0, decimals = 1, pid = null,
            zone = CarZone.BATTERY, epsilon = 0.08,
        ),
        ObdVariable(
            id = "load", shortName = "Carga motor", fullName = "Carga calculada del motor",
            baseUnit = "%", min = 0.0, max = 100.0, decimals = 0, pid = 0x04, bytes = 1, fast = true,
            zone = CarZone.HOOD, epsilon = 0.8,
        ) { it[0] * 100.0 / 255.0 },
        ObdVariable(
            id = "iat", shortName = "Admisión", fullName = "Temperatura aire de admisión",
            baseUnit = "°C", min = 0.0, max = 80.0, decimals = 0, pid = 0x0F, bytes = 1,
            zone = CarZone.GRILLE, unitKind = ObdUnitKind.TEMPERATURE, epsilon = 0.5,
        ) { it[0] - 40.0 },
        ObdVariable(
            id = "rpm", shortName = "RPM", fullName = "Revoluciones del motor",
            baseUnit = "rpm", min = 0.0, max = 7200.0, decimals = 0, pid = 0x0C, bytes = 2, fast = true,
            zone = CarZone.HOOD, epsilon = 20.0,
        ) { ab(it) / 4.0 },
        ObdVariable(
            id = "speed", shortName = "Velocidad", fullName = "Velocidad del vehículo",
            baseUnit = "km/h", min = 0.0, max = 220.0, decimals = 0, pid = 0x0D, bytes = 1, fast = true,
            zone = CarZone.HOOD, unitKind = ObdUnitKind.SPEED, epsilon = 0.8,
        ) { it[0].toDouble() },
        ObdVariable(
            id = "throttle", shortName = "Acelerador", fullName = "Posición del acelerador",
            baseUnit = "%", min = 0.0, max = 100.0, decimals = 0, pid = 0x11, bytes = 1, fast = true,
            zone = CarZone.HOOD, epsilon = 0.8,
        ) { it[0] * 100.0 / 255.0 },
        ObdVariable(
            id = "maf", shortName = "MAF", fullName = "Flujo de aire (MAF)",
            baseUnit = "g/s", min = 0.0, max = 180.0, decimals = 1, pid = 0x10, bytes = 2, fast = true,
            zone = CarZone.GRILLE, epsilon = 0.3,
        ) { ab(it) / 100.0 },
        ObdVariable(
            id = "map", shortName = "MAP", fullName = "Presión del múltiple (MAP)",
            baseUnit = "kPa", min = 0.0, max = 120.0, decimals = 0, pid = 0x0B, bytes = 1, fast = true,
            zone = CarZone.GRILLE, unitKind = ObdUnitKind.PRESSURE, epsilon = 0.8,
        ) { it[0].toDouble() },
        ObdVariable(
            id = "stft", shortName = "STFT B1", fullName = "Ajuste combustible corto B1",
            baseUnit = "%", min = -25.0, max = 25.0, decimals = 1, pid = 0x06, bytes = 1,
            zone = CarZone.HOOD, epsilon = 0.4,
        ) { (it[0] - 128) * 100.0 / 128.0 },
        ObdVariable(
            id = "ltft", shortName = "LTFT B1", fullName = "Ajuste combustible largo B1",
            baseUnit = "%", min = -25.0, max = 25.0, decimals = 1, pid = 0x07, bytes = 1,
            zone = CarZone.HOOD, epsilon = 0.3,
        ) { (it[0] - 128) * 100.0 / 128.0 },
        ObdVariable(
            id = "fuel_pressure", shortName = "Pres. comb.", fullName = "Presión de combustible",
            baseUnit = "kPa", min = 0.0, max = 600.0, decimals = 0, pid = 0x0A, bytes = 1,
            zone = CarZone.HOOD, unitKind = ObdUnitKind.PRESSURE, epsilon = 2.0,
        ) { it[0] * 3.0 },
        ObdVariable(
            id = "module_voltage", shortName = "Volt. ECU", fullName = "Voltaje módulo de control",
            baseUnit = "V", min = 10.0, max = 16.0, decimals = 1, pid = 0x42, bytes = 2,
            zone = CarZone.BATTERY, epsilon = 0.08,
        ) { ab(it) / 1000.0 },
        ObdVariable(
            id = "ambient", shortName = "Ambiente", fullName = "Temperatura ambiente",
            baseUnit = "°C", min = -10.0, max = 50.0, decimals = 0, pid = 0x46, bytes = 1,
            zone = CarZone.GRILLE, unitKind = ObdUnitKind.TEMPERATURE, epsilon = 0.5,
        ) { it[0] - 40.0 },
        ObdVariable(
            id = "oil_temp", shortName = "Aceite", fullName = "Temperatura del aceite",
            baseUnit = "°C", min = 40.0, max = 140.0, decimals = 0, pid = 0x5C, bytes = 1,
            zone = CarZone.HOOD, unitKind = ObdUnitKind.TEMPERATURE, epsilon = 0.5,
        ) { it[0] - 40.0 },
        ObdVariable(
            id = "fuel_level", shortName = "Combustible", fullName = "Nivel de combustible",
            baseUnit = "%", min = 0.0, max = 100.0, decimals = 0, pid = 0x2F, bytes = 1,
            zone = CarZone.HOOD, epsilon = 0.8,
        ) { it[0] * 100.0 / 255.0 },
        ObdVariable(
            id = "est_power_hp", shortName = "Pot. est.", fullName = "Potencia estimada (FB20)",
            baseUnit = "hp", min = 0.0, max = 160.0, decimals = 0, pid = null, fast = true,
            zone = CarZone.HOOD, epsilon = 1.0,
        ),
        ObdVariable(
            id = "timing", shortName = "Avance", fullName = "Avance de encendido",
            baseUnit = "°", min = -20.0, max = 60.0, decimals = 1, pid = 0x0E, bytes = 1, fast = true,
            zone = CarZone.HOOD, epsilon = 0.5,
        ) { it[0] / 2.0 - 64.0 },
        ObdVariable(
            id = "pedal", shortName = "Pedal", fullName = "Posición del pedal",
            baseUnit = "%", min = 0.0, max = 100.0, decimals = 0, pid = 0x49, bytes = 1, fast = true,
            zone = CarZone.HOOD, epsilon = 0.8,
        ) { it[0] * 100.0 / 255.0 },
        ObdVariable(
            id = "baro", shortName = "Baro.", fullName = "Presión barométrica",
            baseUnit = "kPa", min = 50.0, max = 110.0, decimals = 0, pid = 0x33, bytes = 1,
            zone = CarZone.GRILLE, unitKind = ObdUnitKind.PRESSURE, epsilon = 0.5,
        ) { it[0].toDouble() },
        ObdVariable(
            id = "abs_load", shortName = "Carga abs.", fullName = "Carga absoluta del motor",
            baseUnit = "%", min = 0.0, max = 120.0, decimals = 0, pid = 0x43, bytes = 2, fast = true,
            zone = CarZone.HOOD, epsilon = 0.8,
        ) { ab(it) * 100.0 / 255.0 },
        ObdVariable(
            id = "fuel_rate", shortName = "Consumo", fullName = "Consumo instantáneo (L/h)",
            baseUnit = "L/h", min = 0.0, max = 30.0, decimals = 1, pid = null, fast = true,
            zone = CarZone.HOOD, epsilon = 0.1,
        ),
        ObdVariable(
            id = "economy", shortName = "Rend.", fullName = "Rendimiento instantáneo (km/L)",
            baseUnit = "km/L", min = 0.0, max = 35.0, decimals = 1, pid = null, fast = true,
            zone = CarZone.HOOD, epsilon = 0.2,
        ),
    )

    val byId: Map<String, ObdVariable> = all.associateBy { it.id }

    fun get(id: String): ObdVariable =
        requireNotNull(byId[id]) { "Variable OBD2 desconocida: $id" }

    fun getOrNull(id: String): ObdVariable? = byId[id]

    /**
     * Potencia estimada aproximada (hp) para Subaru FB20 2.0i (148 hp @ 6200 rpm por defecto).
     * Usa carga × curva normalizada por RPM; si no hay carga pero sí MAF, usa factor ~1.25 hp/(g/s).
     */
    fun estimatePowerHp(
        loadPct: Double?,
        rpm: Double?,
        mafGps: Double?,
        maxPowerHp: Int = 148,
        powerCurvePercent: List<Int> = LauncherSettings.DEFAULT_OBD_POWER_CURVE_PERCENT,
    ): Double? {
        if (loadPct != null && rpm != null && rpm > 400.0) {
            val rpmFactor = powerCurveFactor(rpm, powerCurvePercent)
            return (maxPowerHp * (loadPct / 100.0) * rpmFactor).coerceIn(0.0, maxPowerHp.toDouble())
        }
        if (mafGps != null && mafGps > 0.5) {
            return (mafGps * 1.25).coerceIn(0.0, maxPowerHp.toDouble())
        }
        return null
    }

    private fun powerCurveFactor(rpm: Double, curvePercent: List<Int>): Double {
        val rpmPoints = LauncherSettings.DEFAULT_OBD_POWER_CURVE_RPM_POINTS
        require(curvePercent.size == rpmPoints.size) {
            "La curva de potencia debe tener ${rpmPoints.size} puntos"
        }

        val curve = listOf(0 to 0) + rpmPoints.zip(curvePercent)
        val boundedRpm = rpm.coerceAtLeast(0.0)
        for (index in 1 until curve.size) {
            val (endRpm, endPercent) = curve[index]
            if (boundedRpm <= endRpm) {
                val (startRpm, startPercent) = curve[index - 1]
                val fraction = (boundedRpm - startRpm) / (endRpm - startRpm)
                return (startPercent + (endPercent - startPercent) * fraction) / 100.0
            }
        }

        val lastIndex = curve.lastIndex
        val (lastRpm, lastPercent) = curve[lastIndex]
        val (previousRpm, previousPercent) = curve[lastIndex - 1]
        val slope = (lastPercent - previousPercent).toDouble() / (lastRpm - previousRpm)
        val tailFloor = minOf(0.75, lastPercent / 100.0)
        return (lastPercent / 100.0 + (boundedRpm - lastRpm) * slope / 100.0)
            .coerceAtLeast(tailFloor)
    }

    /** Convierte el valor base a la unidad de visualización configurada. */
    private fun displayValue(variable: ObdVariable, rawValue: Double, settings: LauncherSettings): Pair<Double, String> =
        when (variable.unitKind) {
            ObdUnitKind.TEMPERATURE -> if (settings.tempUnit == TempUnit.FAHRENHEIT) {
                (rawValue * 9.0 / 5.0 + 32.0) to "°F"
            } else {
                rawValue to "°C"
            }
            ObdUnitKind.SPEED -> if (settings.distanceUnit == DistanceUnit.MI) {
                (rawValue * 0.621371) to "mph"
            } else {
                rawValue to "km/h"
            }
            ObdUnitKind.PRESSURE -> when (settings.pressureUnit) {
                PressureUnit.PSI -> (rawValue * 0.145038) to "psi"
                PressureUnit.BAR -> (rawValue / 100.0) to "bar"
                PressureUnit.KPA -> rawValue to "kPa"
            }
            ObdUnitKind.OTHER -> rawValue to variable.baseUnit
        }

    fun normalizedProgress(variable: ObdVariable, rawValue: Double, settings: LauncherSettings): Float {
        val (value, _) = displayValue(variable, rawValue, settings)
        val (min, _) = displayValue(variable, variable.min, settings)
        val (max, _) = displayValue(variable, variable.max, settings)
        return ((value - min) / (max - min)).toFloat().coerceIn(0f, 1f)
    }

    /** Convierte y formatea valor y unidad según la configuración del usuario. */
    fun formatValue(variable: ObdVariable, rawValue: Double, settings: LauncherSettings): Pair<String, String> {
        val (converted, unit) = displayValue(variable, rawValue, settings)
        val text = if (variable.decimals <= 0) {
            converted.toInt().toString()
        } else {
            String.format(Locale.US, "%.${variable.decimals}f", converted)
        }
        return text to unit
    }
}
