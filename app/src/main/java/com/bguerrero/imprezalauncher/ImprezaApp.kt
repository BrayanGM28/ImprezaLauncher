package com.bguerrero.imprezalauncher

import android.app.Application
import android.content.Intent
import com.bguerrero.imprezalauncher.apps.AppCatalogRepository
import com.bguerrero.imprezalauncher.connectivity.ConnectivityRepository
import com.bguerrero.imprezalauncher.core.RollingLogger
import com.bguerrero.imprezalauncher.data.BackupManager
import com.bguerrero.imprezalauncher.data.LauncherPreferencesRepository
import com.bguerrero.imprezalauncher.maintenance.MaintenanceRepository
import com.bguerrero.imprezalauncher.media.MediaRepository
import com.bguerrero.imprezalauncher.obd.ObdRepository
import com.bguerrero.imprezalauncher.windows.DefaultWindowController
import com.bguerrero.imprezalauncher.windows.WindowController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.system.exitProcess

/**
 * Aplicación principal de ImprezaLauncher.
 * Regla de rendimiento (§14): mantener onCreate mínimo; inicializar subsistemas de forma perezosa.
 */
class ImprezaApp : Application() {

    val preferencesRepository: LauncherPreferencesRepository by lazy {
        LauncherPreferencesRepository(this)
    }

    val mediaRepository: MediaRepository by lazy {
        MediaRepository(this, logger)
    }

    val obdRepository: ObdRepository by lazy {
        ObdRepository(this, logger)
    }

    val windowController: WindowController by lazy {
        DefaultWindowController(this, logger)
    }

    val connectivityRepository: ConnectivityRepository by lazy {
        ConnectivityRepository(this)
    }

    val maintenanceRepository: MaintenanceRepository by lazy {
        MaintenanceRepository(this)
    }

    val appCatalogRepository: AppCatalogRepository by lazy {
        AppCatalogRepository(this)
    }

    val logger: RollingLogger by lazy {
        RollingLogger(this)
    }

    val backupManager: BackupManager by lazy {
        BackupManager(this, preferencesRepository, maintenanceRepository, logger)
    }

    private val _homeIntentCounter = MutableStateFlow(0L)
    val homeIntentCounter: StateFlow<Long> = _homeIntentCounter.asStateFlow()

    private val _screenWakeCounter = MutableStateFlow(0L)
    val screenWakeCounter: StateFlow<Long> = _screenWakeCounter.asStateFlow()

    @Volatile
    private var suppressHomeRestoreUntilMs: Long = 0L

    fun suppressNextHomeRestore(durationMs: Long = 1_500L) {
        suppressHomeRestoreUntilMs = android.os.SystemClock.elapsedRealtime() + durationMs
    }

    fun consumeSuppressedHomeRestore(): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        val suppressed = now <= suppressHomeRestoreUntilMs
        suppressHomeRestoreUntilMs = 0L
        return suppressed
    }

    fun notifyHomePressed() {
        _homeIntentCounter.value = _homeIntentCounter.value + 1L
    }

    fun notifyScreenWake() {
        _screenWakeCounter.value = _screenWakeCounter.value + 1L
    }

    override fun onCreate() {
        super.onCreate()
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            val trace = "Thread: ${thread.name}\n$sw"
            try {
                logger.log("CRASH", trace)
                val intent = Intent(this, CrashReportActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TASK or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION,
                    )
                    putExtra(CrashReportActivity.EXTRA_TRACE, trace.take(6000))
                }
                startActivity(intent)
                android.os.Process.killProcess(android.os.Process.myPid())
                exitProcess(10)
            } catch (_: Throwable) {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }
}
