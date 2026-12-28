package com.bguerrero.imprezalauncher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bguerrero.imprezalauncher.core.MediaSourceId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Calendar

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "impreza_launcher_prefs",
)

enum class TempUnit(val label: String) {
    CELSIUS("°C"),
    FAHRENHEIT("°F"),
}

enum class DistanceUnit(val label: String) {
    KM("km"),
    MI("mi"),
}

enum class PressureUnit(val label: String) {
    PSI("psi"),
    BAR("bar"),
    KPA("kPa"),
}

enum class MapApp(val label: String, val packageName: String) {
    MAPS("Google Maps", "com.google.android.apps.maps"),
    WAZE("Waze", "com.waze"),
}

enum class DayNightMode(val label: String) {
    AUTO_SCHEDULE("Automático por horario"),
    AUTO_SUN("Amanecer / atardecer"),
    ALWAYS_DAY("Siempre día"),
    ALWAYS_NIGHT("Siempre noche"),
}

enum class ColorThemePreset(val label: String) {
    STARLINK_CLASSIC("Azul Starlink clásico (actual)"),
    SUBARU_MFD("Azul tablero Impreza (MFD)"),
}

enum class ObdLinkMode(val label: String) {
    CLASSIC("Bluetooth clásico (SPP)"),
    BLE("Bluetooth Low Energy (BLE)"),
}

enum class TransmissionType(val label: String) {
    CVT("CVT"),
    MANUAL("Manual"),
}

enum class ConnectivityStrategy(val label: String) {
    PUBLIC_API("API pública (targetSdk 28)"),
    LOCAL_ADB("ADB local (svc)"),
}

enum class WindowStrategy(val label: String) {
    LOCAL_ADB("ADB local (preferida)"),
    LAUNCH_BOUNDS("API pública (LaunchBounds)"),
    FULLSCREEN_FALLBACK("Pantalla completa (respaldo)"),
}

enum class ZlinkBlockStrategy(val label: String) {
    NONE("Desactivado (normal)"),
    ZLINK_SETTING("Ajuste propio de Zlink"),
    DENY_OVERLAY("Bloquear superposición (appops)"),
    FORCE_STOP_ON_BT("Detener al conectar BT"),
}

enum class PicoYPlacaMode(val label: String) {
    WEEKLY_DIGITS("Por día de la semana (Cali / Medellín / otros)"),
    EVEN_ODD_DAY("Día del mes par/impar (Bogotá)"),
}

/**
 * Configuración completa del launcher persistida con DataStore Preferences (§8).
 * Se serializa en un documento JSON único para facilitar guardado atómico y respaldo (M9).
 */
data class LauncherSettings(
    // 1. General
    val driverName: String = "Brayan",
    val languageTag: String = "es-CO",
    val tempUnit: TempUnit = TempUnit.CELSIUS,
    val distanceUnit: DistanceUnit = DistanceUnit.KM,
    val pressureUnit: PressureUnit = PressureUnit.PSI,
    val defaultMediaSource: MediaSourceId = MediaSourceId.YOUTUBE_MUSIC,
    val defaultMapApp: MapApp = MapApp.MAPS,

    // 2. Apariencia
    val colorThemePreset: ColorThemePreset = ColorThemePreset.STARLINK_CLASSIC,
    val dayNightMode: DayNightMode = DayNightMode.AUTO_SCHEDULE,
    val dayStartMinutes: Int = 6 * 60,     // 06:00
    val nightStartMinutes: Int = 18 * 60,  // 18:00
    val latitude: Double = 4.7110,         // editable por el usuario
    val longitude: Double = -74.0721,      // editable por el usuario
    val starIntensity: Float = 1.0f,       // 0f..1f
    val starCount: Int = 900,              // 200..3000
    val starSizeScale: Float = 1.0f,       // 0.6f..2.0f
    val nebulaIntensity: Float = 1.0f,     // 0f..1.5f
    val backgroundBrightness: Float = 1.0f, // 0.2f..1.2f
    val glassOpacity: Float = 0.72f,       // 0.45f..0.90f

    // 3. Panel del vehículo
    val dialVariableIds: List<String> = listOf("coolant", "battery", "load", "iat"),
    val coolantWarnC: Float = 105f,
    val coolantCritC: Float = 112f,
    val rpmWarn: Int = 6200,
    val rpmCrit: Int = 6800,
    val batteryLowWarnV: Float = 12.0f,
    val batteryHighWarnV: Float = 14.9f,
    val engineLoadWarnPct: Float = 90f,
    val intakeTempWarnC: Float = 60f,
    val oilTempWarnC: Float = 120f,
    val fuelLevelWarnPct: Float = 15f,
    val alertSoundEnabled: Boolean = false,

    // 4. OBD2
    val obdLinkMode: ObdLinkMode = ObdLinkMode.CLASSIC,
    val obdAdapterMac: String = "",
    val obdAdapterName: String = "",
    val obdAutoConnect: Boolean = true,
    val obdPollIntervalMs: Int = 200,
    val obdDemoMode: Boolean = true,
    val transmission: TransmissionType = TransmissionType.CVT,
    val maxPowerHp: Int = 148,
    val maxPowerRpm: Int = 6200,
    val maxTorqueNm: Int = 196,
    val maxTorqueRpm: Int = 4200,

    // 5. Accesos directos y políticas por app (M8)
    val shortcutPackages: List<String> = DEFAULT_SHORTCUT_PACKAGES,
    val hiddenPackages: Set<String> = emptySet(),
    val fullscreenPackages: Set<String> = emptySet(),

    // 6. Mantenimiento (parámetros base; registros en Room en M7)
    val reminderAdvanceDays: Int = 15, // 30 / 15 / 7 días

    // 7. Odómetros (valores de referencia; persistencia en Room en M7)
    val odometerBaseKm: Double = 0.0,
    val tripAKm: Double = 0.0,
    val tripBKm: Double = 0.0,

    // 8. Pico y placa (100 % local, sin reglas preasumidas de ciudad)
    val picoYPlacaEnabled: Boolean = false,
    val picoYPlacaMode: PicoYPlacaMode = PicoYPlacaMode.WEEKLY_DIGITS,
    val plate: String = "",
    val picoYPlacaCity: String = "",
    val picoYPlacaSchedule: String = "",
    val picoYPlacaDigitsByDay: Map<Int, String> = mapOf(
        Calendar.MONDAY to "",
        Calendar.TUESDAY to "",
        Calendar.WEDNESDAY to "",
        Calendar.THURSDAY to "",
        Calendar.FRIDAY to "",
        Calendar.SATURDAY to "",
        Calendar.SUNDAY to "",
    ),

    // 9. Conexiones y Zlink
    val connectivityStrategy: ConnectivityStrategy = ConnectivityStrategy.PUBLIC_API,
    val zlinkBlockStrategy: ZlinkBlockStrategy = ZlinkBlockStrategy.NONE,
    val zlinkAutoStartProtectionEnabled: Boolean = false,
    val adbLocalPort: Int = 9876,

    // 10. Ventanas
    val windowStrategy: WindowStrategy = WindowStrategy.LOCAL_ADB,
    val autoOpenMapsInBase: Boolean = true,
    val autoBringMapsOnHome: Boolean = true,
    val blockMapsPipInWindows: Boolean = true,
    val windowOffsetLeftPx: Int = 0,
    val windowOffsetTopPx: Int = 0,
    val windowOffsetRightPx: Int = 0,
    val windowOffsetBottomPx: Int = 0,

    // 11. Música
    val xuperPackageName: String = "com.netxxus.vip",
    val autoPlayMusicOnStart: Boolean = true,
    val autoPlayAllowForegroundFallback: Boolean = false,

    // Asistente inicial (omitible)
    val onboardingCompleted: Boolean = false,
) {
    fun toJsonString(): String {
        val obj = JSONObject()
        obj.put("driverName", driverName)
        obj.put("languageTag", languageTag)
        obj.put("tempUnit", tempUnit.name)
        obj.put("distanceUnit", distanceUnit.name)
        obj.put("pressureUnit", pressureUnit.name)
        obj.put("defaultMediaSource", defaultMediaSource.name)
        obj.put("defaultMapApp", defaultMapApp.name)

        obj.put("colorThemePreset", colorThemePreset.name)
        obj.put("dayNightMode", dayNightMode.name)
        obj.put("dayStartMinutes", dayStartMinutes)
        obj.put("nightStartMinutes", nightStartMinutes)
        obj.put("latitude", latitude)
        obj.put("longitude", longitude)
        obj.put("starIntensity", starIntensity.toDouble())
        obj.put("starCount", starCount)
        obj.put("starSizeScale", starSizeScale.toDouble())
        obj.put("nebulaIntensity", nebulaIntensity.toDouble())
        obj.put("backgroundBrightness", backgroundBrightness.toDouble())
        obj.put("glassOpacity", glassOpacity.toDouble())

        val dials = JSONArray()
        dialVariableIds.forEach { dials.put(it) }
        obj.put("dialVariableIds", dials)
        obj.put("coolantWarnC", coolantWarnC.toDouble())
        obj.put("coolantCritC", coolantCritC.toDouble())
        obj.put("rpmWarn", rpmWarn)
        obj.put("rpmCrit", rpmCrit)
        obj.put("batteryLowWarnV", batteryLowWarnV.toDouble())
        obj.put("batteryHighWarnV", batteryHighWarnV.toDouble())
        obj.put("engineLoadWarnPct", engineLoadWarnPct.toDouble())
        obj.put("intakeTempWarnC", intakeTempWarnC.toDouble())
        obj.put("oilTempWarnC", oilTempWarnC.toDouble())
        obj.put("fuelLevelWarnPct", fuelLevelWarnPct.toDouble())
        obj.put("alertSoundEnabled", alertSoundEnabled)

        obj.put("obdLinkMode", obdLinkMode.name)
        obj.put("obdAdapterMac", obdAdapterMac)
        obj.put("obdAdapterName", obdAdapterName)
        obj.put("obdAutoConnect", obdAutoConnect)
        obj.put("obdPollIntervalMs", obdPollIntervalMs)
        obj.put("obdDemoMode", obdDemoMode)
        obj.put("transmission", transmission.name)
        obj.put("maxPowerHp", maxPowerHp)
        obj.put("maxPowerRpm", maxPowerRpm)
        obj.put("maxTorqueNm", maxTorqueNm)
        obj.put("maxTorqueRpm", maxTorqueRpm)

        obj.put("reminderAdvanceDays", reminderAdvanceDays)

        obj.put("odometerBaseKm", odometerBaseKm)
        obj.put("tripAKm", tripAKm)
        obj.put("tripBKm", tripBKm)

        obj.put("picoYPlacaEnabled", picoYPlacaEnabled)
        obj.put("picoYPlacaMode", picoYPlacaMode.name)
        obj.put("plate", plate)
        obj.put("picoYPlacaCity", picoYPlacaCity)
        obj.put("picoYPlacaSchedule", picoYPlacaSchedule)
        val pyp = JSONObject()
        picoYPlacaDigitsByDay.forEach { (day, digits) ->
            pyp.put(day.toString(), digits)
        }
        obj.put("picoYPlacaDigitsByDay", pyp)

        obj.put("connectivityStrategy", connectivityStrategy.name)
        obj.put("zlinkBlockStrategy", zlinkBlockStrategy.name)
        obj.put("zlinkAutoStartProtectionEnabled", zlinkAutoStartProtectionEnabled)
        obj.put("adbLocalPort", adbLocalPort)

        obj.put("windowStrategy", windowStrategy.name)
        obj.put("autoOpenMapsInBase", autoOpenMapsInBase)
        obj.put("autoBringMapsOnHome", autoBringMapsOnHome)
        obj.put("blockMapsPipInWindows", blockMapsPipInWindows)
        obj.put("windowOffsetLeftPx", windowOffsetLeftPx)
        obj.put("windowOffsetTopPx", windowOffsetTopPx)
        obj.put("windowOffsetRightPx", windowOffsetRightPx)
        obj.put("windowOffsetBottomPx", windowOffsetBottomPx)

        obj.put("xuperPackageName", xuperPackageName)
        obj.put("autoPlayMusicOnStart", autoPlayMusicOnStart)
        obj.put("autoPlayAllowForegroundFallback", autoPlayAllowForegroundFallback)
        obj.put("onboardingCompleted", onboardingCompleted)
        val shortcutsArr = JSONArray()
        shortcutPackages.forEach { shortcutsArr.put(it) }
        obj.put("shortcutPackages", shortcutsArr)
        val hiddenArr = JSONArray()
        hiddenPackages.forEach { hiddenArr.put(it) }
        obj.put("hiddenPackages", hiddenArr)
        val fullArr = JSONArray()
        fullscreenPackages.forEach { fullArr.put(it) }
        obj.put("fullscreenPackages", fullArr)
        return obj.toString()
    }

    companion object {
        val DEFAULT_SHORTCUT_PACKAGES = listOf(
            "com.google.android.apps.maps",
            "com.waze",
            "com.google.android.apps.youtube.music",
            "com.nguevara.obdpulse",
            "com.google.android.youtube",
            "com.android.chrome",
        )
        private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
            if (raw.isNullOrBlank()) return fallback
            return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
        }

        private fun parseStringList(arr: JSONArray?): List<String> {
            if (arr == null) return emptyList()
            val out = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val v = arr.optString(i).trim()
                if (v.isNotEmpty()) out.add(v)
            }
            return out
        }

        fun fromJsonString(raw: String?): LauncherSettings {
            if (raw.isNullOrBlank()) return LauncherSettings()
            return try {
                val obj = JSONObject(raw)
                val defaults = LauncherSettings()

                val dials = mutableListOf<String>()
                val dialsArr = obj.optJSONArray("dialVariableIds")
                if (dialsArr != null) {
                    for (i in 0 until dialsArr.length()) {
                        val v = dialsArr.optString(i)
                        if (v.isNotBlank()) dials.add(v)
                    }
                }

                val pypMap = defaults.picoYPlacaDigitsByDay.toMutableMap()
                val pypObj = obj.optJSONObject("picoYPlacaDigitsByDay")
                if (pypObj != null) {
                    val keys = pypObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val day = k.toIntOrNull()
                        if (day != null) {
                            pypMap[day] = pypObj.optString(k, "")
                        }
                    }
                }

                val coolantWarn = obj.optDouble("coolantWarnC", defaults.coolantWarnC.toDouble())
                    .toFloat().coerceIn(85f, 120f)
                val coolantCrit = obj.optDouble("coolantCritC", defaults.coolantCritC.toDouble())
                    .toFloat().coerceIn(coolantWarn + 1f, 125f)
                val rpmWarn = obj.optInt("rpmWarn", defaults.rpmWarn).coerceIn(3000, 7000)
                val rpmCrit = obj.optInt("rpmCrit", defaults.rpmCrit).coerceIn(rpmWarn + 100, 8000)
                val batteryLowWarn = obj.optDouble("batteryLowWarnV", defaults.batteryLowWarnV.toDouble())
                    .toFloat().coerceIn(10f, 14f)
                val batteryHighWarn = obj.optDouble("batteryHighWarnV", defaults.batteryHighWarnV.toDouble())
                    .toFloat().coerceIn(batteryLowWarn + 0.4f, 16f)

                val shortcutsList = parseStringList(obj.optJSONArray("shortcutPackages"))
                val hiddenSet = parseStringList(obj.optJSONArray("hiddenPackages")).toSet()
                val fullscreenSet = parseStringList(obj.optJSONArray("fullscreenPackages")).toSet()

                defaults.copy(
                    driverName = obj.optString("driverName", defaults.driverName),
                    languageTag = obj.optString("languageTag", defaults.languageTag),
                    tempUnit = enumOrDefault(obj.optString("tempUnit"), defaults.tempUnit),
                    distanceUnit = enumOrDefault(obj.optString("distanceUnit"), defaults.distanceUnit),
                    pressureUnit = enumOrDefault(obj.optString("pressureUnit"), defaults.pressureUnit),
                    defaultMediaSource = enumOrDefault(obj.optString("defaultMediaSource"), defaults.defaultMediaSource),
                    defaultMapApp = enumOrDefault(obj.optString("defaultMapApp"), defaults.defaultMapApp),
                    colorThemePreset = enumOrDefault(obj.optString("colorThemePreset"), defaults.colorThemePreset),
                    dayNightMode = enumOrDefault(obj.optString("dayNightMode"), defaults.dayNightMode),
                    dayStartMinutes = obj.optInt("dayStartMinutes", defaults.dayStartMinutes).coerceIn(0, 1439),
                    nightStartMinutes = obj.optInt("nightStartMinutes", defaults.nightStartMinutes).coerceIn(0, 1439),
                    latitude = obj.optDouble("latitude", defaults.latitude),
                    longitude = obj.optDouble("longitude", defaults.longitude),
                    starIntensity = obj.optDouble("starIntensity", defaults.starIntensity.toDouble()).toFloat().coerceIn(0f, 1f),
                    starCount = obj.optInt("starCount", defaults.starCount).coerceIn(200, 3000),
                    starSizeScale = obj.optDouble("starSizeScale", defaults.starSizeScale.toDouble()).toFloat().coerceIn(0.6f, 2.0f),
                    nebulaIntensity = obj.optDouble("nebulaIntensity", defaults.nebulaIntensity.toDouble()).toFloat().coerceIn(0f, 1.5f),
                    backgroundBrightness = obj.optDouble("backgroundBrightness", defaults.backgroundBrightness.toDouble()).toFloat().coerceIn(0.2f, 1.2f),
                    glassOpacity = obj.optDouble("glassOpacity", defaults.glassOpacity.toDouble()).toFloat().coerceIn(0.45f, 0.90f),
                    dialVariableIds = if (dials.size == 4) dials else defaults.dialVariableIds,
                    coolantWarnC = coolantWarn,
                    coolantCritC = coolantCrit,
                    rpmWarn = rpmWarn,
                    rpmCrit = rpmCrit,
                    batteryLowWarnV = batteryLowWarn,
                    batteryHighWarnV = batteryHighWarn,
                    engineLoadWarnPct = obj.optDouble("engineLoadWarnPct", defaults.engineLoadWarnPct.toDouble())
                        .toFloat().coerceIn(50f, 100f),
                    intakeTempWarnC = obj.optDouble("intakeTempWarnC", defaults.intakeTempWarnC.toDouble())
                        .toFloat().coerceIn(30f, 100f),
                    oilTempWarnC = obj.optDouble("oilTempWarnC", defaults.oilTempWarnC.toDouble())
                        .toFloat().coerceIn(80f, 160f),
                    fuelLevelWarnPct = obj.optDouble("fuelLevelWarnPct", defaults.fuelLevelWarnPct.toDouble())
                        .toFloat().coerceIn(0f, 50f),
                    alertSoundEnabled = obj.optBoolean("alertSoundEnabled", defaults.alertSoundEnabled),
                    obdLinkMode = enumOrDefault(obj.optString("obdLinkMode"), defaults.obdLinkMode),
                    obdAdapterMac = obj.optString("obdAdapterMac", defaults.obdAdapterMac),
                    obdAdapterName = obj.optString("obdAdapterName", defaults.obdAdapterName),
                    obdAutoConnect = obj.optBoolean("obdAutoConnect", defaults.obdAutoConnect),
                    obdPollIntervalMs = obj.optInt("obdPollIntervalMs", defaults.obdPollIntervalMs).coerceIn(100, 2000),
                    obdDemoMode = obj.optBoolean("obdDemoMode", defaults.obdDemoMode),
                    transmission = enumOrDefault(obj.optString("transmission"), defaults.transmission),
                    maxPowerHp = obj.optInt("maxPowerHp", defaults.maxPowerHp).coerceIn(60, 500),
                    maxPowerRpm = obj.optInt("maxPowerRpm", defaults.maxPowerRpm).coerceIn(2500, 9000),
                    maxTorqueNm = obj.optInt("maxTorqueNm", defaults.maxTorqueNm).coerceIn(60, 900),
                    maxTorqueRpm = obj.optInt("maxTorqueRpm", defaults.maxTorqueRpm).coerceIn(1500, 8000),
                    reminderAdvanceDays = obj.optInt("reminderAdvanceDays", defaults.reminderAdvanceDays),
                    odometerBaseKm = obj.optDouble("odometerBaseKm", defaults.odometerBaseKm).coerceAtLeast(0.0),
                    tripAKm = obj.optDouble("tripAKm", defaults.tripAKm).coerceAtLeast(0.0),
                    tripBKm = obj.optDouble("tripBKm", defaults.tripBKm).coerceAtLeast(0.0),
                    picoYPlacaEnabled = obj.optBoolean("picoYPlacaEnabled", defaults.picoYPlacaEnabled),
                    picoYPlacaMode = enumOrDefault(obj.optString("picoYPlacaMode"), defaults.picoYPlacaMode),
                    plate = obj.optString("plate", defaults.plate),
                    picoYPlacaCity = obj.optString("picoYPlacaCity", defaults.picoYPlacaCity),
                    picoYPlacaSchedule = obj.optString("picoYPlacaSchedule", defaults.picoYPlacaSchedule),
                    picoYPlacaDigitsByDay = pypMap,
                    connectivityStrategy = enumOrDefault(obj.optString("connectivityStrategy"), defaults.connectivityStrategy),
                    zlinkBlockStrategy = enumOrDefault(obj.optString("zlinkBlockStrategy"), defaults.zlinkBlockStrategy),
                    zlinkAutoStartProtectionEnabled = obj.optBoolean(
                        "zlinkAutoStartProtectionEnabled",
                        defaults.zlinkAutoStartProtectionEnabled,
                    ),
                    adbLocalPort = obj.optInt("adbLocalPort", defaults.adbLocalPort).coerceIn(1, 65535),
                    windowStrategy = enumOrDefault(obj.optString("windowStrategy"), defaults.windowStrategy),
                    autoOpenMapsInBase = obj.optBoolean("autoOpenMapsInBase", defaults.autoOpenMapsInBase),
                    autoBringMapsOnHome = obj.optBoolean("autoBringMapsOnHome", defaults.autoBringMapsOnHome),
                    blockMapsPipInWindows = obj.optBoolean(
                        "blockMapsPipInWindows",
                        defaults.blockMapsPipInWindows,
                    ),
                    windowOffsetLeftPx = obj.optInt("windowOffsetLeftPx", defaults.windowOffsetLeftPx),
                    windowOffsetTopPx = obj.optInt("windowOffsetTopPx", defaults.windowOffsetTopPx),
                    windowOffsetRightPx = obj.optInt("windowOffsetRightPx", defaults.windowOffsetRightPx),
                    windowOffsetBottomPx = obj.optInt("windowOffsetBottomPx", defaults.windowOffsetBottomPx),
                    xuperPackageName = obj.optString("xuperPackageName", defaults.xuperPackageName),
                    autoPlayMusicOnStart = obj.optBoolean("autoPlayMusicOnStart", defaults.autoPlayMusicOnStart),
                    autoPlayAllowForegroundFallback = obj.optBoolean(
                        "autoPlayAllowForegroundFallback",
                        defaults.autoPlayAllowForegroundFallback,
                    ),
                    onboardingCompleted = obj.optBoolean("onboardingCompleted", defaults.onboardingCompleted),
                    shortcutPackages = if (shortcutsList.size == 6) shortcutsList else defaults.shortcutPackages,
                    hiddenPackages = hiddenSet,
                    fullscreenPackages = fullscreenSet,
                )
            } catch (_: Exception) {
                LauncherSettings()
            }
        }
    }
}

class LauncherPreferencesRepository(private val context: Context) {

    private val keySettingsJson = stringPreferencesKey("settings_json_v1")

    val settings: Flow<LauncherSettings> = context.launcherDataStore.data
        .catch { err ->
            if (err is IOException) {
                emit(emptyPreferences())
            } else {
                throw err
            }
        }
        .map { prefs ->
            LauncherSettings.fromJsonString(prefs[keySettingsJson])
        }

    suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        context.launcherDataStore.edit { prefs ->
            val current = LauncherSettings.fromJsonString(prefs[keySettingsJson])
            val updated = transform(current)
            prefs[keySettingsJson] = updated.toJsonString()
        }
    }

    suspend fun replaceAll(newSettings: LauncherSettings) {
        context.launcherDataStore.edit { prefs ->
            prefs[keySettingsJson] = newSettings.toJsonString()
        }
    }
}
