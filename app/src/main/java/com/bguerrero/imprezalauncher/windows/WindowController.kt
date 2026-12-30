package com.bguerrero.imprezalauncher.windows

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Rect
import android.content.Intent
import android.os.SystemClock
import com.bguerrero.imprezalauncher.adb.AdbResizeTarget
import com.bguerrero.imprezalauncher.adb.AdbTaskInfo
import com.bguerrero.imprezalauncher.adb.LocalAdbClient
import com.bguerrero.imprezalauncher.core.RollingLogger
import com.bguerrero.imprezalauncher.core.ScreenMode
import com.bguerrero.imprezalauncher.data.LauncherSettings
import com.bguerrero.imprezalauncher.data.WindowStrategy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.roundToInt

enum class WindowSlot {
    CONTENT_AREA,
    BASE_MAP,
    MULTI_MEDIA,
    MULTI_MAP,
}

data class WindowLabState(
    val isBusy: Boolean = false,
    val adbConnected: Boolean? = null,
    val message: String = "ADB local sin probar",
    val tasks: List<AdbTaskInfo> = emptyList(),
    val selectedTaskId: Int? = null,
)

data class WindowOperationResult(
    val success: Boolean,
    val message: String,
    val discoveredPort: Int? = null,
)

interface WindowController {
    val labState: StateFlow<WindowLabState>

    fun updateMeasuredRect(slot: WindowSlot, rect: Rect)
    fun hasMeasuredSlot(slot: WindowSlot): Boolean
    fun boundsForSlot(
        mode: ScreenMode,
        slot: WindowSlot,
        settings: LauncherSettings,
        mapPackage: String,
        mediaPackage: String,
    ): Rect?
    suspend fun testAdbConnection(port: Int): WindowOperationResult
    suspend fun discoverAdbPort(port: Int): WindowOperationResult
    suspend fun refreshTasks(port: Int): WindowOperationResult
    fun selectTask(taskId: Int)
    suspend fun resizeSelectedTask(
        port: Int,
        mode: ScreenMode,
        settings: LauncherSettings,
        mapPackage: String,
        mediaPackage: String,
    ): WindowOperationResult
    suspend fun setMapsPipAllowed(port: Int, allowed: Boolean): WindowOperationResult
    suspend fun focusSlot(
        mode: ScreenMode,
        slot: WindowSlot,
        settings: LauncherSettings,
        mapPackage: String,
        mediaPackage: String,
        launchMediaApp: (Rect?) -> Boolean,
    ): WindowOperationResult
    suspend fun openPackageFullscreen(
        packageName: String,
        settings: LauncherSettings,
        launchOverride: (() -> Boolean)? = null,
    ): WindowOperationResult
    suspend fun applyMode(
        mode: ScreenMode,
        settings: LauncherSettings,
        mapPackage: String,
        mediaPackage: String,
        launchMediaApp: (Rect?) -> Boolean,
    ): WindowOperationResult
}

class DefaultWindowController(
    context: Context,
    private val logger: RollingLogger? = null,
) : WindowController {

    private val appContext = context.applicationContext
    private val adbClient = LocalAdbClient(appContext)
    private val _labState = MutableStateFlow(WindowLabState())
    override val labState: StateFlow<WindowLabState> = _labState.asStateFlow()
    private val taskQueryMutex = Mutex()
    private var lastTaskQueryAtMs = 0L

    @Volatile
    private var measuredSlots: Map<WindowSlot, Rect> = emptyMap()

    override fun updateMeasuredRect(slot: WindowSlot, rect: Rect) {
        if (rect.width() <= 50 || rect.height() <= 50) return
        val current = measuredSlots[slot]
        if (current != rect) {
            measuredSlots = measuredSlots + (slot to Rect(rect))
        }
    }

    override fun hasMeasuredSlot(slot: WindowSlot): Boolean = measuredSlots.containsKey(slot)

    override fun boundsForSlot(
        mode: ScreenMode,
        slot: WindowSlot,
        settings: LauncherSettings,
        mapPackage: String,
        mediaPackage: String,
    ): Rect? {
        val dm = appContext.resources.displayMetrics
        val pkg = if (slot == WindowSlot.MULTI_MEDIA) mediaPackage else mapPackage
        return WindowLayouts.boundsForPackage(
            mode = mode,
            packageName = pkg,
            mapPackage = mapPackage,
            mediaPackage = mediaPackage,
            settings = settings,
            measuredSlots = measuredSlots,
            displayWidthPx = dm.widthPixels,
            displayHeightPx = dm.heightPixels,
            density = dm.density,
        )
    }

    private fun logWin(msg: String) {
        logger?.log("WIN", msg)
    }

    override suspend fun testAdbConnection(port: Int): WindowOperationResult {
        _labState.value = _labState.value.copy(isBusy = true, message = "Probando ADB local…")
        return try {
            val actualPort = adbClient.testConnection(port)
            val message = "ADB autorizado en 127.0.0.1:$actualPort"
            logWin(message)
            _labState.value = _labState.value.copy(
                isBusy = false,
                adbConnected = true,
                message = message,
            )
            WindowOperationResult(true, message, discoveredPort = actualPort)
        } catch (error: IOException) {
            val message = "ADB no disponible: ${error.message ?: "sin respuesta"}"
            logWin(message)
            _labState.value = _labState.value.copy(
                isBusy = false,
                adbConnected = false,
                message = message,
            )
            WindowOperationResult(false, message)
        }
    }

    override suspend fun discoverAdbPort(port: Int): WindowOperationResult {
        _labState.value = _labState.value.copy(
            isBusy = true,
            message = "Escaneando puertos ADB locales y mDNS (5550-5570, 9870-9890, 30000-49999)…",
        )
        return try {
            val discovery = adbClient.discoverOpenAdbPort(port, ::logWin)
            logWin("discoverAdbPort: ${discovery.message}")
            _labState.value = _labState.value.copy(
                isBusy = false,
                adbConnected = discovery.port != null,
                message = discovery.message,
            )
            WindowOperationResult(discovery.port != null, discovery.message, discoveredPort = discovery.port)
        } catch (error: Exception) {
            val message = "Error buscando puerto ADB: ${error.message ?: "desconocido"}"
            logWin("discoverAdbPort ERR: $message")
            _labState.value = _labState.value.copy(
                isBusy = false,
                adbConnected = false,
                message = message,
            )
            WindowOperationResult(false, message)
        }
    }

    override suspend fun refreshTasks(port: Int): WindowOperationResult {
        _labState.value = _labState.value.copy(isBusy = true, message = "Consultando tareas Android…")
        return try {
            val tasks = withTaskQueryRateLimit { adbClient.listTasks(port, ::logWin) }
            val selected = _labState.value.selectedTaskId?.takeIf { id -> tasks.any { it.taskId == id } }
            val message = if (tasks.isEmpty()) {
                "ADB respondió; no se pudieron identificar tareas."
            } else {
                "Tareas detectadas: ${tasks.size}."
            }
            logWin("refreshTasks: $message (${tasks.take(6).joinToString { "${it.taskId}:${it.packageName}" }})")
            _labState.value = _labState.value.copy(
                isBusy = false,
                adbConnected = true,
                message = message,
                tasks = tasks,
                selectedTaskId = selected,
            )
            WindowOperationResult(true, message)
        } catch (error: IOException) {
            val message = "No se pudieron leer las tareas: ${error.message ?: "sin respuesta"}"
            logWin("refreshTasks ERR: $message")
            _labState.value = _labState.value.copy(
                isBusy = false,
                adbConnected = false,
                message = message,
            )
            WindowOperationResult(false, message)
        }
    }

    override fun selectTask(taskId: Int) {
        if (_labState.value.tasks.any { it.taskId == taskId }) {
            _labState.value = _labState.value.copy(selectedTaskId = taskId)
        }
    }

    override suspend fun resizeSelectedTask(
        port: Int,
        mode: ScreenMode,
        settings: LauncherSettings,
        mapPackage: String,
        mediaPackage: String,
    ): WindowOperationResult {
        val selected = _labState.value.tasks.firstOrNull {
            it.taskId == _labState.value.selectedTaskId
        } ?: return reportFailure("Selecciona una tarea detectada por ADB.")
        val dm = appContext.resources.displayMetrics
        val bounds = WindowLayouts.boundsForPackage(
            mode = mode,
            packageName = selected.packageName,
            mapPackage = mapPackage,
            mediaPackage = mediaPackage,
            settings = settings,
            measuredSlots = measuredSlots,
            displayWidthPx = dm.widthPixels,
            displayHeightPx = dm.heightPixels,
            density = dm.density,
        ) ?: return reportFailure("La tarea seleccionada no tiene un rectángulo para ${mode.label}.")

        _labState.value = _labState.value.copy(isBusy = true, message = "Aplicando límites ADB…")
        return try {
            val result = adbClient.resizeTask(
                port = port,
                taskId = selected.taskId,
                bounds = bounds,
                componentResolver = { pkg ->
                    appContext.packageManager.getLaunchIntentForPackage(pkg)?.component?.flattenToShortString()
                },
                log = ::logWin,
            )
            val message = "Task ${selected.taskId}: $result ($bounds)"
            logWin("resizeSelectedTask: $message")
            _labState.value = _labState.value.copy(
                isBusy = false,
                adbConnected = true,
                message = message,
            )
            WindowOperationResult(true, message)
        } catch (error: IOException) {
            val message = "Falló el redimensionado: ${error.message ?: "sin respuesta"}"
            logWin("resizeSelectedTask ERR: $message")
            _labState.value = _labState.value.copy(
                isBusy = false,
                adbConnected = false,
                message = message,
            )
            WindowOperationResult(false, message)
        }
    }

    override suspend fun setMapsPipAllowed(port: Int, allowed: Boolean): WindowOperationResult {
        _labState.value = _labState.value.copy(isBusy = true, message = "Actualizando PiP de Google Maps…")
        return try {
            val result = adbClient.setPackagePipAllowed(port, LocalAdbClient.MAPS_PACKAGE, allowed, ::logWin)
            val msg = if (allowed) "PiP restaurado en Google Maps ($result)" else "PiP bloqueado en Google Maps ($result)"
            _labState.value = _labState.value.copy(isBusy = false, adbConnected = true, message = msg)
            WindowOperationResult(true, msg)
        } catch (error: IOException) {
            val msg = "No se pudo cambiar PiP de Maps: ${error.message ?: "sin conexión ADB"}"
            logWin("setMapsPipAllowed ERR: $msg")
            _labState.value = _labState.value.copy(isBusy = false, adbConnected = false, message = msg)
            WindowOperationResult(false, msg)
        }
    }

    override suspend fun focusSlot(
        mode: ScreenMode,
        slot: WindowSlot,
        settings: LauncherSettings,
        mapPackage: String,
        mediaPackage: String,
        launchMediaApp: (Rect?) -> Boolean,
    ): WindowOperationResult {
        val dm = appContext.resources.displayMetrics
        val placements = WindowLayouts.placements(
            mode = mode,
            mapPackage = mapPackage,
            mediaPackage = mediaPackage,
            settings = settings,
            measuredSlots = measuredSlots,
            displayWidthPx = dm.widthPixels,
            displayHeightPx = dm.heightPixels,
            density = dm.density,
        )
        val targetPkg = if (slot == WindowSlot.MULTI_MEDIA) mediaPackage else mapPackage
        val targetPlacement = placements.firstOrNull { it.packageName == targetPkg }
            ?: return reportFailure("No hay rectángulo medido para este panel.")
        val strategy = WindowModeStrategies.forSetting(settings.windowStrategy)
        logWin("focusSlot(${mode.name}, ${slot.name}, strategy=${settings.windowStrategy.name}, target=$targetPkg->${targetPlacement.bounds})")

        if (strategy.requiresAdbResize) {
            try {
                val report = withTaskQueryRateLimit {
                    adbClient.applyWindowLayouts(
                        port = settings.adbLocalPort,
                        targets = listOf(AdbResizeTarget(targetPkg, targetPlacement.bounds)),
                        blockMapsPip = settings.blockMapsPipInWindows,
                        componentResolver = { pkg ->
                            appContext.packageManager.getLaunchIntentForPackage(pkg)?.component?.flattenToShortString()
                        },
                        log = ::logWin,
                    )
                }
                val message = report.messages.joinToString(" · ").ifBlank { "Ventana actualizada." }
                _labState.value = _labState.value.copy(
                    isBusy = false,
                    adbConnected = true,
                    message = message,
                    tasks = report.tasks,
                )
                return WindowOperationResult(report.successfulResizes == 1, message)
            } catch (error: IOException) {
                logWin("focusSlot ADB fallback to LaunchBounds: ${error.message}")
                // Si ADB no está activo aún (p. ej. tras reiniciar el radio), intentar LaunchBounds antes de fallar
                val bounds = targetPlacement.bounds
                val ok = withContext(Dispatchers.Main.immediate) {
                    if (slot == WindowSlot.MULTI_MEDIA) {
                        launchMediaApp(bounds)
                    } else {
                        launchPackage(targetPkg, bounds)
                    }
                }
                return if (ok) {
                    WindowOperationResult(true, "Ventana abierta (respaldo LaunchBounds).")
                } else {
                    reportFailure("No se pudo abrir $targetPkg.")
                }
            }
        }

        val err = withContext(Dispatchers.Main.immediate) {
            try {
                val bounds = targetPlacement.bounds.takeIf { strategy.useLaunchBounds }
                val ok = if (slot == WindowSlot.MULTI_MEDIA) {
                    launchMediaApp(bounds)
                } else {
                    launchPackage(targetPkg, bounds)
                }
                if (ok) null else "No se pudo abrir la aplicación seleccionada."
            } catch (error: ActivityNotFoundException) {
                error.message ?: "No se encontró la actividad de la app."
            } catch (error: SecurityException) {
                error.message ?: "Android bloqueó el inicio de la ventana."
            }
        }
        return if (err != null) reportFailure(err) else WindowOperationResult(true, "Ventana actualizada.")
    }

    override suspend fun openPackageFullscreen(
        packageName: String,
        settings: LauncherSettings,
        launchOverride: (() -> Boolean)?,
    ): WindowOperationResult {
        logWin("openPackageFullscreen($packageName, strategy=${settings.windowStrategy.name})")
        val started = withContext(Dispatchers.Main.immediate) {
            if (launchOverride != null) {
                launchOverride()
            } else {
                launchPackageFullscreen(packageName)
            }
        }
        if (!started) {
            return reportFailure("No se pudo abrir $packageName a pantalla completa.")
        }
        // Si ADB local responde, asegurar salida real de freeform incluso si la estrategia estaba en LaunchBounds
        runCatching {
            adbClient.movePackageToFullscreen(
                port = settings.adbLocalPort,
                packageName = packageName,
                componentResolver = { pkg ->
                    appContext.packageManager.getLaunchIntentForPackage(pkg)?.component?.flattenToShortString()
                },
                log = ::logWin,
            )
        }
        return WindowOperationResult(true, "Abriendo en pantalla completa")
    }

    override suspend fun applyMode(
        mode: ScreenMode,
        settings: LauncherSettings,
        mapPackage: String,
        mediaPackage: String,
        launchMediaApp: (Rect?) -> Boolean,
    ): WindowOperationResult {
        val dm = appContext.resources.displayMetrics
        val placements = WindowLayouts.placements(
            mode = mode,
            mapPackage = mapPackage,
            mediaPackage = mediaPackage,
            settings = settings,
            measuredSlots = measuredSlots,
            displayWidthPx = dm.widthPixels,
            displayHeightPx = dm.heightPixels,
            density = dm.density,
        )
        val strategy = WindowModeStrategies.forSetting(settings.windowStrategy)
        logWin(
            "applyMode(${mode.name}, strategy=${settings.windowStrategy.name}, " +
                "screen=${dm.widthPixels}x${dm.heightPixels} d=${dm.density}, " +
                "targets=${placements.joinToString { "${it.packageName}->${it.bounds}" }})",
        )
        _labState.value = _labState.value.copy(
            isBusy = true,
            message = "Abriendo ventanas para modo ${mode.label}…",
        )

        if (strategy.requiresAdbResize) {
            try {
                val report = withTaskQueryRateLimit {
                    adbClient.applyWindowLayouts(
                        port = settings.adbLocalPort,
                        targets = placements.map { AdbResizeTarget(it.packageName, it.bounds) },
                        blockMapsPip = settings.blockMapsPipInWindows,
                        componentResolver = { pkg ->
                            appContext.packageManager.getLaunchIntentForPackage(pkg)?.component?.flattenToShortString()
                        },
                        log = ::logWin,
                    )
                }
                val message = report.messages.joinToString(" · ").ifBlank {
                    "ADB no encontró tareas para redimensionar."
                }
                logWin("applyMode result: ok=${report.successfulResizes}/${placements.size} · $message")
                _labState.value = _labState.value.copy(
                    isBusy = false,
                    adbConnected = true,
                    message = message,
                    tasks = report.tasks,
                    selectedTaskId = _labState.value.selectedTaskId
                        ?.takeIf { id -> report.tasks.any { it.taskId == id } },
                )
                return WindowOperationResult(report.successfulResizes == placements.size, message)
            } catch (error: IOException) {
                // Si ADB aún no está activo tras reiniciar, respaldar limpiamente con LaunchBounds
                logWin("applyMode ADB fallback to LaunchBounds: ${error.message}")
                val launchErr = launchWithBoundsFallback(
                    mode = mode,
                    placements = placements,
                    mapPackage = mapPackage,
                    mediaPackage = mediaPackage,
                    useLaunchBounds = true,
                    launchMediaApp = launchMediaApp,
                )
                return if (launchErr != null) {
                    reportFailure(launchErr)
                } else {
                    _labState.value = _labState.value.copy(
                        isBusy = false,
                        adbConnected = false,
                        message = "Modo ${mode.label}: ventanas abiertas (respaldo LaunchBounds).",
                    )
                    WindowOperationResult(true, "Modo ${mode.label}: ventanas abiertas (respaldo LaunchBounds).")
                }
            }
        }

        val launchError = launchWithBoundsFallback(
            mode = mode,
            placements = placements,
            mapPackage = mapPackage,
            mediaPackage = mediaPackage,
            useLaunchBounds = strategy.useLaunchBounds,
            launchMediaApp = launchMediaApp,
        )

        if (launchError != null) return reportFailure(launchError)
        val message = if (strategy.useLaunchBounds) {
            "Modo ${mode.label}: apps abiertas con LaunchBounds."
        } else {
            "Modo ${mode.label}: apps abiertas a pantalla completa."
        }
        _labState.value = _labState.value.copy(isBusy = false, message = message)
        return WindowOperationResult(true, message)
    }

    private suspend fun launchWithBoundsFallback(
        mode: ScreenMode,
        placements: List<WindowPlacement>,
        mapPackage: String,
        mediaPackage: String,
        useLaunchBounds: Boolean,
        launchMediaApp: (Rect?) -> Boolean,
    ): String? = withContext(Dispatchers.Main.immediate) {
        try {
            if (mode == ScreenMode.MULTIMEDIA) {
                val mediaPlacement = placements.firstOrNull { it.packageName == mediaPackage }
                    ?: return@withContext "No se definió el rectángulo multimedia."
                if (!launchMediaApp(mediaPlacement.bounds.takeIf { useLaunchBounds })) {
                    return@withContext "No se pudo abrir la app multimedia seleccionada."
                }
                delay(380L)
            }
            val mapPlacement = placements.firstOrNull { it.packageName == mapPackage }
            if (mapPlacement != null && !launchPackage(mapPackage, mapPlacement.bounds.takeIf { useLaunchBounds })) {
                return@withContext "Maps no está instalado o no tiene actividad de inicio."
            }
            null
        } catch (error: ActivityNotFoundException) {
            error.message ?: "No se encontró la actividad de la app."
        } catch (error: SecurityException) {
            error.message ?: "Android bloqueó el inicio de una ventana."
        }
    }

    private fun launchPackage(packageName: String, bounds: Rect?): Boolean {
        val intent = appContext.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        if (bounds == null) {
            intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK,
            )
            appContext.startActivity(intent, FreeformActivityOptions.buildFullscreenBundle())
        } else {
            intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK,
            )
            appContext.startActivity(intent, FreeformActivityOptions.buildBundle(bounds))
        }
        return true
    }

    private fun launchPackageFullscreen(packageName: String): Boolean {
        val intent = appContext.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TASK or
                Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED,
        )
        appContext.startActivity(intent, FreeformActivityOptions.buildFullscreenBundle())
        return true
    }

    private fun reportFailure(message: String): WindowOperationResult {
        _labState.value = _labState.value.copy(isBusy = false, message = message)
        return WindowOperationResult(false, message)
    }

    private suspend fun <T> withTaskQueryRateLimit(block: suspend () -> T): T {
        taskQueryMutex.lock()
        try {
            val elapsedMs = SystemClock.elapsedRealtime() - lastTaskQueryAtMs
            if (elapsedMs < 1_000L) delay(1_000L - elapsedMs)
            lastTaskQueryAtMs = SystemClock.elapsedRealtime()
            return block()
        } finally {
            taskQueryMutex.unlock()
        }
    }
}

private interface WindowModeStrategy {
    val useLaunchBounds: Boolean
    val requiresAdbResize: Boolean
}

private object LocalAdbModeStrategy : WindowModeStrategy {
    override val useLaunchBounds = true
    override val requiresAdbResize = true
}

private object LaunchBoundsModeStrategy : WindowModeStrategy {
    override val useLaunchBounds = true
    override val requiresAdbResize = false
}

private object FullscreenModeStrategy : WindowModeStrategy {
    override val useLaunchBounds = false
    override val requiresAdbResize = false
}

private object WindowModeStrategies {
    fun forSetting(strategy: WindowStrategy): WindowModeStrategy = when (strategy) {
        WindowStrategy.LOCAL_ADB -> LocalAdbModeStrategy
        WindowStrategy.LAUNCH_BOUNDS -> LaunchBoundsModeStrategy
        WindowStrategy.FULLSCREEN_FALLBACK -> FullscreenModeStrategy
    }
}

private data class WindowPlacement(
    val packageName: String,
    val bounds: Rect,
)

private object WindowLayouts {
    fun placements(
        mode: ScreenMode,
        mapPackage: String,
        mediaPackage: String,
        settings: LauncherSettings,
        measuredSlots: Map<WindowSlot, Rect>,
        displayWidthPx: Int,
        displayHeightPx: Int,
        density: Float,
    ): List<WindowPlacement> {
        val screenW = displayWidthPx.coerceAtLeast(800)
        val screenH = displayHeightPx.coerceAtLeast(480)
        val gapPx = (12f * density).roundToInt().coerceAtLeast(8)
        val content = measuredSlots[WindowSlot.CONTENT_AREA] ?: Rect(
            (gapPx * 2 + 70f * density).roundToInt(),
            (gapPx + 55f * density).roundToInt().coerceAtMost(screenH / 4),
            (screenW - gapPx).coerceAtLeast(400),
            (screenH - gapPx).coerceAtLeast(300),
        )
        val usableW = (content.width() - gapPx).coerceAtLeast(100)

        return when (mode) {
            ScreenMode.BASE -> {
                val baseMapRect = measuredSlots[WindowSlot.BASE_MAP] ?: Rect(
                    content.left,
                    content.top,
                    content.left + (usableW * (1000f / 1764f)).roundToInt(),
                    content.bottom,
                )
                listOf(WindowPlacement(mapPackage, applyOffsets(baseMapRect, settings, screenW, screenH)))
            }
            ScreenMode.MULTIMEDIA -> {
                val mediaW = (usableW * (1152f / 1764f)).roundToInt()
                val mediaRect = measuredSlots[WindowSlot.MULTI_MEDIA] ?: Rect(
                    content.left,
                    content.top,
                    content.left + mediaW,
                    content.bottom,
                )
                val mapRect = measuredSlots[WindowSlot.MULTI_MAP] ?: Rect(
                    content.left + mediaW + gapPx,
                    content.top,
                    content.right,
                    content.bottom,
                )
                listOf(
                    WindowPlacement(mediaPackage, applyOffsets(mediaRect, settings, screenW, screenH)),
                    WindowPlacement(mapPackage, applyOffsets(mapRect, settings, screenW, screenH)),
                )
            }
        }
    }

    fun boundsForPackage(
        mode: ScreenMode,
        packageName: String,
        mapPackage: String,
        mediaPackage: String,
        settings: LauncherSettings,
        measuredSlots: Map<WindowSlot, Rect>,
        displayWidthPx: Int,
        displayHeightPx: Int,
        density: Float,
    ): Rect? = placements(
        mode = mode,
        mapPackage = mapPackage,
        mediaPackage = mediaPackage,
        settings = settings,
        measuredSlots = measuredSlots,
        displayWidthPx = displayWidthPx,
        displayHeightPx = displayHeightPx,
        density = density,
    )
        .firstOrNull { it.packageName == packageName }
        ?.bounds
        ?.let { Rect(it) }

    private fun applyOffsets(rect: Rect, settings: LauncherSettings, screenW: Int, screenH: Int): Rect {
        val left = (rect.left.toLong() + settings.windowOffsetLeftPx)
            .coerceIn(0L, (screenW - 100).toLong()).toInt()
        val top = (rect.top.toLong() + settings.windowOffsetTopPx)
            .coerceIn(0L, (screenH - 100).toLong()).toInt()
        val right = (rect.right.toLong() + settings.windowOffsetRightPx)
            .coerceIn((left + 100).toLong(), screenW.toLong()).toInt()
        val bottom = (rect.bottom.toLong() + settings.windowOffsetBottomPx)
            .coerceIn((top + 100).toLong(), screenH.toLong()).toInt()
        return Rect(left, top, right, bottom)
    }
}
