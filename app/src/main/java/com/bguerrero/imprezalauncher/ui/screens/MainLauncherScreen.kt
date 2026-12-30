package com.bguerrero.imprezalauncher.ui.screens

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bguerrero.imprezalauncher.ImprezaApp
import com.bguerrero.imprezalauncher.R
import com.bguerrero.imprezalauncher.apps.AppCatalogRepository
import com.bguerrero.imprezalauncher.connectivity.ConnectivityRepository
import com.bguerrero.imprezalauncher.core.ShortcutItem
import com.bguerrero.imprezalauncher.core.DayNightSchedule
import com.bguerrero.imprezalauncher.core.AlertSeverity
import com.bguerrero.imprezalauncher.core.CarAlertState
import com.bguerrero.imprezalauncher.core.GaugeMetricState
import com.bguerrero.imprezalauncher.core.M1SampleData
import com.bguerrero.imprezalauncher.core.MediaSourceId
import com.bguerrero.imprezalauncher.core.PicoYPlaca
import com.bguerrero.imprezalauncher.core.ScreenMode
import com.bguerrero.imprezalauncher.core.CarZone
import com.bguerrero.imprezalauncher.core.RollingLogger
import com.bguerrero.imprezalauncher.data.BackupManager
import com.bguerrero.imprezalauncher.data.LauncherPreferencesRepository
import com.bguerrero.imprezalauncher.data.LauncherSettings
import com.bguerrero.imprezalauncher.data.MapApp
import com.bguerrero.imprezalauncher.data.ZlinkBlockStrategy
import com.bguerrero.imprezalauncher.maintenance.MaintenanceRepository
import com.bguerrero.imprezalauncher.media.MediaRepository
import com.bguerrero.imprezalauncher.obd.ObdCatalog
import com.bguerrero.imprezalauncher.obd.ObdRepository
import com.bguerrero.imprezalauncher.obd.ObdSnapshot
import com.bguerrero.imprezalauncher.ui.components.AppDrawerOverlay
import com.bguerrero.imprezalauncher.ui.components.GlassPanel
import com.bguerrero.imprezalauncher.ui.components.GaugePickerOverlay
import com.bguerrero.imprezalauncher.ui.components.ConnectionsMiniPanel
import com.bguerrero.imprezalauncher.ui.components.LeftRail
import com.bguerrero.imprezalauncher.ui.components.MediaPlayerPanel
import com.bguerrero.imprezalauncher.ui.components.ShortcutPickerOverlay
import com.bguerrero.imprezalauncher.ui.components.StarfieldBackground
import com.bguerrero.imprezalauncher.ui.components.TopVehiclePanel
import com.bguerrero.imprezalauncher.ui.components.ZlinkProtectionDialog
import com.bguerrero.imprezalauncher.ui.icons.LauncherIcons
import com.bguerrero.imprezalauncher.ui.theme.ImprezaDimens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaTheme
import com.bguerrero.imprezalauncher.ui.theme.ImprezaThemeTokens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaTypography
import com.bguerrero.imprezalauncher.windows.WindowController
import com.bguerrero.imprezalauncher.windows.WindowSlot
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Pantalla principal con un único árbol de composición para los tres modos (§5 y §14).
 * Hitos M3–M6: conectado a medios, OBD, ventanas y conectividad.
 */
@Composable
fun MainLauncherScreen(
    preferencesRepository: LauncherPreferencesRepository,
    mediaRepository: MediaRepository,
    obdRepository: ObdRepository,
    windowController: WindowController,
    connectivityRepository: ConnectivityRepository,
    maintenanceRepository: MaintenanceRepository,
    appCatalogRepository: AppCatalogRepository,
    backupManager: BackupManager,
    logger: RollingLogger,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val imprezaApp = context.applicationContext as? ImprezaApp
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val loadedSettings by preferencesRepository.settings.collectAsStateWithLifecycle(
        initialValue = null,
    )
    val isSettingsLoaded = loadedSettings != null
    val settings = loadedSettings ?: LauncherSettings()
    val homeIntentCount by (imprezaApp?.homeIntentCounter?.collectAsStateWithLifecycle()
        ?: remember { mutableLongStateOf(0L) })
    val screenWakeCount by (imprezaApp?.screenWakeCounter?.collectAsStateWithLifecycle()
        ?: remember { mutableLongStateOf(0L) })
    val mediaState by mediaRepository.state.collectAsStateWithLifecycle()
    val obdSnapshot by obdRepository.snapshot.collectAsStateWithLifecycle()
    val windowLabState by windowController.labState.collectAsStateWithLifecycle()
    val connectivityState by connectivityRepository.state.collectAsStateWithLifecycle()
    val maintenanceState by maintenanceRepository.state.collectAsStateWithLifecycle()
    val installedApps by appCatalogRepository.apps.collectAsStateWithLifecycle()
    val pairedObdDevices = remember(obdRepository) { mutableStateOf(obdRepository.getPairedDevices()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeGeneration by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeGeneration++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Pulso de reloj ligero (cada 60 s) para saludo, fecha y modo día/noche automático
    var clockMinuteTick by remember { mutableLongStateOf(System.currentTimeMillis() / 60_000L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            clockMinuteTick = System.currentTimeMillis() / 60_000L
        }
    }

    var currentMode by remember { mutableStateOf(ScreenMode.BASE) }
    var modeChangeCounter by remember { mutableIntStateOf(0) }
    var isSettingsOpen by remember { mutableStateOf(false) }
    var isAppDrawerOpen by remember { mutableStateOf(false) }
    var shortcutPickerSlot by remember { mutableStateOf<Int?>(null) }
    var settingsInitialSection by remember { mutableStateOf<String?>(null) }
    var forceOnboarding by remember { mutableStateOf(false) }
    var showDemoAlert by remember { mutableStateOf(false) }
    var gaugePickerIndex by remember { mutableStateOf<Int?>(null) }
    var showModeMenu by remember { mutableStateOf(false) }
    var showConnectionsPanel by remember { mutableStateOf(false) }
    var showConnectionsMenu by remember { mutableStateOf(false) }
    var showRadioMenu by remember { mutableStateOf(false) }
    var showSystemSettingsMenu by remember { mutableStateOf(false) }
    var showZlinkProtectionDialog by remember { mutableStateOf(false) }
    var initialStartupHandled by remember { mutableStateOf(false) }
    var lastHomeRestoreMs by remember { mutableLongStateOf(0L) }
    var lastHandledWakeCount by remember { mutableLongStateOf(0L) }
    var backupStatusMessage by remember { mutableStateOf<String?>(null) }
    var availableBackupName by remember { mutableStateOf<String?>(null) }
    var autoRestoreAttempted by remember { mutableStateOf(false) }
    var pendingStorageAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var recentLogLines by remember { mutableStateOf(emptyList<String>()) }
    var statusToast by remember { mutableStateOf<String?>(null) }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            connectivityRepository.refresh()
        } else {
            statusToast = "Permite ubicación para mostrar el nombre de la red Wi-Fi"
        }
    }
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingStorageAction
        pendingStorageAction = null
        if (granted) {
            action?.invoke()
        } else {
            statusToast = "Permite almacenamiento en Descargas para respaldo y archivo .log"
        }
    }
    val runWithStoragePermission: (() -> Unit) -> Unit = { action ->
        val hasPerm = context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            action()
        } else {
            pendingStorageAction = action
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    // Sincronizar ajustes persistentes con los repositorios de medios y OBD.
    LaunchedEffect(settings.defaultMediaSource, settings.xuperPackageName) {
        mediaRepository.updatePreferences(settings.defaultMediaSource, settings.xuperPackageName)
    }
    LaunchedEffect(settings) {
        obdRepository.applySettings(settings)
    }
    LaunchedEffect(
        isSettingsLoaded,
        settings.zlinkAutoStartProtectionEnabled,
        settings.zlinkBlockStrategy,
        settings.adbLocalPort,
    ) {
        if (isSettingsLoaded) {
            val result = connectivityRepository.applyZlinkSettings(
                enabled = settings.zlinkAutoStartProtectionEnabled,
                strategy = settings.zlinkBlockStrategy,
                port = settings.adbLocalPort,
            )
            if (!result.success) statusToast = result.message
        }
    }
    LaunchedEffect(connectivityState.zlinkMessageId) {
        if (connectivityState.zlinkMessageId > 0) {
            statusToast = connectivityState.zlinkMessage
        }
    }
    LaunchedEffect(showDemoAlert) {
        obdRepository.setSimulateDemoAlert(showDemoAlert)
    }
    LaunchedEffect(settings.reminderAdvanceDays) {
        maintenanceRepository.setReminderAdvanceDays(settings.reminderAdvanceDays)
    }
    LaunchedEffect(obdSnapshot.lastUpdateMs) {
        if (obdSnapshot.isConnected) {
            maintenanceRepository.onTelemetrySample(
                obdSpeedKmh = obdSnapshot.values["speed"],
                obdRpm = obdSnapshot.values["rpm"],
                obdConnected = true,
            )
        }
    }
    // Respaldo GPS cuando el OBD no está conectado
    LaunchedEffect(obdSnapshot.isConnected) {
        if (!obdSnapshot.isConnected) {
            while (true) {
                delay(2_000L)
                maintenanceRepository.onTelemetrySample(
                    obdSpeedKmh = null,
                    obdRpm = null,
                    obdConnected = false,
                )
            }
        }
    }

    val isDayMode = remember(settings.dayNightMode, settings.dayStartMinutes, settings.nightStartMinutes, settings.latitude, settings.longitude, clockMinuteTick) {
        DayNightSchedule.isDayNow(settings)
    }
    val hasPicoYPlacaToday = remember(settings.picoYPlacaEnabled, settings.plate, settings.picoYPlacaDigitsByDay, clockMinuteTick) {
        PicoYPlaca.hasPicoYPlacaToday(settings)
    }
    val isObdConnected = obdSnapshot.isConnected
    val activeAlert = obdSnapshot.activeAlert
    val railAlert = activeAlert ?: maintenanceState.activeAlerts.firstOrNull()?.let { chip ->
        CarAlertState(
            id = chip.id,
            shortBadge = if (chip.label.contains("SOAT", ignoreCase = true)) "SOAT" else "Mant.",
            pillText = chip.label,
            severity = chip.severity,
            zone = CarZone.HOOD,
        )
    }
    val gauges = remember(settings.dialVariableIds, settings.tempUnit, settings.distanceUnit, settings.pressureUnit, obdSnapshot.values, obdSnapshot.activeAlert) {
        createGaugeStates(settings, obdSnapshot)
    }

    val shortcuts = remember(settings.shortcutPackages, installedApps) {
        val byPkg = installedApps.associateBy { it.packageName }
        val fallbackByPkg = M1SampleData.defaultShortcuts.associateBy { it.packageName }
        settings.shortcutPackages.mapIndexed { idx, pkg ->
            val installed = byPkg[pkg]
            val fallback = fallbackByPkg[pkg]
            ShortcutItem(
                id = "slot_$idx",
                label = installed?.label ?: fallback?.label ?: pkg.substringAfterLast('.'),
                packageName = pkg,
                badgeColorHex = fallback?.badgeColorHex ?: 0xFF2B4C7E,
                glyph = (installed?.label ?: pkg.substringAfterLast('.')).take(1).uppercase(),
                icon = installed?.icon,
            )
        }
    }

    val updateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit = { transform ->
        scope.launch { preferencesRepository.update(transform) }
    }
    val triggerApplyMode: (ScreenMode) -> Unit = { targetMode ->
        scope.launch {
            if (targetMode == ScreenMode.BASE) {
                // Ocultar primero ventanas de Multimedia (p.ej. YT Music ancho) detrás del launcher antes de abrir Maps Base
                bringLauncherAboveFloatingWindows(context, imprezaApp)
                delay(180L)
            }
            val result = windowController.applyMode(
                mode = targetMode,
                settings = settings,
                mapPackage = settings.defaultMapApp.packageName,
                mediaPackage = mediaRepository.packageForSource(mediaState.source),
                launchMediaApp = { bounds ->
                    mediaRepository.launchSourceApp(mediaState.source, bounds)
                },
            )
            if (!result.success) statusToast = result.message
        }
    }
    val focusSingleSlot: (ScreenMode, WindowSlot) -> Unit = { mode, slot ->
        scope.launch {
            val result = windowController.focusSlot(
                mode = mode,
                slot = slot,
                settings = settings,
                mapPackage = settings.defaultMapApp.packageName,
                mediaPackage = mediaRepository.packageForSource(mediaState.source),
                launchMediaApp = { bounds ->
                    mediaRepository.launchSourceApp(mediaState.source, bounds)
                },
            )
            if (!result.success) statusToast = result.message
        }
    }
    val maximizePackageFullscreen: (String) -> Unit = { pkg ->
        scope.launch {
            val result = windowController.openPackageFullscreen(pkg, settings)
            if (!result.success) statusToast = result.message
        }
    }

    LaunchedEffect(
        isSettingsLoaded,
        settings.onboardingCompleted,
        settings.autoOpenMapsInBase,
        settings.autoPlayMusicOnStart,
    ) {
        if (isSettingsLoaded && !settings.onboardingCompleted && !autoRestoreAttempted) {
            autoRestoreAttempted = true
            availableBackupName = backupManager.findLatestBackupNameInDownloads()
            if (availableBackupName == com.bguerrero.imprezalauncher.data.BackupManager.AUTO_BACKUP_FILE_NAME) {
                val res = backupManager.importLatestFromDownloads()
                if (res.success) {
                    statusToast = "Configuración restaurada automáticamente"
                }
            }
        }
        if (isSettingsLoaded && settings.onboardingCompleted && !initialStartupHandled) {
            initialStartupHandled = true
            // Esperar a que Base mida su rectángulo real antes de lanzar las ventanas iniciales
            repeat(12) {
                if (windowController.hasMeasuredSlot(WindowSlot.BASE_MAP)) return@repeat
                delay(75L)
            }
            if (settings.autoOpenMapsInBase && !isSettingsOpen && !isAppDrawerOpen) {
                currentMode = ScreenMode.BASE
                windowController.focusSlot(
                    mode = ScreenMode.BASE,
                    slot = WindowSlot.BASE_MAP,
                    settings = settings,
                    mapPackage = settings.defaultMapApp.packageName,
                    mediaPackage = mediaRepository.packageForSource(mediaState.source),
                    launchMediaApp = { bounds -> mediaRepository.launchSourceApp(mediaState.source, bounds) },
                )
            }
            if (settings.autoPlayMusicOnStart) {
                val mediaFallbackBounds = windowController.boundsForSlot(
                    mode = ScreenMode.MULTIMEDIA,
                    slot = WindowSlot.MULTI_MEDIA,
                    settings = settings,
                    mapPackage = settings.defaultMapApp.packageName,
                    mediaPackage = mediaRepository.packageForSource(mediaState.source),
                )
                // Por defecto solo segundo plano sin abrir la app YT Music encima del launcher
                mediaRepository.autoPlayOnStartup(
                    allowForegroundLaunch = settings.autoPlayAllowForegroundFallback,
                    fallbackBounds = mediaFallbackBounds,
                    onAfterForegroundLaunch = {
                        if (settings.autoOpenMapsInBase && !isSettingsOpen && !isAppDrawerOpen) {
                            currentMode = ScreenMode.BASE
                            windowController.focusSlot(
                                mode = ScreenMode.BASE,
                                slot = WindowSlot.BASE_MAP,
                                settings = settings,
                                mapPackage = settings.defaultMapApp.packageName,
                                mediaPackage = mediaRepository.packageForSource(mediaState.source),
                                launchMediaApp = { bounds -> mediaRepository.launchSourceApp(mediaState.source, bounds) },
                            )
                        }
                    },
                )
            }
        }
    }

    // Al pulsar el botón Home físico/superior de la radio: volver limpio a Base con Maps abierto
    LaunchedEffect(homeIntentCount) {
        if (homeIntentCount <= 0L || !isSettingsLoaded || !settings.onboardingCompleted) return@LaunchedEffect
        isSettingsOpen = false
        isAppDrawerOpen = false
        settingsInitialSection = null
        showConnectionsPanel = false
        showConnectionsMenu = false
        showRadioMenu = false
        showSystemSettingsMenu = false
        showZlinkProtectionDialog = false
        showModeMenu = false
        currentMode = ScreenMode.BASE
        scope.launch { pagerState.animateScrollToPage(0) }
        val now = android.os.SystemClock.elapsedRealtime()
        if (settings.autoBringMapsOnHome && now - lastHomeRestoreMs > 1_200L) {
            lastHomeRestoreMs = now
            delay(150L)
            if (!isSettingsOpen && !isAppDrawerOpen && shortcutPickerSlot == null && !forceOnboarding) {
                windowController.focusSlot(
                    mode = ScreenMode.BASE,
                    slot = WindowSlot.BASE_MAP,
                    settings = settings,
                    mapPackage = settings.defaultMapApp.packageName,
                    mediaPackage = mediaRepository.packageForSource(mediaState.source),
                    launchMediaApp = { bounds -> mediaRepository.launchSourceApp(mediaState.source, bounds) },
                )
            }
        }
    }

    // Al encender pantalla (ignición / desbloqueo): reanudar música automática y ubicar Base con Maps
    LaunchedEffect(screenWakeCount) {
        if (screenWakeCount <= lastHandledWakeCount || !isSettingsLoaded || !settings.onboardingCompleted) {
            return@LaunchedEffect
        }
        lastHandledWakeCount = screenWakeCount
        delay(350L)
        if (settings.autoOpenMapsInBase && !isSettingsOpen && !isAppDrawerOpen) {
            currentMode = ScreenMode.BASE
            windowController.focusSlot(
                mode = ScreenMode.BASE,
                slot = WindowSlot.BASE_MAP,
                settings = settings,
                mapPackage = settings.defaultMapApp.packageName,
                mediaPackage = mediaRepository.packageForSource(mediaState.source),
                launchMediaApp = { bounds -> mediaRepository.launchSourceApp(mediaState.source, bounds) },
            )
        }
        if (settings.autoPlayMusicOnStart && !mediaState.isPlaying) {
            mediaRepository.autoPlayOnStartup(
                allowForegroundLaunch = settings.autoPlayAllowForegroundFallback,
                onAfterForegroundLaunch = {
                    if (settings.autoOpenMapsInBase && !isSettingsOpen && !isAppDrawerOpen) {
                        currentMode = ScreenMode.BASE
                        windowController.focusSlot(
                            mode = ScreenMode.BASE,
                            slot = WindowSlot.BASE_MAP,
                            settings = settings,
                            mapPackage = settings.defaultMapApp.packageName,
                            mediaPackage = mediaRepository.packageForSource(mediaState.source),
                            launchMediaApp = { bounds -> mediaRepository.launchSourceApp(mediaState.source, bounds) },
                        )
                    }
                },
            )
        }
    }

    LaunchedEffect(
        isSettingsLoaded,
        settings,
        maintenanceState.events.size,
        maintenanceState.reminders,
        maintenanceState.documents,
    ) {
        if (isSettingsLoaded && settings.onboardingCompleted) {
            delay(2_000L)
            backupManager.exportAutoBackupQuiet()
        }
    }

    LaunchedEffect(isSettingsOpen) {
        if (isSettingsOpen) {
            recentLogLines = logger.readRecentLines(80)
            bringLauncherAboveFloatingWindows(context, imprezaApp)
        }
    }
    LaunchedEffect(isAppDrawerOpen) {
        if (isAppDrawerOpen) {
            bringLauncherAboveFloatingWindows(context, imprezaApp)
        }
    }
    LaunchedEffect(shortcutPickerSlot, showConnectionsPanel, showModeMenu) {
        if (shortcutPickerSlot != null || showConnectionsPanel || showModeMenu) {
            bringLauncherAboveFloatingWindows(context, imprezaApp)
        }
    }

    val hostView = LocalView.current
    val reportSlotBounds: Modifier.(WindowSlot) -> Modifier = { slot ->
        onGloballyPositioned { coords ->
            val rootBounds = coords.boundsInRoot()
            val loc = IntArray(2)
            hostView.getLocationOnScreen(loc)
            val rect = Rect(
                loc[0] + rootBounds.left.roundToInt(),
                loc[1] + rootBounds.top.roundToInt(),
                loc[0] + rootBounds.right.roundToInt(),
                loc[1] + rootBounds.bottom.roundToInt(),
            )
            windowController.updateMeasuredRect(slot, rect)
        }
    }

    ImprezaTheme(
        isDayMode = isDayMode,
        glassOpacity = settings.glassOpacity,
        colorThemePreset = settings.colorThemePreset,
    ) {
        val colors = ImprezaThemeTokens.colors

        Box(modifier = Modifier.fillMaxSize()) {
            // Fondo estelar cacheado a pantalla completa con personalización completa
            StarfieldBackground(
                starIntensity = settings.starIntensity,
                starCount = settings.starCount,
                starSizeScale = settings.starSizeScale,
                nebulaIntensity = settings.nebulaIntensity,
            )

            // Ajuste barato de brillo/oscuridad del fondo sin blur ni recomposiciones pesadas
            val brightnessDelta = settings.backgroundBrightness - 1f
            if (brightnessDelta < -0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = (-brightnessDelta).coerceIn(0f, 0.82f))),
                )
            } else if (brightnessDelta > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF3A72D8).copy(alpha = (brightnessDelta * 0.35f).coerceIn(0f, 0.14f))),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(ImprezaDimens.screenGap),
                horizontalArrangement = Arrangement.spacedBy(ImprezaDimens.screenGap),
            ) {
                // Columna izquierda SIEMPRE visible en los dos modos y en Ajustes
                LeftRail(
                    currentMode = currentMode,
                    isHomePageOneVisible = currentMode == ScreenMode.BASE && pagerState.currentPage == 0,
                    isWifiConnected = connectivityState.wifiConnected,
                    isWifiEnabled = connectivityState.wifiEnabled,
                    isBluetoothConnected = connectivityState.bluetoothDeviceNames.isNotEmpty(),
                    isBluetoothEnabled = connectivityState.bluetoothEnabled,
                    activeAlert = railAlert,
                    isSettingsOpen = isSettingsOpen,
                    onModeClick = {
                        if (isSettingsOpen || isAppDrawerOpen) {
                            isSettingsOpen = false
                            isAppDrawerOpen = false
                            settingsInitialSection = null
                            currentMode = ScreenMode.BASE
                            scope.launch { pagerState.animateScrollToPage(0) }
                        } else {
                            val next = currentMode.next()
                            currentMode = next
                            modeChangeCounter++
                            triggerApplyMode(next)
                        }
                    },
                    onModeLongClick = {
                        showModeMenu = true
                    },
                    onWifiClick = {
                        showConnectionsPanel = true
                        connectivityRepository.refresh()
                        if (
                            context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) !=
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                        }
                    },
                    onWifiLongClick = {
                        if (!openSystemActivity(context, Intent(Settings.ACTION_WIFI_SETTINGS))) {
                            statusToast = "No se pudieron abrir las redes Wi-Fi"
                        }
                    },
                    onBluetoothClick = {
                        showConnectionsPanel = true
                        connectivityRepository.refresh()
                    },
                    onBluetoothLongClick = {
                        if (!openSystemActivity(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))) {
                            statusToast = "No se pudieron abrir los dispositivos Bluetooth"
                        }
                    },
                    onAppsClick = {
                        isSettingsOpen = false
                        isAppDrawerOpen = !isAppDrawerOpen
                    },
                    onZlinkClick = {
                        val result = connectivityRepository.openZlink()
                        if (!result.success) statusToast = result.message
                    },
                    onZlinkLongClick = { showZlinkProtectionDialog = true },
                    onRadioClick = {
                        if (!mediaRepository.launchSourceApp(MediaSourceId.RADIO_FM)) {
                            statusToast = "No se pudo abrir Radio FM"
                        }
                    },
                    onRadioLongClick = { showRadioMenu = true },
                    onSettingsClick = {
                        val carSettingsMatch = installedApps.firstOrNull { app ->
                            val pkg = app.packageName.lowercase()
                            val lbl = app.label.lowercase()
                            pkg == "com.qf.carsettings" ||
                                pkg.contains("carsetting") ||
                                pkg.contains("qf.setting") ||
                                lbl.contains("ajustes del carro") ||
                                lbl.contains("car settings") ||
                                lbl.contains("configuración del coche")
                        }
                        val opened = openComponent(
                            context,
                            "com.qf.carsettings",
                            "com.qf.carsettings.activity.CarSettingsActivity",
                        ) ||
                            (carSettingsMatch != null && appCatalogRepository.launchApp(carSettingsMatch.packageName, settings)) ||
                            appCatalogRepository.launchApp("com.qf.carsettings", settings) ||
                            openSystemActivity(context, Intent(Settings.ACTION_DISPLAY_SETTINGS)) ||
                            openSystemActivity(context, Intent(Settings.ACTION_SETTINGS))
                        logger.log("SETTINGS", "Ajustes tap opened=$opened match=${carSettingsMatch?.packageName}")
                        if (!opened) {
                            statusToast = "No se pudieron abrir los ajustes de pantalla"
                        }
                    },
                    onSettingsLongClick = { showSystemSettingsMenu = true },
                )

                // Área de contenido principal (mide tamaño real en píxeles para ventanas freeform)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .reportSlotBounds(WindowSlot.CONTENT_AREA),
                ) {
                    if (isSettingsOpen) {
                        // Ocultar la pantalla base detrás de Ajustes para evitar transparencias ilegibles
                        SettingsScreen(
                            settings = settings,
                            obdSnapshot = obdSnapshot,
                            obdDevices = pairedObdDevices.value,
                            maintenanceState = maintenanceState,
                            installedApps = installedApps,
                            showDemoAlert = showDemoAlert,
                            onUpdateSettings = updateSettings,
                            onOpenShortcutPicker = { slot -> shortcutPickerSlot = slot },
                            onToggleDemoAlert = {
                                showDemoAlert = !showDemoAlert
                            },
                            onRefreshObdDevices = {
                                pairedObdDevices.value = obdRepository.getPairedDevices()
                            },
                            onOpenBluetoothSettings = {
                                try {
                                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                                } catch (error: ActivityNotFoundException) {
                                    statusToast = "No se pudieron abrir los ajustes Bluetooth"
                                }
                            },
                            onConnectObdNow = { obdRepository.connectNow() },
                            onCalibrateOdometerKm = { maintenanceRepository.calibrateTotalOdometer(it) },
                            onResetTripA = { maintenanceRepository.resetTripA() },
                            onResetTripB = { maintenanceRepository.resetTripB() },
                            onAddMaintenanceEvent = { type, title, odoKm, notes, cost, fl, fr, rl, rr, dateMs, updateRem ->
                                maintenanceRepository.addMaintenanceEvent(
                                    type = type,
                                    title = title,
                                    odometerKm = odoKm,
                                    notes = notes,
                                    cost = cost,
                                    tireFlPsi = fl,
                                    tireFrPsi = fr,
                                    tireRlPsi = rl,
                                    tireRrPsi = rr,
                                    dateEpochMs = dateMs,
                                    updateMatchingReminder = updateRem,
                                )
                            },
                            onDeleteMaintenanceEvent = { maintenanceRepository.deleteEvent(it) },
                            onToggleReminderEnabled = { rem ->
                                maintenanceRepository.updateReminder(rem.copy(enabled = !rem.enabled))
                            },
                            onUpdateReminder = { rem ->
                                maintenanceRepository.updateReminder(rem)
                            },
                            onMarkReminderDone = { maintenanceRepository.markReminderDoneNow(it) },
                            onUpdateDocumentExpiry = { docType, label, expiryMs ->
                                maintenanceRepository.updateDocumentExpiry(docType, label, expiryMs)
                            },
                            onReopenOnboarding = {
                                isSettingsOpen = false
                                forceOnboarding = true
                            },
                            windowLabState = windowLabState,
                            onTestLocalAdb = {
                                scope.launch {
                                    val result = windowController.testAdbConnection(settings.adbLocalPort)
                                    val found = result.discoveredPort
                                    if (found != null && found != settings.adbLocalPort) {
                                        updateSettings { it.copy(adbLocalPort = found) }
                                    }
                                    if (!result.success) statusToast = result.message
                                }
                            },
                            onDiscoverAdbPort = {
                                scope.launch {
                                    val result = windowController.discoverAdbPort(settings.adbLocalPort)
                                    val found = result.discoveredPort
                                    if (found != null) {
                                        updateSettings { it.copy(adbLocalPort = found) }
                                    }
                                    statusToast = result.message
                                }
                            },
                            onRefreshWindowTasks = {
                                scope.launch {
                                    val result = windowController.refreshTasks(settings.adbLocalPort)
                                    if (!result.success) statusToast = result.message
                                }
                            },
                            onSelectWindowTask = { taskId -> windowController.selectTask(taskId) },
                            onResizeSelectedWindowTask = { mode ->
                                scope.launch {
                                    val result = windowController.resizeSelectedTask(
                                        port = settings.adbLocalPort,
                                        mode = mode,
                                        settings = settings,
                                        mapPackage = settings.defaultMapApp.packageName,
                                        mediaPackage = mediaRepository.packageForSource(mediaState.source),
                                    )
                                    if (!result.success) statusToast = result.message
                                }
                            },
                            onRestoreMapsPip = {
                                scope.launch {
                                    val result = windowController.setMapsPipAllowed(settings.adbLocalPort, true)
                                    statusToast = result.message
                                }
                            },
                            onTestAutoPlayMusic = {
                                scope.launch {
                                    statusToast = "Probando reproducción automática en segundo plano…"
                                    val ok = mediaRepository.autoPlayOnStartup(
                                        allowForegroundLaunch = settings.autoPlayAllowForegroundFallback,
                                        onAfterForegroundLaunch = {
                                            if (!isSettingsOpen) triggerApplyMode(ScreenMode.BASE)
                                        },
                                    )
                                    statusToast = if (ok) {
                                        "YouTube Music reproduciendo"
                                    } else {
                                        "Se envió señal de reproducción en segundo plano"
                                    }
                                }
                            },
                            onExportBackup = {
                                runWithStoragePermission {
                                    scope.launch {
                                        val res = backupManager.exportToDownloads()
                                        backupStatusMessage = res.message
                                        statusToast = res.message
                                        recentLogLines = logger.readRecentLines(80)
                                    }
                                }
                            },
                            onImportBackup = {
                                runWithStoragePermission {
                                    scope.launch {
                                        val res = backupManager.importLatestFromDownloads()
                                        backupStatusMessage = res.message
                                        statusToast = res.message
                                        recentLogLines = logger.readRecentLines(80)
                                    }
                                }
                            },
                            backupStatusMessage = backupStatusMessage,
                            recentLogLines = recentLogLines,
                            onExportLogs = {
                                runWithStoragePermission {
                                    val (_, msg) = logger.exportToDownloads(
                                        "Modo=${currentMode.name} · ADB=${windowLabState.adbConnected} · OBD=${obdSnapshot.connectionState.name}",
                                    )
                                    statusToast = msg
                                }
                            },
                            onClearLogs = {
                                logger.clear()
                                recentLogLines = emptyList()
                            },
                            onClose = {
                                isSettingsOpen = false
                                settingsInitialSection = null
                            },
                            initialSection = settingsInitialSection,
                        )
                    } else {
                        when (currentMode) {
                            ScreenMode.BASE -> {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.spacedBy(ImprezaDimens.screenGap),
                                ) {
                                    WindowPlaceholderPanel(
                                        title = settings.defaultMapApp.label,
                                        subtitle = "Toca para abrir o ubicar en ventana",
                                        icon = LauncherIcons.MapPin,
                                        onClick = { focusSingleSlot(ScreenMode.BASE, WindowSlot.BASE_MAP) },
                                        modifier = Modifier
                                            .weight(1000f)
                                            .fillMaxHeight()
                                            .reportSlotBounds(WindowSlot.BASE_MAP),
                                    )

                                    Column(
                                        modifier = Modifier
                                            .weight(764f)
                                            .fillMaxHeight(),
                                        verticalArrangement = Arrangement.spacedBy(ImprezaDimens.screenGap),
                                    ) {
                                        TopVehiclePanel(
                                            pagerState = pagerState,
                                            driverName = settings.driverName.ifBlank {
                                                stringResource(R.string.default_driver_name)
                                            },
                                            clockMinuteTick = clockMinuteTick,
                                            isObdConnected = isObdConnected,
                                            gauges = gauges,
                                            activeAlert = activeAlert,
                                            showPicoYPlacaChip = hasPicoYPlacaToday,
                                            maintenanceAlerts = maintenanceState.activeAlerts,
                                            shortcuts = shortcuts,
                                            onDismissAlert = { obdRepository.silenceCurrentAlert() },
                                            onGaugeClick = { metric ->
                                                gaugePickerIndex = settings.dialVariableIds.indexOf(metric.id)
                                                    .takeIf { it >= 0 }
                                            },
                                            onGaugeLongClick = {
                                                settingsInitialSection = "VEHICLE_PANEL"
                                                isSettingsOpen = true
                                            },
                                            onShortcutClick = { item ->
                                                if (!appCatalogRepository.launchApp(item.packageName, settings)) {
                                                    statusToast = "App no instalada: ${item.label}"
                                                }
                                            },
                                            onShortcutLongClick = { item ->
                                                val idx = shortcuts.indexOfFirst { it.id == item.id }
                                                if (idx >= 0) shortcutPickerSlot = idx
                                            },
                                            onOpenLauncherSettings = { isSettingsOpen = true },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(612f),
                                        )

                                        MediaPlayerPanel(
                                            media = mediaState,
                                            onSelectSource = { src ->
                                                mediaRepository.selectSource(src)
                                            },
                                            onPlayPause = { mediaRepository.playPause() },
                                            onPrevious = { mediaRepository.skipToPrevious() },
                                            onNext = { mediaRepository.skipToNext() },
                                            onSeek = { sec -> mediaRepository.seekTo(sec) },
                                            onToggleShuffle = { mediaRepository.toggleShuffle() },
                                            onToggleRepeat = { mediaRepository.toggleRepeat() },
                                            onExpand = {
                                                val targetPkg = mediaRepository.packageForSource(mediaState.source)
                                                maximizePackageFullscreen(targetPkg)
                                            },
                                            onExpandLongClick = {
                                                currentMode = ScreenMode.MULTIMEDIA
                                                modeChangeCounter++
                                                triggerApplyMode(ScreenMode.MULTIMEDIA)
                                            },
                                            onOpenSourceApp = {
                                                val targetPkg = mediaRepository.packageForSource(mediaState.source)
                                                maximizePackageFullscreen(targetPkg)
                                            },
                                            onGrantNotificationAccess = {
                                                mediaRepository.openNotificationAccessSettings()
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(516f),
                                        )
                                    }
                                }
                            }

                            ScreenMode.MULTIMEDIA -> {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.spacedBy(ImprezaDimens.screenGap),
                                ) {
                                    WindowPlaceholderPanel(
                                        title = mediaState.source.label,
                                        subtitle = "Toca para abrir ventana multimedia",
                                        icon = LauncherIcons.MusicNote,
                                        onClick = { focusSingleSlot(ScreenMode.MULTIMEDIA, WindowSlot.MULTI_MEDIA) },
                                        onMaximizeClick = {
                                            maximizePackageFullscreen(mediaRepository.packageForSource(mediaState.source))
                                        },
                                        modifier = Modifier
                                            .weight(1152f)
                                            .fillMaxHeight()
                                            .reportSlotBounds(WindowSlot.MULTI_MEDIA),
                                    )
                                    WindowPlaceholderPanel(
                                        title = settings.defaultMapApp.label,
                                        subtitle = "Toca para ubicar Maps",
                                        icon = LauncherIcons.MapPin,
                                        onClick = { focusSingleSlot(ScreenMode.MULTIMEDIA, WindowSlot.MULTI_MAP) },
                                        modifier = Modifier
                                            .weight(612f)
                                            .fillMaxHeight()
                                            .reportSlotBounds(WindowSlot.MULTI_MAP),
                                    )
                                }
                            }
                        }
                    }

                    // Cajón de aplicaciones (M8, columna izquierda siempre visible)
                    if (isAppDrawerOpen) {
                        AppDrawerOverlay(
                            apps = installedApps,
                            hiddenPackages = settings.hiddenPackages,
                            fullscreenPackages = settings.fullscreenPackages,
                            onLaunchApp = { app ->
                                isAppDrawerOpen = false
                                val openFullscreen = app.packageName == settings.defaultMapApp.packageName ||
                                    app.packageName == MapApp.MAPS.packageName ||
                                    app.packageName == MapApp.WAZE.packageName ||
                                    app.packageName in settings.fullscreenPackages
                                if (openFullscreen) {
                                    maximizePackageFullscreen(app.packageName)
                                } else if (!appCatalogRepository.launchApp(app.packageName, settings)) {
                                    statusToast = "No se pudo abrir ${app.label}"
                                }
                            },
                            onAddToShortcutSlot = { slot, pkg ->
                                updateSettings { cur ->
                                    val next = cur.shortcutPackages.toMutableList()
                                    while (next.size < 6) next.add(pkg)
                                    next[slot.coerceIn(0, 5)] = pkg
                                    cur.copy(shortcutPackages = next)
                                }
                                statusToast = "Acceso #${slot + 1} actualizado"
                            },
                            onToggleFullscreenPolicy = { pkg ->
                                updateSettings { cur ->
                                    val next = if (pkg in cur.fullscreenPackages) {
                                        cur.fullscreenPackages - pkg
                                    } else {
                                        cur.fullscreenPackages + pkg
                                    }
                                    cur.copy(fullscreenPackages = next)
                                }
                            },
                            onOpenAppInfo = { pkg ->
                                if (!appCatalogRepository.openAppInfo(pkg)) {
                                    statusToast = "No se pudo abrir información de la app"
                                }
                            },
                            onHideApp = { pkg ->
                                updateSettings { cur ->
                                    cur.copy(hiddenPackages = cur.hiddenPackages + pkg)
                                }
                            },
                            onClose = { isAppDrawerOpen = false },
                        )
                    }

                    // Editor de acceso directo (M8)
                    val editingSlot = shortcutPickerSlot
                    if (editingSlot != null) {
                        ShortcutPickerOverlay(
                            slotIndex = editingSlot,
                            apps = installedApps,
                            onSelectPackage = { pkg ->
                                updateSettings { cur ->
                                    val next = cur.shortcutPackages.toMutableList()
                                    while (next.size < 6) next.add(pkg)
                                    next[editingSlot.coerceIn(0, 5)] = pkg
                                    cur.copy(shortcutPackages = next)
                                }
                                shortcutPickerSlot = null
                            },
                            onDismiss = { shortcutPickerSlot = null },
                        )
                    }

                    // Asistente de primer arranque (omitible; espera carga real de DataStore para no parpadear)
                    if (isSettingsLoaded && (!settings.onboardingCompleted || forceOnboarding)) {
                        OnboardingOverlay(
                            settings = settings,
                            onUpdateSettings = updateSettings,
                            availableBackupName = availableBackupName,
                            onRestoreBackup = {
                                runWithStoragePermission {
                                    scope.launch {
                                        val res = backupManager.importLatestFromDownloads()
                                        statusToast = res.message
                                        if (res.success) {
                                            forceOnboarding = false
                                            updateSettings { it.copy(onboardingCompleted = true) }
                                        }
                                    }
                                }
                            },
                            onFinish = {
                                forceOnboarding = false
                                updateSettings { it.copy(onboardingCompleted = true) }
                            },
                        )
                    }

                    if (showConnectionsPanel) {
                        ConnectionsMiniPanel(
                            state = connectivityState,
                            onDismiss = { showConnectionsPanel = false },
                            onToggleWifi = { enabled ->
                                scope.launch {
                                    val result = connectivityRepository.setWifiEnabled(
                                        enabled = enabled,
                                        strategy = settings.connectivityStrategy,
                                        port = settings.adbLocalPort,
                                    )
                                    if (!result.success) statusToast = result.message
                                }
                            },
                            onToggleBluetooth = { enabled ->
                                scope.launch {
                                    val result = connectivityRepository.setBluetoothEnabled(
                                        enabled = enabled,
                                        strategy = settings.connectivityStrategy,
                                        port = settings.adbLocalPort,
                                    )
                                    if (!result.success) statusToast = result.message
                                }
                            },
                            onOpenWifiSettings = {
                                showConnectionsPanel = false
                                if (!openSystemActivity(context, Intent(Settings.ACTION_WIFI_SETTINGS))) {
                                    statusToast = "No se pudieron abrir las redes Wi-Fi"
                                }
                            },
                            onOpenBluetoothSettings = {
                                showConnectionsPanel = false
                                if (!openSystemActivity(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))) {
                                    statusToast = "No se pudieron abrir los dispositivos Bluetooth"
                                }
                            },
                            onRequestLocationPermission = {
                                locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            },
                            onOpenLocationSettings = {
                                showConnectionsPanel = false
                                try {
                                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                } catch (error: ActivityNotFoundException) {
                                    statusToast = "No se pudieron abrir los ajustes de ubicación"
                                }
                            },
                            onOpenWirelessSettings = {
                                showConnectionsPanel = false
                                try {
                                    context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                                } catch (error: ActivityNotFoundException) {
                                    statusToast = "No se pudieron abrir los ajustes inalámbricos"
                                }
                            },
                        )
                    }

                    if (showConnectionsMenu) {
                        QuickActionsMenuOverlay(
                            title = "Conexiones del sistema",
                            actions = listOf(
                                "Elegir red Wi-Fi" to {
                                    showConnectionsMenu = false
                                    if (!openSystemActivity(context, Intent(Settings.ACTION_WIFI_SETTINGS))) {
                                        statusToast = "No se pudo abrir Wi-Fi"
                                    }
                                },
                                "Elegir dispositivo Bluetooth" to {
                                    showConnectionsMenu = false
                                    if (!openSystemActivity(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))) {
                                        statusToast = "No se pudo abrir Bluetooth"
                                    }
                                },
                                "Todos los ajustes de red" to {
                                    showConnectionsMenu = false
                                    if (!openSystemActivity(context, Intent(Settings.ACTION_WIRELESS_SETTINGS))) {
                                        statusToast = "No se pudieron abrir los ajustes inalámbricos"
                                    }
                                },
                            ),
                            onDismiss = { showConnectionsMenu = false },
                        )
                    }

                    if (showRadioMenu) {
                        QuickActionsMenuOverlay(
                            title = "Audio y teléfono",
                            actions = listOf(
                                "Sonido / DSP" to {
                                    showRadioMenu = false
                                    if (!openComponent(context, "com.qf.soundeffect", "com.qf.soundeffect.SoundActivity")) {
                                        statusToast = "No se encontró DSP de fábrica"
                                    }
                                },
                                "Bluetooth / Teléfono de fábrica" to {
                                    showRadioMenu = false
                                    if (!openComponent(context, "com.qf.bluetooth", "com.qf.bluetooth.BluetoothActivity")) {
                                        statusToast = "No se encontró Bluetooth de fábrica"
                                    }
                                },
                            ),
                            onDismiss = { showRadioMenu = false },
                        )
                    }

                    if (showSystemSettingsMenu) {
                        QuickActionsMenuOverlay(
                            title = "Ajustes del sistema y vehículo",
                            actions = listOf(
                                "Ajustes del carro (QF)" to {
                                    showSystemSettingsMenu = false
                                    if (!openComponent(context, "com.qf.carsettings", "com.qf.carsettings.activity.CarSettingsActivity")) {
                                        statusToast = "No se encontraron los ajustes del carro"
                                    }
                                },
                                "Canbus / Vehículo" to {
                                    showSystemSettingsMenu = false
                                    if (!openComponent(context, "com.qf.vehicle", "com.qf.vehicle.activities.VehicleMainActivity")) {
                                        statusToast = "No se encontró la app de Canbus"
                                    }
                                },
                                "Ajustes de Android" to {
                                    showSystemSettingsMenu = false
                                    if (!openSystemActivity(context, Intent(Settings.ACTION_SETTINGS))) {
                                        statusToast = "No se pudieron abrir los ajustes de Android"
                                    }
                                },
                                "Opciones de desarrollador" to {
                                    showSystemSettingsMenu = false
                                    if (!openSystemActivity(context, Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))) {
                                        statusToast = "No se pudieron abrir las opciones de desarrollador"
                                    }
                                },
                            ),
                            onDismiss = { showSystemSettingsMenu = false },
                        )
                    }

                    if (showZlinkProtectionDialog) {
                        ZlinkProtectionDialog(
                            enabled = settings.zlinkAutoStartProtectionEnabled,
                            strategy = settings.zlinkBlockStrategy,
                            message = connectivityState.zlinkMessage,
                            onDismiss = { showZlinkProtectionDialog = false },
                            onToggleProtection = {
                                updateSettings {
                                    val enabled = !it.zlinkAutoStartProtectionEnabled
                                    it.copy(
                                        zlinkAutoStartProtectionEnabled = enabled,
                                        zlinkBlockStrategy =
                                            if (enabled && it.zlinkBlockStrategy == ZlinkBlockStrategy.NONE) {
                                                ZlinkBlockStrategy.DENY_OVERLAY
                                            } else {
                                                it.zlinkBlockStrategy
                                            },
                                    )
                                }
                            },
                            onSelectStrategy = { strategy ->
                                updateSettings {
                                    it.copy(
                                        zlinkBlockStrategy = strategy,
                                        zlinkAutoStartProtectionEnabled =
                                            it.zlinkAutoStartProtectionEnabled &&
                                                strategy != ZlinkBlockStrategy.NONE,
                                    )
                                }
                            },
                            onOpenZlink = {
                                val result = connectivityRepository.openZlink()
                                if (!result.success) statusToast = result.message
                            },
                        )
                    }

                    // Menú rápido para elegir modo (mantener presionado Modo)
                    if (showModeMenu) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xAA020612))
                                .clickable { showModeMenu = false },
                            contentAlignment = Alignment.Center,
                        ) {
                            GlassPanel(
                                modifier = Modifier.width(340.dp),
                                cornerRadius = 18.dp,
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    BasicText(
                                        text = stringResource(R.string.mode_picker_title),
                                        style = ImprezaTypography.greeting.copy(color = colors.text),
                                    )
                                    for (mode in ScreenMode.entries) {
                                        val selected = mode == currentMode
                                        val shape = RoundedCornerShape(12.dp)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .clip(shape)
                                                .background(
                                                    if (selected) colors.accent.copy(alpha = 0.25f)
                                                    else Color.White.copy(alpha = 0.06f),
                                                    shape,
                                                )
                                                .border(
                                                    width = if (selected) 1.5.dp else 0.75.dp,
                                                    color = if (selected) colors.accent else colors.glassBorder,
                                                    shape = shape,
                                                )
                                                .clickable {
                                                    currentMode = mode
                                                    modeChangeCounter++
                                                    isSettingsOpen = false
                                                    isAppDrawerOpen = false
                                                    showModeMenu = false
                                                    triggerApplyMode(mode)
                                                }
                                                .padding(horizontal = 16.dp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            BasicText(
                                                text = mode.label,
                                                style = ImprezaTypography.settingsItem.copy(
                                                    color = if (selected) colors.accent else colors.text,
                                                ),
                                            )
                                        }
                                    }
                                    val subShape = RoundedCornerShape(12.dp)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clip(subShape)
                                            .background(Color.White.copy(alpha = 0.05f), subShape)
                                            .border(0.75.dp, colors.glassBorder, subShape)
                                            .clickable {
                                                showModeMenu = false
                                                maximizePackageFullscreen(mediaRepository.packageForSource(mediaState.source))
                                            }
                                            .padding(horizontal = 16.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        BasicText(
                                            text = "${mediaState.source.label} · Pantalla completa",
                                            style = ImprezaTypography.gaugeLabel.copy(
                                                fontSize = 14.sp,
                                                color = colors.accent,
                                            ),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clip(subShape)
                                            .background(Color.White.copy(alpha = 0.05f), subShape)
                                            .border(0.75.dp, colors.glassBorder, subShape)
                                            .clickable {
                                                currentMode = ScreenMode.BASE
                                                isSettingsOpen = false
                                                isAppDrawerOpen = false
                                                showModeMenu = false
                                                scope.launch { pagerState.animateScrollToPage(1) }
                                            }
                                            .padding(horizontal = 16.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        BasicText(
                                            text = "Ir a Accesos / Ajustes del launcher",
                                            style = ImprezaTypography.gaugeLabel.copy(
                                                fontSize = 14.sp,
                                                color = colors.textSoft,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val pickerIndex = gaugePickerIndex
                    if (pickerIndex != null && pickerIndex in settings.dialVariableIds.indices) {
                        val currentId = settings.dialVariableIds[pickerIndex]
                        val usedByOtherDials = settings.dialVariableIds
                            .filterIndexed { index, _ -> index != pickerIndex }
                            .toSet()
                        GaugePickerOverlay(
                            slotIndex = pickerIndex,
                            currentId = currentId,
                            supportedIds = obdSnapshot.supportedIds - usedByOtherDials,
                            unavailableIds = usedByOtherDials,
                            onSelect = { selectedId ->
                                updateSettings { current ->
                                    current.copy(
                                        dialVariableIds = current.dialVariableIds.toMutableList().also {
                                            it[pickerIndex] = selectedId
                                        },
                                    )
                                }
                                gaugePickerIndex = null
                            },
                            onDismiss = { gaugePickerIndex = null },
                        )
                    }

                    // Banner breve para acciones de hitos futuros
                    if (statusToast != null) {
                        val toastShape = RoundedCornerShape(999.dp)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp)
                                .clip(toastShape)
                                .background(Color(0xE6081428), toastShape)
                                .border(1.dp, colors.accent.copy(alpha = 0.5f), toastShape)
                                .clickable { statusToast = null }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                        ) {
                            BasicText(
                                text = statusToast!!,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = ImprezaTypography.trackArtist.copy(color = colors.text),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun createGaugeStates(settings: LauncherSettings, snapshot: ObdSnapshot): List<GaugeMetricState> =
    settings.dialVariableIds.mapIndexed { index, requestedId ->
        val variable = ObdCatalog.getOrNull(requestedId)
            ?: ObdCatalog.all.getOrElse(index) { ObdCatalog.all.first() }
        val rawValue = snapshot.values[variable.id]
        val (_, unit) = ObdCatalog.formatValue(variable, rawValue ?: 0.0, settings)
        val valueText = rawValue?.let { ObdCatalog.formatValue(variable, it, settings).first } ?: "—"
        val alert = snapshot.activeAlert?.takeIf { it.id == variable.id }
        GaugeMetricState(
            id = variable.id,
            label = variable.shortName,
            valueText = valueText,
            unit = unit,
            progress = rawValue?.let { ObdCatalog.normalizedProgress(variable, it, settings) } ?: 0f,
            severity = alert?.severity ?: AlertSeverity.NORMAL,
            zone = alert?.zone ?: variable.zone,
        )
    }

@Composable
private fun WindowPlaceholderPanel(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit = {},
    onMaximizeClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = ImprezaThemeTokens.colors
    GlassPanel(
        modifier = modifier.clickable(onClick = onClick),
        cornerRadius = 10.dp,
        showBorder = true,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        imageVector = icon,
                        contentDescription = title,
                        colorFilter = ColorFilter.tint(colors.accent),
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                BasicText(
                    text = title,
                    style = ImprezaTypography.greeting.copy(color = colors.text),
                )
                Spacer(modifier = Modifier.height(4.dp))
                BasicText(
                    text = subtitle,
                    style = ImprezaTypography.trackArtist.copy(color = colors.textMuted),
                )
            }
            if (onMaximizeClick != null) {
                val maxShape = RoundedCornerShape(10.dp)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clip(maxShape)
                        .background(colors.accent.copy(alpha = 0.18f), maxShape)
                        .border(0.75.dp, colors.accent.copy(alpha = 0.65f), maxShape)
                        .clickable(onClick = onMaximizeClick)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Image(
                        imageVector = LauncherIcons.Expand,
                        contentDescription = "Maximizar",
                        colorFilter = ColorFilter.tint(colors.accent),
                        modifier = Modifier.size(16.dp),
                    )
                    BasicText(
                        text = "Pantalla completa",
                        style = ImprezaTypography.gaugeLabel.copy(
                            color = colors.accent,
                            fontSize = 11.sp,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionsMenuOverlay(
    title: String,
    actions: List<Pair<String, () -> Unit>>,
    onDismiss: () -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA020612))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        GlassPanel(
            modifier = Modifier.width(380.dp),
            cornerRadius = 18.dp,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BasicText(
                    text = title,
                    style = ImprezaTypography.greeting.copy(color = colors.text),
                )
                for ((label, action) in actions) {
                    val shape = RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(shape)
                            .background(Color.White.copy(alpha = 0.06f), shape)
                            .border(0.75.dp, colors.glassBorder, shape)
                            .clickable(onClick = action)
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        BasicText(
                            text = label,
                            style = ImprezaTypography.settingsItem.copy(color = colors.text),
                        )
                    }
                }
            }
        }
    }
}

private fun bringLauncherAboveFloatingWindows(
    context: Context,
    imprezaApp: ImprezaApp?,
) {
    imprezaApp?.suppressNextHomeRestore(1_500L)
    val activity = context as? Activity
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    if (activity != null && am != null) {
        runCatching { am.moveTaskToFront(activity.taskId, 0) }
    }
    runCatching {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            setPackage(context.packageName)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        }
        context.startActivity(homeIntent)
    }
}

private fun openSystemActivity(context: android.content.Context, intent: Intent): Boolean {
    return try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}

private fun openComponent(
    context: android.content.Context,
    packageName: String,
    className: String,
): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(packageName, className)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}
