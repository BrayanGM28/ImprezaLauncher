package com.bguerrero.imprezalauncher.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bguerrero.imprezalauncher.BuildConfig
import com.bguerrero.imprezalauncher.R
import com.bguerrero.imprezalauncher.apps.InstalledAppInfo
import com.bguerrero.imprezalauncher.core.DayNightSchedule
import com.bguerrero.imprezalauncher.core.MediaSourceId
import com.bguerrero.imprezalauncher.core.ScreenMode
import com.bguerrero.imprezalauncher.obd.ObdCatalog
import com.bguerrero.imprezalauncher.obd.ObdDevice
import com.bguerrero.imprezalauncher.obd.ObdSnapshot
import com.bguerrero.imprezalauncher.core.PicoYPlaca
import com.bguerrero.imprezalauncher.data.ColorThemePreset
import com.bguerrero.imprezalauncher.data.ConnectivityStrategy
import com.bguerrero.imprezalauncher.data.DayNightMode
import com.bguerrero.imprezalauncher.data.DistanceUnit
import com.bguerrero.imprezalauncher.data.LauncherSettings
import com.bguerrero.imprezalauncher.data.MapApp
import com.bguerrero.imprezalauncher.data.ObdLinkMode
import com.bguerrero.imprezalauncher.data.PicoYPlacaMode
import com.bguerrero.imprezalauncher.data.PressureUnit
import com.bguerrero.imprezalauncher.data.TempUnit
import com.bguerrero.imprezalauncher.data.TransmissionType
import com.bguerrero.imprezalauncher.data.WindowStrategy
import com.bguerrero.imprezalauncher.data.ZlinkBlockStrategy
import com.bguerrero.imprezalauncher.maintenance.MaintenanceReminderEntity
import com.bguerrero.imprezalauncher.maintenance.MaintenanceType
import com.bguerrero.imprezalauncher.maintenance.MaintenanceUiState
import com.bguerrero.imprezalauncher.ui.components.CalendarDatePickerModal
import com.bguerrero.imprezalauncher.ui.components.GlassPanel
import com.bguerrero.imprezalauncher.ui.icons.LauncherIcons
import com.bguerrero.imprezalauncher.ui.theme.ImprezaDimens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaThemeTokens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaTypography
import com.bguerrero.imprezalauncher.windows.WindowLabState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SettingsSection(val title: String) {
    GENERAL("General"),
    APPEARANCE("Apariencia"),
    VEHICLE_PANEL("Panel del vehículo"),
    OBD2("OBD2"),
    SHORTCUTS("Accesos directos"),
    MAINTENANCE("Mantenimiento"),
    ODOMETERS("Odómetros"),
    PICO_Y_PLACA("Pico y placa"),
    CONNECTIONS_ZLINK("Conexiones y Zlink"),
    WINDOWS("Ventanas"),
    MUSIC("Música"),
    BACKUP("Respaldo"),
    DIAGNOSTICS("Diagnóstico y acerca de"),
}

/**
 * Menú completo de Ajustes del launcher (13 secciones, §8).
 * Se muestra a pantalla completa dentro del área de contenido sin ocultar la columna izquierda.
 */
@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    obdSnapshot: ObdSnapshot,
    obdDevices: List<ObdDevice>,
    maintenanceState: MaintenanceUiState,
    installedApps: List<InstalledAppInfo>,
    showDemoAlert: Boolean,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onOpenShortcutPicker: (Int) -> Unit,
    onToggleDemoAlert: () -> Unit,
    onRefreshObdDevices: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onConnectObdNow: () -> Unit,
    onCalibrateOdometerKm: (Double) -> Unit,
    onResetTripA: () -> Unit,
    onResetTripB: () -> Unit,
    onAddMaintenanceEvent: (
        type: MaintenanceType,
        title: String,
        odometerKm: Double,
        notes: String,
        cost: Double?,
        tireFlPsi: Float?,
        tireFrPsi: Float?,
        tireRlPsi: Float?,
        tireRrPsi: Float?,
        dateEpochMs: Long,
        updateMatchingReminder: Boolean,
    ) -> Unit,
    onDeleteMaintenanceEvent: (Long) -> Unit,
    onToggleReminderEnabled: (MaintenanceReminderEntity) -> Unit,
    onUpdateReminder: (MaintenanceReminderEntity) -> Unit,
    onMarkReminderDone: (MaintenanceReminderEntity) -> Unit,
    onUpdateDocumentExpiry: (docType: String, label: String, expiryMs: Long?) -> Unit,
    onReopenOnboarding: () -> Unit,
    windowLabState: WindowLabState,
    onTestLocalAdb: () -> Unit,
    onDiscoverAdbPort: () -> Unit,
    onRefreshWindowTasks: () -> Unit,
    onSelectWindowTask: (Int) -> Unit,
    onResizeSelectedWindowTask: (ScreenMode) -> Unit,
    onRestoreMapsPip: () -> Unit,
    onTestAutoPlayMusic: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    backupStatusMessage: String?,
    recentLogLines: List<String>,
    onExportLogs: () -> Unit,
    onClearLogs: () -> Unit,
    onClose: () -> Unit,
    initialSection: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = ImprezaThemeTokens.colors
    val startSection = remember(initialSection) {
        SettingsSection.entries.firstOrNull { it.name == initialSection } ?: SettingsSection.GENERAL
    }
    var selectedSection by remember(initialSection) { mutableStateOf(startSection) }
    var datePickerState by remember { mutableStateOf<DatePickerRequest?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        GlassPanel(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    colors.bgTop.copy(alpha = 0.94f),
                    RoundedCornerShape(ImprezaDimens.glassRadius),
                ),
            cornerRadius = ImprezaDimens.glassRadius,
            showBorder = true,
        ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Encabezado superior con botón volver
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        imageVector = LauncherIcons.Back,
                        contentDescription = stringResource(R.string.action_back),
                        colorFilter = ColorFilter.tint(colors.text),
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                        text = stringResource(R.string.shortcut_launcher_settings),
                        style = ImprezaTypography.greeting.copy(color = colors.text),
                    )
                    BasicText(
                        text = selectedSection.title,
                        style = ImprezaTypography.gaugeLabel.copy(color = colors.accent),
                    )
                }
                BasicText(
                    text = "Guardado automático",
                    style = ImprezaTypography.gaugeLabel.copy(color = colors.textMuted),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.glassBorder),
            )

            // Cuerpo: lista izquierda (~260 dp = 520 px) + detalle derecha
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .width(248.dp)
                        .fillMaxHeight()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(SettingsSection.entries) { section ->
                        val selected = section == selectedSection
                        val shape = RoundedCornerShape(12.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(shape)
                                .background(
                                    if (selected) colors.accent.copy(alpha = 0.22f)
                                    else Color.Transparent,
                                    shape,
                                )
                                .border(
                                    width = if (selected) 1.dp else 0.dp,
                                    color = if (selected) colors.accent.copy(alpha = 0.6f)
                                    else Color.Transparent,
                                    shape = shape,
                                )
                                .clickable { selectedSection = section }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            BasicText(
                                text = section.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = ImprezaTypography.settingsItem.copy(
                                    fontSize = 14.sp,
                                    color = if (selected) colors.accent else colors.textSoft,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(colors.glassBorder),
                )

                val scrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(scrollState)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (selectedSection) {
                        SettingsSection.GENERAL -> GeneralSection(settings, onUpdateSettings)
                        SettingsSection.APPEARANCE -> AppearanceSection(settings, onUpdateSettings)
                        SettingsSection.VEHICLE_PANEL -> VehiclePanelSection(
                            settings = settings,
                            supportedVariableCount = obdSnapshot.supportedIds.size,
                            showDemoAlert = showDemoAlert,
                            onUpdate = onUpdateSettings,
                            onToggleDemoAlert = onToggleDemoAlert,
                        )
                        SettingsSection.OBD2 -> ObdSection(
                            settings = settings,
                            obdSnapshot = obdSnapshot,
                            obdDevices = obdDevices,
                            onUpdate = onUpdateSettings,
                            onRefreshDevices = onRefreshObdDevices,
                            onOpenBluetoothSettings = onOpenBluetoothSettings,
                            onConnectNow = onConnectObdNow,
                        )
                        SettingsSection.SHORTCUTS -> ShortcutsSection(
                            settings = settings,
                            installedApps = installedApps,
                            onEditSlot = onOpenShortcutPicker,
                            onUnhidePackage = { pkg ->
                                onUpdateSettings { cur ->
                                    cur.copy(hiddenPackages = cur.hiddenPackages - pkg)
                                }
                            },
                        )
                        SettingsSection.MAINTENANCE -> MaintenanceSettingsSection(
                            settings = settings,
                            maintenanceState = maintenanceState,
                            onUpdate = onUpdateSettings,
                            onRequestDatePicker = { title, initialMs, onPicked ->
                                datePickerState = DatePickerRequest(title, initialMs, onPicked)
                            },
                            onAddEvent = onAddMaintenanceEvent,
                            onDeleteEvent = onDeleteMaintenanceEvent,
                            onToggleReminderEnabled = onToggleReminderEnabled,
                            onUpdateReminder = onUpdateReminder,
                            onMarkReminderDone = onMarkReminderDone,
                            onUpdateDocumentExpiry = onUpdateDocumentExpiry,
                        )
                        SettingsSection.ODOMETERS -> OdometersSection(
                            settings = settings,
                            maintenanceState = maintenanceState,
                            onCalibrateOdometerKm = onCalibrateOdometerKm,
                            onResetTripA = onResetTripA,
                            onResetTripB = onResetTripB,
                        )
                        SettingsSection.PICO_Y_PLACA -> PicoYPlacaSection(settings, onUpdateSettings)
                        SettingsSection.CONNECTIONS_ZLINK -> ConnectionsZlinkSection(settings, onUpdateSettings)
                        SettingsSection.WINDOWS -> WindowsSection(
                            settings = settings,
                            installedApps = installedApps,
                            onUpdate = onUpdateSettings,
                        )
                        SettingsSection.MUSIC -> MusicSection(
                            settings = settings,
                            onUpdate = onUpdateSettings,
                            onTestAutoPlayMusic = onTestAutoPlayMusic,
                        )
                        SettingsSection.BACKUP -> BackupSection(
                            statusMessage = backupStatusMessage,
                            onExportBackup = onExportBackup,
                            onImportBackup = onImportBackup,
                        )
                        SettingsSection.DIAGNOSTICS -> DiagnosticsSection(
                            settings = settings,
                            onReopenOnboarding = onReopenOnboarding,
                            windowLabState = windowLabState,
                            onTestLocalAdb = onTestLocalAdb,
                            onDiscoverAdbPort = onDiscoverAdbPort,
                            onRefreshWindowTasks = onRefreshWindowTasks,
                            onSelectWindowTask = onSelectWindowTask,
                            onResizeSelectedWindowTask = onResizeSelectedWindowTask,
                            onRestoreMapsPip = onRestoreMapsPip,
                            recentLogLines = recentLogLines,
                            onExportLogs = onExportLogs,
                            onClearLogs = onClearLogs,
                        )
                    }
                }
            }
        }
        }

        val activePicker = datePickerState
        if (activePicker != null) {
            CalendarDatePickerModal(
                title = activePicker.title,
                initialEpochMs = activePicker.initialEpochMs,
                onSelectDate = { pickedMs ->
                    activePicker.onSelect(pickedMs)
                    datePickerState = null
                },
                onDismiss = { datePickerState = null },
            )
        }
    }
}

private data class DatePickerRequest(
    val title: String,
    val initialEpochMs: Long,
    val onSelect: (Long) -> Unit,
)

@Composable
private fun GeneralSection(
    settings: LauncherSettings,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    SettingTextInputRow(
        label = "Nombre del conductor",
        value = settings.driverName,
        placeholder = "Brayan",
        onValueChange = { name -> onUpdate { it.copy(driverName = name) } },
    )
    SettingChipGroup(
        label = "Unidad de temperatura",
        options = TempUnit.entries.map { it to it.label },
        selected = settings.tempUnit,
        onSelect = { unit -> onUpdate { it.copy(tempUnit = unit) } },
    )
    SettingChipGroup(
        label = "Unidad de distancia",
        options = DistanceUnit.entries.map { it to it.label },
        selected = settings.distanceUnit,
        onSelect = { unit -> onUpdate { it.copy(distanceUnit = unit) } },
    )
    SettingChipGroup(
        label = "Unidad de presión",
        options = PressureUnit.entries.map { it to it.label },
        selected = settings.pressureUnit,
        onSelect = { unit -> onUpdate { it.copy(pressureUnit = unit) } },
    )
    SettingChipGroup(
        label = "Reproductor por defecto al iniciar",
        options = MediaSourceId.entries.map { it to it.label },
        selected = settings.defaultMediaSource,
        onSelect = { src -> onUpdate { it.copy(defaultMediaSource = src) } },
    )
    SettingChipGroup(
        label = "Mapa por defecto",
        options = MapApp.entries.map { it to it.label },
        selected = settings.defaultMapApp,
        onSelect = { map -> onUpdate { it.copy(defaultMapApp = map) } },
    )
}

@Composable
private fun AppearanceSection(
    settings: LauncherSettings,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    val isDayNow = DayNightSchedule.isDayNow(settings)
    SettingChipGroup(
        label = "Tema de colores (día y noche)",
        options = ColorThemePreset.entries.map { it to it.label },
        selected = settings.colorThemePreset,
        onSelect = { preset -> onUpdate { it.copy(colorThemePreset = preset) } },
    )
    SettingInfoCard(
        title = "Estado actual",
        body = "${settings.colorThemePreset.label} · ${if (isDayNow) "Modo Día" else "Modo Noche"}",
    )
    SettingChipGroup(
        label = "Modo día / noche",
        options = DayNightMode.entries.map { it to it.label },
        selected = settings.dayNightMode,
        onSelect = { mode -> onUpdate { it.copy(dayNightMode = mode) } },
    )
    if (settings.dayNightMode == DayNightMode.AUTO_SCHEDULE) {
        SettingStepperRow(
            label = "Inicio modo día",
            valueText = DayNightSchedule.formatMinutes(settings.dayStartMinutes),
            onDecrease = { onUpdate { it.copy(dayStartMinutes = (it.dayStartMinutes - 30 + 1440) % 1440) } },
            onIncrease = { onUpdate { it.copy(dayStartMinutes = (it.dayStartMinutes + 30) % 1440) } },
        )
        SettingStepperRow(
            label = "Inicio modo noche",
            valueText = DayNightSchedule.formatMinutes(settings.nightStartMinutes),
            onDecrease = { onUpdate { it.copy(nightStartMinutes = (it.nightStartMinutes - 30 + 1440) % 1440) } },
            onIncrease = { onUpdate { it.copy(nightStartMinutes = (it.nightStartMinutes + 30) % 1440) } },
        )
    }
    SettingStepperRow(
        label = "Cantidad de estrellas",
        valueText = "${settings.starCount}",
        onDecrease = { onUpdate { it.copy(starCount = (it.starCount - 200).coerceIn(200, 3000)) } },
        onIncrease = { onUpdate { it.copy(starCount = (it.starCount + 200).coerceIn(200, 3000)) } },
    )
    SettingStepperRow(
        label = "Tamaño de estrellas",
        valueText = String.format(Locale.US, "%.1f×", settings.starSizeScale),
        onDecrease = { onUpdate { it.copy(starSizeScale = (it.starSizeScale - 0.2f).coerceIn(0.6f, 2.0f)) } },
        onIncrease = { onUpdate { it.copy(starSizeScale = (it.starSizeScale + 0.2f).coerceIn(0.6f, 2.0f)) } },
    )
    SettingStepperRow(
        label = "Intensidad de estrellas",
        valueText = "${(settings.starIntensity * 100).toInt()} %",
        onDecrease = { onUpdate { it.copy(starIntensity = (it.starIntensity - 0.1f).coerceIn(0f, 1f)) } },
        onIncrease = { onUpdate { it.copy(starIntensity = (it.starIntensity + 0.1f).coerceIn(0f, 1f)) } },
    )
    SettingStepperRow(
        label = "Intensidad de nebulosa",
        valueText = "${(settings.nebulaIntensity * 100).toInt()} %",
        onDecrease = { onUpdate { it.copy(nebulaIntensity = (it.nebulaIntensity - 0.15f).coerceIn(0f, 1.5f)) } },
        onIncrease = { onUpdate { it.copy(nebulaIntensity = (it.nebulaIntensity + 0.15f).coerceIn(0f, 1.5f)) } },
    )
    SettingStepperRow(
        label = "Oscuridad / brillo del fondo",
        valueText = "${(settings.backgroundBrightness * 100).toInt()} %",
        onDecrease = { onUpdate { it.copy(backgroundBrightness = (it.backgroundBrightness - 0.05f).coerceIn(0.2f, 1.2f)) } },
        onIncrease = { onUpdate { it.copy(backgroundBrightness = (it.backgroundBrightness + 0.05f).coerceIn(0.2f, 1.2f)) } },
    )
    SettingStepperRow(
        label = "Opacidad de paneles de vidrio",
        valueText = "${(settings.glassOpacity * 100).toInt()} %",
        onDecrease = { onUpdate { it.copy(glassOpacity = (it.glassOpacity - 0.05f).coerceIn(0.45f, 0.90f)) } },
        onIncrease = { onUpdate { it.copy(glassOpacity = (it.glassOpacity + 0.05f).coerceIn(0.45f, 0.90f)) } },
    )
}

@Composable
private fun VehiclePanelSection(
    settings: LauncherSettings,
    supportedVariableCount: Int,
    showDemoAlert: Boolean,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onToggleDemoAlert: () -> Unit,
) {
    if (settings.obdDemoMode) {
        SettingToggleRow(
            label = "Alerta demo refrigerante (108 °C)",
            checked = showDemoAlert,
            onToggle = onToggleDemoAlert,
        )
    }
    SettingStepperRow(
        label = "Refrigerante advertencia",
        valueText = "${settings.coolantWarnC.toInt()} °C",
        onDecrease = { onUpdate { it.copy(coolantWarnC = (it.coolantWarnC - 1f).coerceIn(85f, it.coolantCritC - 1f)) } },
        onIncrease = { onUpdate { it.copy(coolantWarnC = (it.coolantWarnC + 1f).coerceIn(85f, it.coolantCritC - 1f)) } },
    )
    SettingStepperRow(
        label = "Refrigerante crítico",
        valueText = "${settings.coolantCritC.toInt()} °C",
        onDecrease = { onUpdate { it.copy(coolantCritC = (it.coolantCritC - 1f).coerceIn(it.coolantWarnC + 1f, 125f)) } },
        onIncrease = { onUpdate { it.copy(coolantCritC = (it.coolantCritC + 1f).coerceIn(it.coolantWarnC + 1f, 125f)) } },
    )
    SettingStepperRow(
        label = "RPM advertencia",
        valueText = "${settings.rpmWarn} rpm",
        onDecrease = { onUpdate { it.copy(rpmWarn = (it.rpmWarn - 100).coerceIn(3000, 7000)) } },
        onIncrease = { onUpdate { it.copy(rpmWarn = (it.rpmWarn + 100).coerceIn(3000, 7000)) } },
    )
    SettingStepperRow(
        label = "RPM crítico",
        valueText = "${settings.rpmCrit} rpm",
        onDecrease = { onUpdate { it.copy(rpmCrit = (it.rpmCrit - 100).coerceIn(it.rpmWarn + 100, 8000)) } },
        onIncrease = { onUpdate { it.copy(rpmCrit = (it.rpmCrit + 100).coerceIn(it.rpmWarn + 100, 8000)) } },
    )
    SettingStepperRow(
        label = "Batería: voltaje mínimo",
        valueText = String.format(Locale.US, "%.1f V", settings.batteryLowWarnV),
        onDecrease = {
            onUpdate { it.copy(batteryLowWarnV = (it.batteryLowWarnV - 0.1f).coerceIn(10f, it.batteryHighWarnV - 0.4f)) }
        },
        onIncrease = {
            onUpdate { it.copy(batteryLowWarnV = (it.batteryLowWarnV + 0.1f).coerceIn(10f, it.batteryHighWarnV - 0.4f)) }
        },
    )
    SettingStepperRow(
        label = "Batería: voltaje máximo",
        valueText = String.format(Locale.US, "%.1f V", settings.batteryHighWarnV),
        onDecrease = {
            onUpdate { it.copy(batteryHighWarnV = (it.batteryHighWarnV - 0.1f).coerceIn(it.batteryLowWarnV + 0.4f, 16f)) }
        },
        onIncrease = {
            onUpdate { it.copy(batteryHighWarnV = (it.batteryHighWarnV + 0.1f).coerceIn(it.batteryLowWarnV + 0.4f, 16f)) }
        },
    )
    SettingStepperRow(
        label = "Carga motor advertencia",
        valueText = "${settings.engineLoadWarnPct.toInt()} %",
        onDecrease = { onUpdate { it.copy(engineLoadWarnPct = (it.engineLoadWarnPct - 1f).coerceIn(50f, 100f)) } },
        onIncrease = { onUpdate { it.copy(engineLoadWarnPct = (it.engineLoadWarnPct + 1f).coerceIn(50f, 100f)) } },
    )
    SettingStepperRow(
        label = "Admisión advertencia",
        valueText = "${settings.intakeTempWarnC.toInt()} °C",
        onDecrease = { onUpdate { it.copy(intakeTempWarnC = (it.intakeTempWarnC - 1f).coerceIn(30f, 100f)) } },
        onIncrease = { onUpdate { it.copy(intakeTempWarnC = (it.intakeTempWarnC + 1f).coerceIn(30f, 100f)) } },
    )
    SettingStepperRow(
        label = "Aceite advertencia",
        valueText = "${settings.oilTempWarnC.toInt()} °C",
        onDecrease = { onUpdate { it.copy(oilTempWarnC = (it.oilTempWarnC - 1f).coerceIn(80f, 160f)) } },
        onIncrease = { onUpdate { it.copy(oilTempWarnC = (it.oilTempWarnC + 1f).coerceIn(80f, 160f)) } },
    )
    SettingStepperRow(
        label = "Combustible mínimo",
        valueText = "${settings.fuelLevelWarnPct.toInt()} %",
        onDecrease = { onUpdate { it.copy(fuelLevelWarnPct = (it.fuelLevelWarnPct - 1f).coerceIn(0f, 50f)) } },
        onIncrease = { onUpdate { it.copy(fuelLevelWarnPct = (it.fuelLevelWarnPct + 1f).coerceIn(0f, 50f)) } },
    )
    SettingToggleRow(
        label = "Sonido de alerta (apagado por defecto)",
        checked = settings.alertSoundEnabled,
        onToggle = { onUpdate { it.copy(alertSoundEnabled = !it.alertSoundEnabled) } },
    )
    SettingInfoCard(
        title = "Selector de 4 diales",
        body = "Toca un dial en el panel para elegir una variable soportada. Variables disponibles ahora: $supportedVariableCount. Diales actuales: ${
            settings.dialVariableIds.map { ObdCatalog.getOrNull(it)?.shortName ?: it }.joinToString(", ")
        }.",
    )
}

@Composable
private fun ObdSection(
    settings: LauncherSettings,
    obdSnapshot: ObdSnapshot,
    obdDevices: List<ObdDevice>,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onRefreshDevices: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onConnectNow: () -> Unit,
) {
    SettingInfoCard(
        title = "Estado OBD2",
        body = "${obdSnapshot.connectionState.label}${if (obdSnapshot.statusMessage.isBlank()) "" else " · ${obdSnapshot.statusMessage}"}",
    )
    SettingChipGroup(
        label = "Tipo de conexión ELM327",
        options = ObdLinkMode.entries.map { it to it.label },
        selected = settings.obdLinkMode,
        onSelect = { mode -> onUpdate { it.copy(obdLinkMode = mode) } },
    )
    SettingToggleRow(
        label = "Conexión automática al adaptador guardado",
        checked = settings.obdAutoConnect,
        onToggle = { onUpdate { it.copy(obdAutoConnect = !it.obdAutoConnect) } },
    )
    SettingToggleRow(
        label = "Modo demo OBD2",
        checked = settings.obdDemoMode,
        onToggle = { onUpdate { it.copy(obdDemoMode = !it.obdDemoMode) } },
    )
    SettingChipGroup(
        label = "Adaptador emparejado",
        options = obdDevices.map { it.address to "${it.name} · ${it.type.label}" },
        selected = settings.obdAdapterMac,
        onSelect = { address ->
            val device = obdDevices.firstOrNull { it.address == address } ?: return@SettingChipGroup
            onUpdate {
                it.copy(
                    obdAdapterMac = device.address,
                    obdAdapterName = device.name,
                    obdLinkMode = if (device.type == com.bguerrero.imprezalauncher.obd.LinkType.BLE) {
                        ObdLinkMode.BLE
                    } else {
                        ObdLinkMode.CLASSIC
                    },
                    obdDemoMode = false,
                )
            }
        },
    )
    SettingActionRow(label = "Actualizar lista de adaptadores", onClick = onRefreshDevices)
    SettingActionRow(
        label = "Buscar / emparejar desde Ajustes Bluetooth",
        onClick = onOpenBluetoothSettings,
    )
    if (!settings.obdDemoMode && settings.obdAdapterMac.isNotBlank()) {
        SettingActionRow(label = "Conectar adaptador ahora", onClick = onConnectNow)
    }
    if (obdDevices.isEmpty()) {
        SettingInfoCard(
            title = "Sin dispositivos emparejados",
            body = "Empareja el ELM327 desde los ajustes Bluetooth de Android y actualiza la lista. No se inicia un escaneo Bluetooth desde el launcher.",
        )
    }
    SettingStepperRow(
        label = "Intervalo de consulta",
        valueText = "${settings.obdPollIntervalMs} ms",
        onDecrease = { onUpdate { it.copy(obdPollIntervalMs = (it.obdPollIntervalMs - 50).coerceIn(100, 1000)) } },
        onIncrease = { onUpdate { it.copy(obdPollIntervalMs = (it.obdPollIntervalMs + 50).coerceIn(100, 1000)) } },
    )
    SettingChipGroup(
        label = "Transmisión del Impreza G4 2014",
        options = TransmissionType.entries.map { it to it.label },
        selected = settings.transmission,
        onSelect = { tr -> onUpdate { it.copy(transmission = tr) } },
    )
    SettingStepperRow(
        label = "Potencia máxima (hp)",
        valueText = "${settings.maxPowerHp} hp",
        onDecrease = { onUpdate { it.copy(maxPowerHp = (it.maxPowerHp - 2).coerceIn(60, 500)) } },
        onIncrease = { onUpdate { it.copy(maxPowerHp = (it.maxPowerHp + 2).coerceIn(60, 500)) } },
    )
    SettingStepperRow(
        label = "RPM de potencia máxima",
        valueText = "${settings.maxPowerRpm} rpm",
        onDecrease = { onUpdate { it.copy(maxPowerRpm = (it.maxPowerRpm - 100).coerceIn(3000, 9000)) } },
        onIncrease = { onUpdate { it.copy(maxPowerRpm = (it.maxPowerRpm + 100).coerceIn(3000, 9000)) } },
    )
    SettingStepperRow(
        label = "Torque máximo (Nm)",
        valueText = "${settings.maxTorqueNm} Nm",
        onDecrease = { onUpdate { it.copy(maxTorqueNm = (it.maxTorqueNm - 2).coerceIn(60, 900)) } },
        onIncrease = { onUpdate { it.copy(maxTorqueNm = (it.maxTorqueNm + 2).coerceIn(60, 900)) } },
    )
    SettingStepperRow(
        label = "RPM de torque máximo",
        valueText = "${settings.maxTorqueRpm} rpm",
        onDecrease = { onUpdate { it.copy(maxTorqueRpm = (it.maxTorqueRpm - 100).coerceIn(1500, 7500)) } },
        onIncrease = { onUpdate { it.copy(maxTorqueRpm = (it.maxTorqueRpm + 100).coerceIn(1500, 7500)) } },
    )
    SettingInfoCard(
        title = "Cálculo OBDPulse integrado",
        body = "Potencia (hp) y Torque (Nm) estimados se calculan con la fórmula de OBDPulse usando potencia máx. @ RPM, torque máx. @ RPM, carga del motor o MAF.",
    )
}

@Composable
private fun ShortcutsSection(
    settings: LauncherSettings,
    installedApps: List<InstalledAppInfo>,
    onEditSlot: (Int) -> Unit,
    onUnhidePackage: (String) -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    val byPkg = remember(installedApps) { installedApps.associateBy { it.packageName } }

    SettingCardContainer(title = "6 accesos directos (Página 2)") {
        settings.shortcutPackages.forEachIndexed { index, pkg ->
            val app = byPkg[pkg]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.04f))
                    .clickable { onEditSlot(index) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                        text = "Acceso #${index + 1}: ${app?.label ?: pkg}",
                        style = ImprezaTypography.gaugeLabel.copy(
                            color = colors.text,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    BasicText(
                        text = pkg,
                        style = ImprezaTypography.gaugeUnit.copy(color = colors.textMuted),
                    )
                }
                SmallActionChip(label = "Cambiar", onClick = { onEditSlot(index) })
            }
        }
    }

    SettingCardContainer(title = "Apps ocultas del cajón (${settings.hiddenPackages.size})") {
        if (settings.hiddenPackages.isEmpty()) {
            BasicText(
                text = "No hay aplicaciones ocultas.",
                style = ImprezaTypography.gaugeLabel.copy(color = colors.textMuted),
            )
        } else {
            for (pkg in settings.hiddenPackages.sorted()) {
                val label = byPkg[pkg]?.label ?: pkg
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = label,
                        style = ImprezaTypography.gaugeLabel.copy(color = colors.text),
                        modifier = Modifier.weight(1f),
                    )
                    SmallActionChip(label = "Mostrar", onClick = { onUnhidePackage(pkg) })
                }
            }
        }
    }
}

@Composable
private fun MaintenanceSettingsSection(
    settings: LauncherSettings,
    maintenanceState: MaintenanceUiState,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onRequestDatePicker: (title: String, initialEpochMs: Long, onPicked: (Long) -> Unit) -> Unit,
    onAddEvent: (
        type: MaintenanceType,
        title: String,
        odometerKm: Double,
        notes: String,
        cost: Double?,
        tireFlPsi: Float?,
        tireFrPsi: Float?,
        tireRlPsi: Float?,
        tireRrPsi: Float?,
        dateEpochMs: Long,
        updateMatchingReminder: Boolean,
    ) -> Unit,
    onDeleteEvent: (Long) -> Unit,
    onToggleReminderEnabled: (MaintenanceReminderEntity) -> Unit,
    onUpdateReminder: (MaintenanceReminderEntity) -> Unit,
    onMarkReminderDone: (MaintenanceReminderEntity) -> Unit,
    onUpdateDocumentExpiry: (docType: String, label: String, expiryMs: Long?) -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    var activeTab by remember { mutableStateOf(0) } // 0=Recordatorios, 1=Registrar, 2=Historial y SOAT
    var editingReminderId by remember { mutableStateOf<Long?>(null) }

    // Selector de subpestañas amigable
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val tabs = listOf("Recordatorios", "Registrar cambio", "Historial y SOAT")
        tabs.forEachIndexed { index, title ->
            val selected = activeTab == index
            val tabShape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(tabShape)
                    .background(
                        if (selected) colors.accent.copy(alpha = 0.26f)
                        else Color.White.copy(alpha = 0.06f),
                        tabShape,
                    )
                    .border(
                        width = if (selected) 1.25.dp else 0.75.dp,
                        color = if (selected) colors.accent else colors.glassBorder,
                        shape = tabShape,
                    )
                    .clickable { activeTab = index }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = ImprezaTypography.gaugeLabel.copy(
                        fontSize = 13.sp,
                        color = if (selected) colors.accent else colors.text,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                )
            }
        }
    }

    when (activeTab) {
        0 -> {
            // TAB 1: Recordatorios editables (km, intervalo y fecha)
            val currentKm = maintenanceState.odometer.totalKm
            SettingCardContainer(title = "Recordatorios de mantenimiento (${currentKm.toInt()} km actuales)") {
                for (rem in maintenanceState.reminders) {
                    val remainingKm = rem.intervalKm?.let { (rem.lastDoneKm + it) - currentKm }
                    val kmDue = remainingKm != null && remainingKm <= 0.0
                    val intervalDesc = listOfNotNull(
                        rem.intervalKm?.let { "Cada $it km" },
                        rem.intervalMonths?.let { "Cada $it mes(es)" },
                        rem.intervalDays?.let { "Cada $it días" },
                    ).joinToString(" · ").ifBlank { "Sin intervalo" }
                    val statusText = when {
                        !rem.enabled -> "Pausado"
                        kmDue -> "Vencido por ${(-remainingKm!!).toInt()} km"
                        remainingKm != null -> "Faltan ${remainingKm.toInt()} km"
                        else -> "Activo"
                    }
                    val statusColor = when {
                        !rem.enabled -> colors.textMuted
                        kmDue -> colors.warn
                        else -> colors.ok
                    }

                    val cardShape = RoundedCornerShape(12.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(Color.White.copy(alpha = 0.045f), cardShape)
                            .border(0.75.dp, colors.glassBorder, cardShape)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                BasicText(
                                    text = rem.label,
                                    style = ImprezaTypography.settingsItem.copy(
                                        fontSize = 14.sp,
                                        color = if (rem.enabled) colors.text else colors.textMuted,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                                BasicText(
                                    text = "$intervalDesc · Último: ${rem.lastDoneKm.toInt()} km (${dateFmt.format(Date(rem.lastDoneEpochMs))})",
                                    style = ImprezaTypography.gaugeLabel.copy(color = colors.textMuted),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(statusColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                BasicText(
                                    text = statusText,
                                    style = ImprezaTypography.gaugeUnit.copy(
                                        color = statusColor,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SmallActionChip(
                                label = "Hecho hoy",
                                onClick = { onMarkReminderDone(rem) },
                            )
                            SmallActionChip(
                                label = if (editingReminderId == rem.id) "Cerrar edición" else "Editar fecha / km / intervalo",
                                onClick = {
                                    editingReminderId = if (editingReminderId == rem.id) null else rem.id
                                },
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            SmallActionChip(
                                label = if (rem.enabled) "ON" else "OFF",
                                onClick = { onToggleReminderEnabled(rem) },
                            )
                        }

                        if (editingReminderId == rem.id) {
                            var draftIntervalKm by remember(rem.id, rem.intervalKm) {
                                mutableStateOf(rem.intervalKm?.toString().orEmpty())
                            }
                            var draftIntervalMonths by remember(rem.id, rem.intervalMonths) {
                                mutableStateOf(rem.intervalMonths?.toString().orEmpty())
                            }
                            var draftIntervalDays by remember(rem.id, rem.intervalDays) {
                                mutableStateOf(rem.intervalDays?.toString().orEmpty())
                            }
                            var draftLastKm by remember(rem.id, rem.lastDoneKm) {
                                mutableStateOf(rem.lastDoneKm.toInt().toString())
                            }
                            var draftLastEpochMs by remember(rem.id, rem.lastDoneEpochMs) {
                                mutableStateOf(rem.lastDoneEpochMs)
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x88040B18))
                                    .border(0.75.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    InlineMiniField(
                                        label = "Cada cuántos km",
                                        value = draftIntervalKm,
                                        onValueChange = { draftIntervalKm = it.filter(Char::isDigit).take(6) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    InlineMiniField(
                                        label = "Cada cuántos meses",
                                        value = draftIntervalMonths,
                                        onValueChange = { draftIntervalMonths = it.filter(Char::isDigit).take(3) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    InlineMiniField(
                                        label = "O cada cuántos días",
                                        value = draftIntervalDays,
                                        onValueChange = { draftIntervalDays = it.filter(Char::isDigit).take(4) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    InlineMiniField(
                                        label = "Último cambio (km)",
                                        value = draftLastKm,
                                        onValueChange = { draftLastKm = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    InlineDatePickerButton(
                                        label = "Fecha último cambio",
                                        dateText = dateFmt.format(Date(draftLastEpochMs)),
                                        onClick = {
                                            onRequestDatePicker(
                                                "Último cambio · ${rem.label}",
                                                draftLastEpochMs,
                                            ) { pickedMs ->
                                                draftLastEpochMs = pickedMs
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                SettingActionButton(
                                    label = "Guardar cambios en ${rem.label}",
                                    onClick = {
                                        onUpdateReminder(
                                            rem.copy(
                                                intervalKm = draftIntervalKm.toIntOrNull()?.takeIf { it > 0 },
                                                intervalMonths = draftIntervalMonths.toIntOrNull()?.takeIf { it > 0 },
                                                intervalDays = draftIntervalDays.toIntOrNull()?.takeIf { it > 0 },
                                                lastDoneKm = draftLastKm.toDoubleOrNull()?.coerceAtLeast(0.0)
                                                    ?: rem.lastDoneKm,
                                                lastDoneEpochMs = draftLastEpochMs,
                                            ),
                                        )
                                        editingReminderId = null
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        1 -> {
            // TAB 2: Registrar un nuevo cambio/mantenimiento (con calendario visual y km editables)
            var selectedType by remember { mutableStateOf(MaintenanceType.OIL_CHANGE) }
            var customTitle by remember { mutableStateOf("") }
            var eventEpochMs by remember { mutableStateOf(System.currentTimeMillis()) }
            var eventKmText by remember(maintenanceState.odometer.totalKm) {
                mutableStateOf(maintenanceState.odometer.totalKm.toInt().toString())
            }
            var updateReminderToo by remember { mutableStateOf(true) }
            var notes by remember { mutableStateOf("") }
            var costText by remember { mutableStateOf("") }
            var flText by remember { mutableStateOf("32") }
            var frText by remember { mutableStateOf("32") }
            var rlText by remember { mutableStateOf("30") }
            var rrText by remember { mutableStateOf("30") }
            var savedConfirm by remember { mutableStateOf<String?>(null) }

            SettingChipGroup(
                label = "1. ¿Qué servicio o cambio realizaste?",
                options = MaintenanceType.entries.map { it to it.label },
                selected = selectedType,
                onSelect = {
                    selectedType = it
                    savedConfirm = null
                },
            )
            if (selectedType == MaintenanceType.CUSTOM) {
                SettingTextInputRow(
                    label = "Título del servicio",
                    value = customTitle,
                    placeholder = "Ej: Cambio de bujías / Correa",
                    onValueChange = { customTitle = it },
                )
            }

            SettingCardContainer(title = "2. Fecha y kilometraje del servicio") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    InlineDatePickerButton(
                        label = "Fecha (toca para abrir calendario)",
                        dateText = dateFmt.format(Date(eventEpochMs)),
                        onClick = {
                            onRequestDatePicker("Fecha del servicio", eventEpochMs) { picked ->
                                eventEpochMs = picked
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    InlineMiniField(
                        label = "Kilometraje en el cambio (km)",
                        value = eventKmText,
                        onValueChange = { eventKmText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallActionChip(
                        label = "Hoy",
                        onClick = { eventEpochMs = System.currentTimeMillis() },
                    )
                    SmallActionChip(
                        label = "Ayer",
                        onClick = { eventEpochMs = System.currentTimeMillis() - 86_400_000L },
                    )
                }
            }

            if (selectedType == MaintenanceType.TIRE_PRESSURE) {
                SettingCardContainer(title = "Presión de llantas (psi)") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InlineMiniField("Del. Izq", flText, { flText = it }, Modifier.weight(1f))
                        InlineMiniField("Del. Der", frText, { frText = it }, Modifier.weight(1f))
                        InlineMiniField("Tras. Izq", rlText, { rlText = it }, Modifier.weight(1f))
                        InlineMiniField("Tras. Der", rrText, { rrText = it }, Modifier.weight(1f))
                    }
                }
            }

            SettingToggleRow(
                label = "Actualizar también el recordatorio con esta fecha y km",
                checked = updateReminderToo,
                onToggle = { updateReminderToo = !updateReminderToo },
            )
            SettingTextInputRow(
                label = "Notas o taller (opcional)",
                value = notes,
                placeholder = "Ej: Aceite 0W-20 sintético + filtro OEM",
                onValueChange = { notes = it },
            )
            SettingTextInputRow(
                label = "Costo (opcional)",
                value = costText,
                placeholder = "Ej: 280000",
                onValueChange = { costText = it.filter { ch -> ch.isDigit() || ch == '.' } },
            )
            SettingActionButton(
                label = "Guardar ${customTitle.ifBlank { selectedType.label }}",
                onClick = {
                    val dateLabel = dateFmt.format(Date(eventEpochMs))
                    val enteredKm = eventKmText.toDoubleOrNull()?.coerceAtLeast(0.0)
                        ?: maintenanceState.odometer.totalKm
                    onAddEvent(
                        selectedType,
                        customTitle.ifBlank { selectedType.label },
                        enteredKm,
                        notes,
                        costText.toDoubleOrNull(),
                        if (selectedType == MaintenanceType.TIRE_PRESSURE) flText.toFloatOrNull() else null,
                        if (selectedType == MaintenanceType.TIRE_PRESSURE) frText.toFloatOrNull() else null,
                        if (selectedType == MaintenanceType.TIRE_PRESSURE) rlText.toFloatOrNull() else null,
                        if (selectedType == MaintenanceType.TIRE_PRESSURE) rrText.toFloatOrNull() else null,
                        eventEpochMs,
                        updateReminderToo,
                    )
                    savedConfirm = "Guardado: ${customTitle.ifBlank { selectedType.label }} (${enteredKm.toInt()} km · $dateLabel)"
                    customTitle = ""
                    notes = ""
                    costText = ""
                },
            )
            if (savedConfirm != null) {
                SettingInfoCard(title = "Registro guardado", body = savedConfirm!!)
            }
        }

        else -> {
            // TAB 3: Documentos (SOAT / Tecnomecánica) + Historial de registros
            SettingChipGroup(
                label = "Anticipación aviso SOAT / Tecnomecánica",
                options = listOf(30 to "30 días", 15 to "15 días", 7 to "7 días"),
                selected = settings.reminderAdvanceDays,
                onSelect = { days -> onUpdate { it.copy(reminderAdvanceDays = days) } },
            )

            SettingCardContainer(title = "SOAT y Técnico-mecánica (elige fecha de vencimiento)") {
                for (doc in maintenanceState.documents) {
                    val currentLabel = doc.expiryEpochMs?.let { dateFmt.format(Date(it)) } ?: "Sin fecha"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            BasicText(
                                text = doc.label,
                                style = ImprezaTypography.gaugeLabel.copy(
                                    color = colors.text,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                            BasicText(
                                text = "Vence: $currentLabel",
                                style = ImprezaTypography.gaugeUnit.copy(color = colors.textMuted),
                            )
                        }
                        SmallActionChip(
                            label = "Calendario",
                            onClick = {
                                onRequestDatePicker(
                                    "Vencimiento · ${doc.label}",
                                    doc.expiryEpochMs ?: System.currentTimeMillis(),
                                ) { pickedMs ->
                                    onUpdateDocumentExpiry(doc.docType, doc.label, pickedMs)
                                }
                            },
                        )
                        if (doc.expiryEpochMs != null) {
                            SmallActionChip(
                                label = "Limpiar",
                                onClick = {
                                    onUpdateDocumentExpiry(doc.docType, doc.label, null)
                                },
                            )
                        }
                    }
                }
            }

            SettingCardContainer(title = "Historial (${maintenanceState.events.size} registros)") {
                if (maintenanceState.events.isEmpty()) {
                    BasicText(
                        text = "Aún no hay eventos registrados.",
                        style = ImprezaTypography.gaugeLabel.copy(color = colors.textMuted),
                    )
                } else {
                    for (ev in maintenanceState.events.take(25)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.04f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                BasicText(
                                    text = "${ev.title} · ${dateFmt.format(Date(ev.dateEpochMs))}",
                                    style = ImprezaTypography.gaugeLabel.copy(
                                        color = colors.text,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                                val tireInfo = if (ev.tireFlPsi != null) {
                                    " · Llantas ${ev.tireFlPsi}/${ev.tireFrPsi}/${ev.tireRlPsi}/${ev.tireRrPsi} psi"
                                } else {
                                    ""
                                }
                                val costInfo = ev.cost?.let { " · \$${it.toInt()}" }.orEmpty()
                                BasicText(
                                    text = "${ev.odometerKm.toInt()} km$tireInfo$costInfo${if (ev.notes.isNotBlank()) " · ${ev.notes}" else ""}",
                                    style = ImprezaTypography.gaugeUnit.copy(color = colors.textMuted),
                                )
                            }
                            SmallActionChip(
                                label = "Borrar",
                                onClick = { onDeleteEvent(ev.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OdometersSection(
    settings: LauncherSettings,
    maintenanceState: MaintenanceUiState,
    onCalibrateOdometerKm: (Double) -> Unit,
    onResetTripA: () -> Unit,
    onResetTripB: () -> Unit,
) {
    val factor = if (settings.distanceUnit == DistanceUnit.MI) 0.621371 else 1.0
    val unitLabel = settings.distanceUnit.label
    val odo = maintenanceState.odometer

    SettingInfoCard(
        title = "Lectura actual (OBD + respaldo GPS)",
        body = String.format(
            Locale.US,
            "Total: %.1f %s\nTrip A: %.1f %s\nTrip B: %.1f %s",
            odo.totalKm * factor,
            unitLabel,
            odo.tripAKm * factor,
            unitLabel,
            odo.tripBKm * factor,
            unitLabel,
        ),
    )

    var calibrateText by remember(odo.totalKm, settings.distanceUnit) {
        mutableStateOf(String.format(Locale.US, "%.0f", odo.totalKm * factor))
    }
    SettingTextInputRow(
        label = "Calibrar odómetro total ($unitLabel)",
        value = calibrateText,
        placeholder = "Ej: 112500",
        onValueChange = { raw -> calibrateText = raw.filter { it.isDigit() || it == '.' } },
    )
    SettingActionButton(
        label = "Aplicar calibración de odómetro total",
        onClick = {
            val entered = calibrateText.toDoubleOrNull() ?: return@SettingActionButton
            val km = if (settings.distanceUnit == DistanceUnit.MI) entered / 0.621371 else entered
            onCalibrateOdometerKm(km)
        },
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            SettingActionButton(
                label = "Reiniciar Trip A",
                onClick = onResetTripA,
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            SettingActionButton(
                label = "Reiniciar Trip B",
                onClick = onResetTripB,
            )
        }
    }
}

@Composable
private fun SmallActionChip(
    label: String,
    onClick: () -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(colors.accent.copy(alpha = 0.18f), shape)
            .border(0.75.dp, colors.accent.copy(alpha = 0.6f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = ImprezaTypography.gaugeUnit.copy(
                color = colors.accent,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }
}

@Composable
private fun InlineDatePickerButton(
    label: String,
    dateText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImprezaThemeTokens.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicText(
            text = label,
            style = ImprezaTypography.gaugeUnit.copy(color = colors.textMuted),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(colors.accent.copy(alpha = 0.16f))
                .border(0.75.dp, colors.accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = dateText,
                style = ImprezaTypography.gaugeLabel.copy(
                    color = colors.text,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
            BasicText(
                text = "Calendario",
                style = ImprezaTypography.gaugeUnit.copy(
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

@Composable
private fun InlineMiniField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowDateChars: Boolean = false,
) {
    val colors = ImprezaThemeTokens.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicText(
            text = label,
            style = ImprezaTypography.gaugeUnit.copy(color = colors.textMuted),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x66040B18))
                .border(0.75.dp, colors.glassBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = { raw ->
                    val filtered = if (allowDateChars) {
                        raw.filter { it.isDigit() || it == '-' }.take(10)
                    } else {
                        raw.filter { it.isDigit() || it == '.' }.take(8)
                    }
                    onValueChange(filtered)
                },
                singleLine = true,
                cursorBrush = SolidColor(colors.accent),
                textStyle = ImprezaTypography.gaugeLabel.copy(color = colors.text),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PicoYPlacaSection(
    settings: LauncherSettings,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    var showFullMatrix by remember { mutableStateOf(false) }
    val plateDigit = PicoYPlaca.lastDigit(settings.plate)
    val summary = PicoYPlaca.statusSummary(settings)

    SettingToggleRow(
        label = "Activar aviso de pico y placa",
        checked = settings.picoYPlacaEnabled,
        onToggle = { onUpdate { it.copy(picoYPlacaEnabled = !it.picoYPlacaEnabled) } },
    )
    SettingInfoCard(
        title = "Estado y diagnóstico",
        body = summary,
    )
    SettingTextInputRow(
        label = if (plateDigit != null) {
            "Placa del vehículo (dígito final detectado: $plateDigit)"
        } else {
            "Placa del vehículo (ej: ABC123)"
        },
        value = settings.plate,
        placeholder = "Ej: ABC123",
        onValueChange = { raw ->
            onUpdate {
                it.copy(
                    plate = raw.uppercase(Locale.US).filter { ch -> ch.isLetterOrDigit() }.take(10),
                )
            }
        },
    )
    SettingChipGroup(
        label = "Modalidad de pico y placa",
        options = PicoYPlacaMode.entries.map { it to it.label },
        selected = settings.picoYPlacaMode,
        onSelect = { mode -> onUpdate { it.copy(picoYPlacaMode = mode) } },
    )

    if (settings.picoYPlacaMode == PicoYPlacaMode.EVEN_ODD_DAY) {
        SettingInfoCard(
            title = "Regla Par / Impar activa",
            body = "• Días pares del mes: restringe placas terminadas en 6, 7, 8, 9 y 0.\n" +
                "• Días impares del mes: restringe placas terminadas en 1, 2, 3, 4 y 5.",
        )
    } else {
        SettingCardContainer(
            title = if (plateDigit != null) {
                "¿Qué días tiene restricción tu dígito $plateDigit?"
            } else {
                "Ingresa tu placa arriba para seleccionar tus días con 1 toque"
            },
        ) {
            if (plateDigit != null) {
                val activeDays = PicoYPlaca.daysForDigit(settings, plateDigit)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for ((dayConst, label) in PicoYPlaca.orderedDays) {
                        val active = dayConst in activeDays
                        val shape = RoundedCornerShape(10.dp)
                        Box(
                            modifier = Modifier
                                .clip(shape)
                                .background(
                                    if (active) colors.warn.copy(alpha = 0.28f)
                                    else Color.White.copy(alpha = 0.06f),
                                    shape,
                                )
                                .border(
                                    width = if (active) 1.25.dp else 0.75.dp,
                                    color = if (active) colors.warn else colors.glassBorder,
                                    shape = shape,
                                )
                                .clickable {
                                    onUpdate { cur ->
                                        val nextMap = cur.picoYPlacaDigitsByDay.toMutableMap()
                                        val prevRaw = nextMap[dayConst].orEmpty()
                                        nextMap[dayConst] = PicoYPlaca.toggleDigit(prevRaw, plateDigit)
                                        cur.copy(picoYPlacaDigitsByDay = nextMap)
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = label,
                                style = ImprezaTypography.gaugeLabel.copy(
                                    color = if (active) colors.warn else colors.text,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallActionChip(
                    label = "Cargar tabla típica (1-2..9-0)",
                    onClick = {
                        onUpdate { cur ->
                            cur.copy(picoYPlacaDigitsByDay = PicoYPlaca.caliDefaultPreset)
                        }
                    },
                )
                SmallActionChip(
                    label = "Limpiar días",
                    onClick = {
                        onUpdate { cur ->
                            cur.copy(
                                picoYPlacaDigitsByDay = PicoYPlaca.orderedDays.associate { it.first to "" },
                            )
                        }
                    },
                )
            }
        }
    }

    SettingTextInputRow(
        label = "Ciudad y horario (etiqueta informativa opcional)",
        value = listOf(settings.picoYPlacaCity, settings.picoYPlacaSchedule)
            .filter { it.isNotBlank() }
            .joinToString(" · "),
        placeholder = "Ej: Cali · 06:00–20:00",
        onValueChange = { raw ->
            val parts = raw.split("·", limit = 2)
            onUpdate {
                it.copy(
                    picoYPlacaCity = parts.getOrNull(0)?.trim().orEmpty(),
                    picoYPlacaSchedule = parts.getOrNull(1)?.trim().orEmpty(),
                )
            }
        },
    )

    if (settings.picoYPlacaMode == PicoYPlacaMode.WEEKLY_DIGITS) {
        SettingActionButton(
            label = if (showFullMatrix) "Ocultar tabla completa de dígitos (0–9)" else "Editar tabla completa de dígitos por día (avanzado)",
            onClick = { showFullMatrix = !showFullMatrix },
        )
        if (showFullMatrix) {
            SettingCardContainer(title = "Dígitos finales restringidos por día") {
                PicoYPlaca.orderedDays.forEach { (dayConst, label) ->
                    val raw = settings.picoYPlacaDigitsByDay[dayConst].orEmpty()
                    val activeDigits = PicoYPlaca.parseDigits(raw)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BasicText(
                            text = "$label${if (activeDigits.isNotEmpty()) " (${activeDigits.sorted().joinToString(",")})" else ""}",
                            style = ImprezaTypography.gaugeLabel.copy(color = colors.textSoft),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (d in '0'..'9') {
                                val active = d in activeDigits
                                val chipShape = RoundedCornerShape(8.dp)
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(chipShape)
                                        .background(
                                            if (active) colors.warn.copy(alpha = 0.28f)
                                            else Color.White.copy(alpha = 0.06f),
                                            chipShape,
                                        )
                                        .border(
                                            width = if (active) 1.dp else 0.75.dp,
                                            color = if (active) colors.warn else colors.glassBorder,
                                            shape = chipShape,
                                        )
                                        .clickable {
                                            val updatedDigits = PicoYPlaca.toggleDigit(raw, d)
                                            onUpdate { cur ->
                                                val nextMap = cur.picoYPlacaDigitsByDay.toMutableMap()
                                                nextMap[dayConst] = updatedDigits
                                                cur.copy(picoYPlacaDigitsByDay = nextMap)
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    BasicText(
                                        text = d.toString(),
                                        style = ImprezaTypography.gaugeLabel.copy(
                                            color = if (active) colors.warn else colors.text,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionsZlinkSection(
    settings: LauncherSettings,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    SettingChipGroup(
        label = "Estrategia Wi-Fi / Bluetooth",
        options = ConnectivityStrategy.entries.map { it to it.label },
        selected = settings.connectivityStrategy,
        onSelect = { st -> onUpdate { it.copy(connectivityStrategy = st) } },
    )
    SettingChipGroup(
        label = "Estrategia para evitar inicio automático",
        options = ZlinkBlockStrategy.entries.map { it to it.label },
        selected = settings.zlinkBlockStrategy,
        onSelect = { strategy ->
            onUpdate {
                it.copy(
                    zlinkBlockStrategy = strategy,
                    zlinkAutoStartProtectionEnabled =
                        it.zlinkAutoStartProtectionEnabled && strategy != ZlinkBlockStrategy.NONE,
                )
            }
        },
    )
    SettingToggleRow(
        label = "Evitar inicio automático de Zlink / Android Auto",
        checked = settings.zlinkAutoStartProtectionEnabled,
        onToggle = {
            onUpdate {
                val enabled = !it.zlinkAutoStartProtectionEnabled
                it.copy(
                    zlinkAutoStartProtectionEnabled = enabled,
                    zlinkBlockStrategy = if (enabled && it.zlinkBlockStrategy == ZlinkBlockStrategy.NONE) {
                        ZlinkBlockStrategy.DENY_OVERLAY
                    } else {
                        it.zlinkBlockStrategy
                    },
                )
            }
        },
    )
    SettingStepperRow(
        label = "Puerto ADB local",
        valueText = settings.adbLocalPort.toString(),
        onDecrease = {
            onUpdate {
                it.copy(adbLocalPort = if (it.adbLocalPort == 9876) 5555 else 9876)
            }
        },
        onIncrease = {
            onUpdate {
                it.copy(adbLocalPort = if (it.adbLocalPort == 5555) 9876 else 5555)
            }
        },
    )
    SettingInfoCard(
        title = "Nota de seguridad",
        body = "La protección queda desactivada por defecto. El bloqueo SYSTEM_ALERT_WINDOW se revierte al apagarla; detener Zlink no deshabilita su paquete. La estrategia requiere autorización ADB local cuando se indica.",
    )
}

@Composable
private fun WindowsSection(
    settings: LauncherSettings,
    installedApps: List<InstalledAppInfo>,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    SettingChipGroup(
        label = "Estrategia de ventanas freeform",
        options = WindowStrategy.entries.map { it to it.label },
        selected = settings.windowStrategy,
        onSelect = { st -> onUpdate { it.copy(windowStrategy = st) } },
    )
    SettingToggleRow(
        label = "Abrir Maps automáticamente en Base al encender",
        checked = settings.autoOpenMapsInBase,
        onToggle = { onUpdate { it.copy(autoOpenMapsInBase = !it.autoOpenMapsInBase) } },
    )
    SettingToggleRow(
        label = "Mostrar Maps automáticamente al presionar Home",
        checked = settings.autoBringMapsOnHome,
        onToggle = { onUpdate { it.copy(autoBringMapsOnHome = !it.autoBringMapsOnHome) } },
    )
    SettingToggleRow(
        label = "Evitar mini-ventana PiP de Maps al cambiar de pantalla",
        checked = settings.blockMapsPipInWindows,
        onToggle = { onUpdate { it.copy(blockMapsPipInWindows = !it.blockMapsPipInWindows) } },
    )
    SettingStepperRow(
        label = "Desfase borde superior (px)",
        valueText = "${settings.windowOffsetTopPx} px",
        onDecrease = { onUpdate { it.copy(windowOffsetTopPx = it.windowOffsetTopPx - 2) } },
        onIncrease = { onUpdate { it.copy(windowOffsetTopPx = it.windowOffsetTopPx + 2) } },
    )
    SettingStepperRow(
        label = "Desfase borde izquierdo (px)",
        valueText = "${settings.windowOffsetLeftPx} px",
        onDecrease = { onUpdate { it.copy(windowOffsetLeftPx = it.windowOffsetLeftPx - 2) } },
        onIncrease = { onUpdate { it.copy(windowOffsetLeftPx = it.windowOffsetLeftPx + 2) } },
    )
    SettingStepperRow(
        label = "Desfase borde derecho (px)",
        valueText = "${settings.windowOffsetRightPx} px",
        onDecrease = { onUpdate { it.copy(windowOffsetRightPx = it.windowOffsetRightPx - 2) } },
        onIncrease = { onUpdate { it.copy(windowOffsetRightPx = it.windowOffsetRightPx + 2) } },
    )
    SettingStepperRow(
        label = "Desfase borde inferior (px)",
        valueText = "${settings.windowOffsetBottomPx} px",
        onDecrease = { onUpdate { it.copy(windowOffsetBottomPx = it.windowOffsetBottomPx - 2) } },
        onIncrease = { onUpdate { it.copy(windowOffsetBottomPx = it.windowOffsetBottomPx + 2) } },
    )
    SettingInfoCard(
        title = "Laboratorio de ventanas",
        body = "Al cambiar de modo el launcher solicita el tamaño exacto de cada recuadro. En Android 10, para redimensionar y relanzar automáticamente apps que ya estaban abiertas (como Maps al pasar de Base a Multimedia), habilita ADB local (puerto 9876/5555) en Diagnóstico. Abrir Maps desde Apps siempre lo lanza en pantalla completa.",
    )
    SettingCardContainer(title = "Política por app (Ventana principal / Pantalla completa)") {
        if (installedApps.isEmpty()) {
            BasicText(
                text = "Cargando aplicaciones instaladas…",
                style = ImprezaTypography.gaugeLabel.copy(color = colors.textMuted),
            )
        } else {
            for (app in installedApps.take(30)) {
                val isFullscreen = app.packageName in settings.fullscreenPackages
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .clickable {
                            onUpdate { cur ->
                                val next = if (isFullscreen) {
                                    cur.fullscreenPackages - app.packageName
                                } else {
                                    cur.fullscreenPackages + app.packageName
                                }
                                cur.copy(fullscreenPackages = next)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = app.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = ImprezaTypography.gaugeLabel.copy(color = colors.text),
                        modifier = Modifier.weight(1f),
                    )
                    SmallActionChip(
                        label = if (isFullscreen) "Pantalla completa" else "Ventana",
                        onClick = {
                            onUpdate { cur ->
                                val next = if (isFullscreen) {
                                    cur.fullscreenPackages - app.packageName
                                } else {
                                    cur.fullscreenPackages + app.packageName
                                }
                                cur.copy(fullscreenPackages = next)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MusicSection(
    settings: LauncherSettings,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onTestAutoPlayMusic: () -> Unit,
) {
    SettingToggleRow(
        label = "Reproducir YouTube Music automáticamente al encender",
        checked = settings.autoPlayMusicOnStart,
        onToggle = { onUpdate { it.copy(autoPlayMusicOnStart = !it.autoPlayMusicOnStart) } },
    )
    SettingToggleRow(
        label = "Si el segundo plano no responde, abrir YT Music brevemente",
        checked = settings.autoPlayAllowForegroundFallback,
        onToggle = {
            onUpdate { it.copy(autoPlayAllowForegroundFallback = !it.autoPlayAllowForegroundFallback) }
        },
    )
    SettingActionButton(
        label = "Probar reproducción automática ahora",
        onClick = onTestAutoPlayMusic,
    )
    SettingChipGroup(
        label = "Fuente por defecto",
        options = MediaSourceId.entries.map { it to it.label },
        selected = settings.defaultMediaSource,
        onSelect = { src -> onUpdate { it.copy(defaultMediaSource = src) } },
    )
    SettingTextInputRow(
        label = "Paquete de Xuper (configurable)",
        value = settings.xuperPackageName,
        placeholder = "com.netxxus.vip",
        onValueChange = { pkg -> onUpdate { it.copy(xuperPackageName = pkg.trim()) } },
    )
}

@Composable
private fun BackupSection(
    statusMessage: String?,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
) {
    SettingInfoCard(
        title = "Respaldo JSON en Descargas",
        body = statusMessage ?: "Exporta o restaura toda tu configuración, odómetros, registros, recordatorios y documentos en un archivo JSON en la carpeta Descargas.",
    )
    SettingActionButton(
        label = "Exportar respaldo completo a Descargas",
        onClick = onExportBackup,
    )
    SettingActionButton(
        label = "Importar respaldo más reciente de Descargas",
        onClick = onImportBackup,
    )
}

@Composable
private fun DiagnosticsSection(
    settings: LauncherSettings,
    onReopenOnboarding: () -> Unit,
    windowLabState: WindowLabState,
    onTestLocalAdb: () -> Unit,
    onDiscoverAdbPort: () -> Unit,
    onRefreshWindowTasks: () -> Unit,
    onSelectWindowTask: (Int) -> Unit,
    onResizeSelectedWindowTask: (ScreenMode) -> Unit,
    onRestoreMapsPip: () -> Unit,
    recentLogLines: List<String>,
    onExportLogs: () -> Unit,
    onClearLogs: () -> Unit,
) {
    val context = LocalContext.current
    val dm = context.resources.displayMetrics
    val usbDebugOn = remember(windowLabState.message, windowLabState.adbConnected) {
        runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)
    }
    SettingInfoCard(
        title = "Información del launcher",
        body = "ImprezaLauncher v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})\n" +
            "Paquete: ${BuildConfig.APPLICATION_ID}\n" +
            "Android API: ${Build.VERSION.SDK_INT} (${Build.MODEL})\n" +
            "Pantalla: ${dm.widthPixels}×${dm.heightPixels} px · density=${dm.density}\n" +
            "Depuración USB (Android): ${if (usbDebugOn) "Activa" else "Desactivada"} · Puerto ADB: 127.0.0.1:${settings.adbLocalPort}",
    )
    SettingInfoCard(
        title = "Laboratorio de ventanas · ADB local",
        body = "${windowLabState.message}\n" +
            "La primera conexión puede mostrar el diálogo de autorización ADB; acepta y marca «Permitir siempre».",
    )
    SettingActionButton(
        label = if (windowLabState.isBusy) "ADB local: operación en curso…" else "Probar conexión ADB local",
        onClick = onTestLocalAdb,
    )
    SettingActionButton(
        label = "Detectar puerto ADB automáticamente (escaneo)",
        onClick = onDiscoverAdbPort,
    )
    SettingActionButton(
        label = "Abrir Opciones de desarrollador (Depuración USB / Wi-Fi)",
        onClick = { safeStartActivity(context, Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) },
    )
    SettingActionButton(
        label = "Consultar tareas Android",
        onClick = onRefreshWindowTasks,
    )
    if (windowLabState.tasks.isEmpty()) {
        SettingInfoCard(
            title = "Tareas detectadas",
            body = "Todavía no hay tareas consultadas. Conecta ADB y actualiza la lista.",
        )
    } else {
        windowLabState.tasks.forEach { task ->
            val selected = task.taskId == windowLabState.selectedTaskId
            SettingActionButton(
                label = "${if (selected) "Seleccionada · " else "Seleccionar · "}" +
                    "${task.packageName.ifBlank { "Paquete no detectado" }} · Task ${task.taskId}",
                onClick = { onSelectWindowTask(task.taskId) },
            )
        }
    }
    SettingActionButton(
        label = "Redimensionar tarea seleccionada · Base",
        onClick = { onResizeSelectedWindowTask(ScreenMode.BASE) },
    )
    SettingActionButton(
        label = "Redimensionar tarea seleccionada · Multimedia + Maps",
        onClick = { onResizeSelectedWindowTask(ScreenMode.MULTIMEDIA) },
    )
    SettingActionButton(
        label = "Restaurar mini-ventana PiP normal en Google Maps",
        onClick = onRestoreMapsPip,
    )
    SettingActionButton(
        label = "Abrir ajustes de notificaciones (para reproductor)",
        onClick = { safeStartActivity(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
    )
    SettingActionButton(
        label = "Abrir ajustes de ubicación",
        onClick = { safeStartActivity(context, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) },
    )
    SettingActionButton(
        label = "Ignorar optimización de batería",
        onClick = {
            safeStartActivity(
                context,
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            )
        },
    )
    SettingActionButton(
        label = "Configuración de esta app",
        onClick = {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            )
            safeStartActivity(context, intent)
        },
    )
    SettingActionButton(
        label = "Volver a mostrar asistente de primer arranque",
        onClick = onReopenOnboarding,
    )
    SettingActionButton(
        label = "Exportar archivo .log a Descargas (para reportar fallos)",
        onClick = onExportLogs,
    )
    SettingInfoCard(
        title = "Registro de eventos (máx. 2 MB)",
        body = if (recentLogLines.isEmpty()) {
            "Sin eventos registrados todavía."
        } else {
            recentLogLines.takeLast(18).joinToString("\n")
        },
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            SettingActionButton(
                label = "Copiar registro",
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("ImprezaLauncher Logs", recentLogLines.joinToString("\n")))
                },
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            SettingActionButton(
                label = "Limpiar registro",
                onClick = onClearLogs,
            )
        }
    }
}

private fun safeStartActivity(context: Context, intent: Intent) {
    try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: Exception) {
        // Ignorar si el firmware bloquea o no tiene esa pantalla.
    }
}

@Composable
private fun SettingCardContainer(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f), shape)
            .border(0.75.dp, colors.glassBorder, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BasicText(
            text = title,
            style = ImprezaTypography.settingsItem.copy(
                fontSize = 14.sp,
                color = colors.text,
                fontWeight = FontWeight.SemiBold,
            ),
        )
        content()
    }
}

@Composable
private fun SettingInfoCard(title: String, body: String) {
    val colors = ImprezaThemeTokens.colors
    SettingCardContainer(title = title) {
        BasicText(
            text = body,
            style = ImprezaTypography.gaugeLabel.copy(
                fontSize = 12.sp,
                color = colors.textMuted,
                lineHeight = 17.sp,
            ),
        )
    }
}

@Composable
private fun SettingTextInputRow(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    SettingCardContainer(title = label) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x66040B18))
                .border(0.75.dp, colors.glassBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                BasicText(
                    text = placeholder,
                    style = ImprezaTypography.trackArtist.copy(color = colors.textMuted.copy(alpha = 0.6f)),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                cursorBrush = SolidColor(colors.accent),
                textStyle = ImprezaTypography.trackArtist.copy(color = colors.text),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f), shape)
            .border(
                width = if (checked) 1.dp else 0.75.dp,
                color = if (checked) colors.accent.copy(alpha = 0.55f) else colors.glassBorder,
                shape = shape,
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = label,
            style = ImprezaTypography.settingsItem.copy(fontSize = 14.sp, color = colors.text),
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .width(50.dp)
                .height(28.dp)
                .clip(CircleShape)
                .background(if (checked) colors.accent else colors.gaugeTrack)
                .padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

@Composable
private fun SettingActionRow(
    label: String,
    onClick: () -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f), shape)
            .border(0.75.dp, colors.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(
            text = label,
            style = ImprezaTypography.settingsItem.copy(fontSize = 14.sp, color = colors.accent),
        )
    }
}

@Composable
private fun SettingStepperRow(
    label: String,
    valueText: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f), shape)
            .border(0.75.dp, colors.glassBorder, shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = label,
            style = ImprezaTypography.settingsItem.copy(fontSize = 14.sp, color = colors.text),
            modifier = Modifier.weight(1f),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StepperButton("−", onDecrease)
            BasicText(
                text = valueText,
                style = ImprezaTypography.mediaTime.copy(
                    fontSize = 13.sp,
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
            StepperButton("+", onIncrease)
        }
    }
}

@Composable
private fun StepperButton(symbol: String, onClick: () -> Unit) {
    val colors = ImprezaThemeTokens.colors
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.09f), shape)
            .border(0.75.dp, colors.glassBorder, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = symbol,
            style = ImprezaTypography.greeting.copy(color = colors.text),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> SettingChipGroup(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    SettingCardContainer(title = label) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for ((value, title) in options) {
                val active = value == selected
                val chipShape = RoundedCornerShape(10.dp)
                Box(
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .clip(chipShape)
                        .background(
                            if (active) colors.accent.copy(alpha = 0.24f)
                            else Color.White.copy(alpha = 0.06f),
                            chipShape,
                        )
                        .border(
                            width = if (active) 1.dp else 0.75.dp,
                            color = if (active) colors.accent else colors.glassBorder,
                            shape = chipShape,
                        )
                        .clickable { onSelect(value) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = title,
                        style = ImprezaTypography.gaugeLabel.copy(
                            fontSize = 12.sp,
                            color = if (active) colors.accent else colors.text,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingActionButton(
    label: String,
    onClick: () -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(colors.accent.copy(alpha = 0.16f), shape)
            .border(0.75.dp, colors.accent.copy(alpha = 0.55f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(
            text = label,
            style = ImprezaTypography.settingsItem.copy(
                fontSize = 14.sp,
                color = colors.text,
            ),
        )
    }
}
