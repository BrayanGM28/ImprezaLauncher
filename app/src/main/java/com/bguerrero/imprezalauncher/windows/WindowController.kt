package com.bguerrero.imprezalauncher.windows

import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Rect
import android.content.Intent
import android.os.SystemClock
import com.bguerrero.imprezalauncher.adb.AdbResizeTarget
import com.bguerrero.imprezalauncher.adb.AdbTaskInfo
import com.bguerrero.imprezalauncher.adb.LocalAdbClient
import com.bguerrero.imprezalauncher.core.ScreenMode
import com.bguerrero.imprezalauncher.data.LauncherSettings
import com.bguerrero.imprezalauncher.data.WindowStrategy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import java.io.IOException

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
)

interface WindowController {
    val labState: StateFlow<WindowLabState>

    suspend fun testAdbConnection(port: Int): WindowOperationResult
    suspend fun refreshTasks(port: Int): WindowOperationResult
    fun selectTask(taskId: Int)
    suspend fun resizeSelectedTask(
        port: Int,
        mode: ScreenMode,
        settings: LauncherSettings,
        mapPackage: String,
        mediaPackage: String,
    ): WindowOperationResult
    suspend fun applyMode(
        mode: ScreenMode,
        settings: LauncherSettings,
        mapPackage: String,
        mediaPackage: String,
        launchMediaApp: (Rect?) -> Boolean,
    ): WindowOperationResult
}

class DefaultWindowController(context: Context) : WindowController {

    private val appContext = context.applicationContext
    private val adbClient = LocalAdbClient(appContext)
    private val _labState = MutableStateFlow(WindowLabState())
    override val labState: StateFlow<WindowLabState> = _labState.asStateFlow()
    private val taskQueryMutex = Mutex()
    private var lastTaskQueryAtMs = 0L

    override suspend fun testAdbConnection(port: Int): WindowOperationResult {
        _labState.value = _labState.value.copy(isBusy = true, message = "Probando ADB local…")
        return try {
            adbClient.testConnection(port)
            val message = "ADB autorizado en 127.0.0.1:$port"
            _labState.value = _labState.value.copy(
                isBusy = false,
                adbConnected = true,
                message = message,
            )
            WindowOperationResult(true, message)
        } catch (error: IOException) {
            val message = "ADB no disponible: ${error.message ?: "sin respuesta"}"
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
            val tasks = withTaskQueryRateLimit { adbClient.listTasks(port) }
            val selected = _labState.value.selectedTaskId?.takeIf { id -> tasks.any { it.taskId == id } }
            val message = if (tasks.isEmpty()) {
                "ADB respondió; no se pudieron identificar tareas."
            } else {
                "Tareas detectadas: ${tasks.size}."
            }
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
        val bounds = WindowLayouts.boundsForPackage(
            mode = mode,
            packageName = selected.packageName,
            mapPackage = mapPackage,
            mediaPackage = mediaPackage,
            settings = settings,
        ) ?: return reportFailure("La tarea seleccionada no tiene un rectángulo para ${mode.label}.")

        _labState.value = _labState.value.copy(isBusy = true, message = "Aplicando límites ADB…")
        return try {
            val result = adbClient.resizeTask(port, selected.taskId, bounds)
            val message = "Task ${selected.taskId}: $result"
            _labState.value = _labState.value.copy(
                isBusy = false,
                adbConnected = true,
                message = message,
            )
            WindowOperationResult(true, message)
        } catch (error: IOException) {
            val message = "Falló el redimensionado: ${error.message ?: "sin respuesta"}"
            _labState.value = _labState.value.copy(
                isBusy = false,
                adbConnected = false,
                message = message,
            )
            WindowOperationResult(false, message)
        }
    }

    override suspend fun applyMode(
        mode: ScreenMode,
        settings: LauncherSettings,
        mapPackage: String,
        mediaPackage: String,
        launchMediaApp: (Rect?) -> Boolean,
    ): WindowOperationResult {
        val placements = WindowLayouts.placements(
            mode = mode,
            mapPackage = mapPackage,
            mediaPackage = mediaPackage,
            settings = settings,
        )
        val strategy = WindowModeStrategies.forSetting(settings.windowStrategy)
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
                        componentResolver = { pkg ->
                            appContext.packageManager.getLaunchIntentForPackage(pkg)?.component?.flattenToShortString()
                        },
                    )
                }
                val message = report.messages.joinToString(" · ").ifBlank {
                    "ADB no encontró tareas para redimensionar."
                }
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
                // Si ADB aún no está autorizado o conectado, informar sin secuestrar la pantalla con apps a pantalla completa
                val msg = "Autoriza ADB local en Ajustes → Diagnóstico para abrir ventanas flotantes (${error.message ?: "sin conexión"})"
                _labState.value = _labState.value.copy(
                    isBusy = false,
                    adbConnected = false,
                    message = msg,
                )
                return WindowOperationResult(false, msg)
            }
        }

        val launchError = withContext(Dispatchers.Main.immediate) {
            try {
                val mapPlacement = placements.firstOrNull { it.packageName == mapPackage }
                if (mapPlacement != null && !launchPackage(mapPackage, mapPlacement.bounds.takeIf { strategy.useLaunchBounds })) {
                    return@withContext "Maps no está instalado o no tiene actividad de inicio."
                }
                if (mode == ScreenMode.MULTIMEDIA || mode == ScreenMode.SOLO_MULTIMEDIA) {
                    val mediaPlacement = placements.firstOrNull { it.packageName == mediaPackage }
                        ?: return@withContext "No se definió el rectángulo multimedia."
                    if (!launchMediaApp(mediaPlacement.bounds.takeIf { strategy.useLaunchBounds })) {
                        return@withContext "No se pudo abrir la app multimedia seleccionada."
                    }
                }
                null
            } catch (error: ActivityNotFoundException) {
                error.message ?: "No se encontró la actividad de la app."
            } catch (error: SecurityException) {
                error.message ?: "Android bloqueó el inicio de una ventana."
            }
        }

        if (launchError != null) return reportFailure(launchError)
        val message = if (strategy.useLaunchBounds) {
            "Modo ${mode.label}: apps abiertas con LaunchBounds."
        } else {
            "Modo ${mode.label}: apps abiertas a pantalla completa."
        }
        _labState.value = _labState.value.copy(isBusy = false, message = message)
        return WindowOperationResult(true, message)
    }

    private fun launchPackage(packageName: String, bounds: Rect?): Boolean {
        val intent = appContext.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (bounds == null) {
            appContext.startActivity(intent)
        } else {
            val options = ActivityOptions.makeBasic()
                .setLaunchBounds(Rect(bounds))
                .toBundle()
            appContext.startActivity(intent, options)
        }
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
    private const val SCREEN_WIDTH_PX = 2000
    private const val SCREEN_HEIGHT_PX = 1200

    fun placements(
        mode: ScreenMode,
        mapPackage: String,
        mediaPackage: String,
        settings: LauncherSettings,
    ): List<WindowPlacement> = when (mode) {
        ScreenMode.BASE -> listOf(
            WindowPlacement(mapPackage, bounds(Rect(188, 24, 1188, 1176), settings)),
        )
        ScreenMode.MULTIMEDIA -> listOf(
            WindowPlacement(mediaPackage, bounds(Rect(188, 24, 1384, 1176), settings)),
            WindowPlacement(mapPackage, bounds(Rect(1408, 24, 1976, 1176), settings)),
        )
        ScreenMode.MAP -> listOf(
            WindowPlacement(mapPackage, bounds(Rect(188, 24, 1976, 1176), settings)),
        )
        ScreenMode.SOLO_MULTIMEDIA -> listOf(
            WindowPlacement(mediaPackage, bounds(Rect(188, 24, 1976, 1176), settings)),
        )
    }

    fun boundsForPackage(
        mode: ScreenMode,
        packageName: String,
        mapPackage: String,
        mediaPackage: String,
        settings: LauncherSettings,
    ): Rect? = placements(mode, mapPackage, mediaPackage, settings)
        .firstOrNull { it.packageName == packageName }
        ?.bounds
        ?.let { Rect(it) }

    private fun bounds(rect: Rect, settings: LauncherSettings): Rect {
        val left = (rect.left.toLong() + settings.windowOffsetLeftPx)
            .coerceIn(0L, (SCREEN_WIDTH_PX - 1).toLong()).toInt()
        val top = (rect.top.toLong() + settings.windowOffsetTopPx)
            .coerceIn(0L, (SCREEN_HEIGHT_PX - 1).toLong()).toInt()
        val right = (rect.right.toLong() + settings.windowOffsetRightPx)
            .coerceIn((left + 1).toLong(), SCREEN_WIDTH_PX.toLong()).toInt()
        val bottom = (rect.bottom.toLong() + settings.windowOffsetBottomPx)
            .coerceIn((top + 1).toLong(), SCREEN_HEIGHT_PX.toLong()).toInt()
        return Rect(left, top, right, bottom)
    }
}
