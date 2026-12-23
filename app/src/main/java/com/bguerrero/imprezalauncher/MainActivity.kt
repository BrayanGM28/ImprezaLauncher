package com.bguerrero.imprezalauncher

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bguerrero.imprezalauncher.system.LauncherForegroundService
import com.bguerrero.imprezalauncher.ui.screens.MainLauncherScreen

/**
 * Actividad principal HOME del launcher.
 * Integra ciclo de vida de medios, OBD, conectividad y odómetro/mantenimiento.
 */
class MainActivity : ComponentActivity() {

    private val imprezaApp: ImprezaApp
        get() = application as ImprezaApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            MainLauncherScreen(
                preferencesRepository = imprezaApp.preferencesRepository,
                mediaRepository = imprezaApp.mediaRepository,
                obdRepository = imprezaApp.obdRepository,
                windowController = imprezaApp.windowController,
                connectivityRepository = imprezaApp.connectivityRepository,
                maintenanceRepository = imprezaApp.maintenanceRepository,
                appCatalogRepository = imprezaApp.appCatalogRepository,
                backupManager = imprezaApp.backupManager,
                logger = imprezaApp.logger,
            )
        }
    }

    override fun onStart() {
        super.onStart()
        LauncherForegroundService.start(this)
    }

    override fun onResume() {
        super.onResume()
        imprezaApp.mediaRepository.setUiVisible(true)
        imprezaApp.obdRepository.setUiVisible(true)
        imprezaApp.connectivityRepository.refresh()
        imprezaApp.maintenanceRepository.setGpsFallbackActive(true)
    }

    override fun onPause() {
        super.onPause()
        imprezaApp.mediaRepository.setUiVisible(false)
        imprezaApp.obdRepository.setUiVisible(false)
        imprezaApp.maintenanceRepository.setGpsFallbackActive(false)
        imprezaApp.maintenanceRepository.flushOdometer()
    }
}
