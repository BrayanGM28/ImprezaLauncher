package com.bguerrero.imprezalauncher

import android.content.Intent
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            if (!imprezaApp.consumeSuppressedHomeRestore()) {
                imprezaApp.notifyHomePressed()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        imprezaApp.mediaRepository.setUiVisible(true)
        // Mantener OBD2 conectado al cambiar a Maps/Multimedia/Ajustes; solo asegurar que esté iniciado
        imprezaApp.obdRepository.setUiVisible(true)
        imprezaApp.connectivityRepository.refresh()
        imprezaApp.maintenanceRepository.setGpsFallbackActive(true)
    }

    override fun onPause() {
        super.onPause()
        imprezaApp.mediaRepository.setUiVisible(false)
        // No cerrar el socket OBD al cambiar de pantalla; solo se pausa al apagar pantalla (LauncherForegroundService)
        imprezaApp.maintenanceRepository.setGpsFallbackActive(false)
        imprezaApp.maintenanceRepository.flushOdometer()
    }
}
