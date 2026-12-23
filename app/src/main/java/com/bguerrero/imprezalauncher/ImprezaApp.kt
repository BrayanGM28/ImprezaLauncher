package com.bguerrero.imprezalauncher

import android.app.Application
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

/**
 * Aplicación principal de ImprezaLauncher.
 * Regla de rendimiento (§14): mantener onCreate mínimo; inicializar subsistemas de forma perezosa.
 */
class ImprezaApp : Application() {

    val preferencesRepository: LauncherPreferencesRepository by lazy {
        LauncherPreferencesRepository(this)
    }

    val mediaRepository: MediaRepository by lazy {
        MediaRepository(this)
    }

    val obdRepository: ObdRepository by lazy {
        ObdRepository(this)
    }

    val windowController: WindowController by lazy {
        DefaultWindowController(this)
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

    override fun onCreate() {
        super.onCreate()
        // Sin trabajo pesado en el arranque en frío.
    }
}
