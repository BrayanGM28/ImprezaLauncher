package com.bguerrero.imprezalauncher.obd

import com.bguerrero.imprezalauncher.core.CarZone
import com.bguerrero.imprezalauncher.data.DistanceUnit
import com.bguerrero.imprezalauncher.data.LauncherSettings
import com.bguerrero.imprezalauncher.data.PressureUnit
import com.bguerrero.imprezalauncher.data.TempUnit
import java.util.Locale
import kotlin.math.pow

/** Tipo de magnitud para conversión de unidades al mostrar. */
enum class ObdUnitKind {
    TEMPERATURE,
    SPEED,
    PRESSURE,
    ALTITUDE,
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
            id = "est_power_hp", shortName = "Pot. est.", fullName = "Potencia estimada (OBDPulse)",
            baseUnit = "hp", min = 0.0, max = 180.0, decimals = 0, pid = null, fast = true,
            zone = CarZone.HOOD, epsilon = 1.0,
        ),
        ObdVariable(
            id = "est_torque_nm", shortName = "Torque est.", fullName = "Torque estimado (OBDPulse)",
            baseUnit = "Nm", min = 0.0, max = 260.0, decimals = 0, pid = null, fast = true,
            zone = CarZone.HOOD, epsilon = 2.0,
        ),
        ObdVariable(
            id = "torque_actual", shortName = "Torque %", fullName = "Torque real ECU",
            baseUnit = "%", min = -20.0, max = 120.0, decimals = 0, pid = 0x62, bytes = 1, fast = true,
            zone = CarZone.HOOD, epsilon = 1.0,
        ) { it[0] - 125.0 },
        ObdVariable(
            id = "torque_ref", shortName = "Torque ref.", fullName = "Torque de referencia ECU",
            baseUnit = "Nm", min = 0.0, max = 400.0, decimals = 0, pid = 0x63, bytes = 2,
            zone = CarZone.HOOD, epsilon = 2.0,
        ) { ab(it) },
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
            id = "altitude_baro", shortName = "Altitud est.", fullName = "Altitud barométrica (OBD)",
            baseUnit = "m", min = 0.0, max = 4000.0, decimals = 0, pid = null, fast = false,
            zone = CarZone.GRILLE, unitKind = ObdUnitKind.ALTITUDE, epsilon = 10.0,
        ),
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
     * Modelo de Torque (Nm) y Potencia (hp) portado directamente de OBDPulse v1.2:
     * 1) Si la ECU reporta PID 0x62 + 0x63, calcula par y potencia reales.
     * 2) Si no, interpola curva par/potencia desde los valores máximos de ficha técnica y carga.
     * 3) Respaldo con MAF (1.32 hp por g/s) si no hay RPM.
     */
    fun estimatePowerAndTorque(
        loadPct: Double?,
        rpm: Double?,
        mafGps: Double?,
        maxPowerHp: Int = 148,
        maxPowerRpm: Int = 6200,
        maxTorqueNm: Int = 196,
        maxTorqueRpm: Int = 4200,
        redlineRpm: Int = 6700,
        nativeTorquePct: Double? = null,
        nativeTorqueRefNm: Double? = null,
    ): Pair<Double, Double>? {
        if (nativeTorquePct != null && nativeTorqueRefNm != null) {
            val nm = (nativeTorquePct / 100.0 * nativeTorqueRefNm).coerceAtLeast(0.0)
            val hp = if (rpm != null && rpm > 100.0) nm * rpm / 7120.8 else 0.0
            return nm.coerceIn(0.0, 2500.0) to hp.coerceIn(0.0, 1500.0)
        }
        if (rpm != null && rpm > 350.0) {
            val peakHp = maxPowerHp.toDouble().coerceAtLeast(40.0)
            val peakHpRpm = maxPowerRpm.toDouble().coerceAtLeast(1000.0)
            val peakTorque = maxTorqueNm.toDouble().takeIf { it > 0.0 }
                ?: (peakHp * 7120.8 / peakHpRpm)
            val peakTorqueRpm = maxTorqueRpm.toDouble().coerceAtLeast(500.0)
            val safeRedline = redlineRpm.toDouble().coerceAtLeast(peakHpRpm + 200.0)
            val loadScale = ((loadPct ?: 100.0) / 100.0).coerceIn(0.0, 1.0)

            val torqueCurve = when {
                rpm < peakTorqueRpm ->
                    peakTorque * (0.55 + 0.45 * (rpm / peakTorqueRpm).coerceIn(0.0, 1.0))
                peakHpRpm > peakTorqueRpm && rpm <= peakHpRpm -> {
                    val torqueAtHpPeak = peakHp * 7120.8 / peakHpRpm
                    val progress = ((rpm - peakTorqueRpm) / (peakHpRpm - peakTorqueRpm)).coerceIn(0.0, 1.0)
                    peakTorque + (torqueAtHpPeak - peakTorque) * progress
                }
                else -> {
                    val falloffStart = maxOf(peakHpRpm, peakTorqueRpm)
                    val progress = ((rpm - falloffStart) / (safeRedline - falloffStart).coerceAtLeast(1.0))
                        .coerceIn(0.0, 1.0)
                    peakTorque * (1.0 - 0.35 * progress)
                }
            }

            val fraction = (rpm / peakHpRpm).coerceIn(0.0, 1.0)
            val hpCurve = peakHp * (1.8 * fraction - 0.8 * fraction * fraction).coerceIn(0.0, 1.0)
            val torqueFromHp = hpCurve * 7120.8 / rpm
            val estimatedTorque = minOf(torqueCurve, torqueFromHp) * loadScale
            val estimatedHp = estimatedTorque * rpm / 7120.8
            return estimatedTorque.coerceIn(0.0, 2500.0) to estimatedHp.coerceIn(0.0, 1500.0)
        }
        if (mafGps != null && mafGps > 0.5) {
            val hp = (mafGps * 1.32).coerceIn(0.0, maxPowerHp.toDouble())
            return 0.0 to hp
        }
        return null
    }

    fun estimatePowerHp(
        loadPct: Double?,
        rpm: Double?,
        mafGps: Double?,
        maxPowerHp: Int = 148,
        maxPowerRpm: Int = 6200,
        maxTorqueNm: Int = 196,
        maxTorqueRpm: Int = 4200,
    ): Double? = estimatePowerAndTorque(
        loadPct = loadPct,
        rpm = rpm,
        mafGps = mafGps,
        maxPowerHp = maxPowerHp,
        maxPowerRpm = maxPowerRpm,
        maxTorqueNm = maxTorqueNm,
        maxTorqueRpm = maxTorqueRpm,
    )?.second

    /**
     * Estima la altitud (m s. n. m.) desde la presión barométrica atmosférica (PID 0x33 en kPa)
     * con la fórmula barométrica estándar ISA (P0 = 101.325 kPa).
     * Resolución aproximada de ~100 m por paso debido a que OBD2 PID 0x33 reporta enteros de 1 kPa.
     */
    fun estimateAltitudeMeters(baroKpa: Double): Double {
        if (baroKpa <= 10.0) return 0.0
        val ratio = (baroKpa / 101.325).coerceIn(0.1, 1.2)
        val meters = 44330.0 * (1.0 - ratio.pow(0.190295))
        return meters.coerceIn(-200.0, 6000.0)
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
            ObdUnitKind.ALTITUDE -> if (settings.distanceUnit == DistanceUnit.MI) {
                (rawValue * 3.28084) to "ft"
            } else {
                rawValue to "m"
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
