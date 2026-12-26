package com.bguerrero.imprezalauncher.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.bguerrero.imprezalauncher.data.LauncherSettings
import com.bguerrero.imprezalauncher.data.WindowStrategy
import com.bguerrero.imprezalauncher.windows.FreeformActivityOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
)

/**
 * Catálogo de aplicaciones instaladas (§3, §7.5 y §9).
 * - Oculta los launchers de fábrica (`com.android.launcher.*`) y el propio launcher.
 * - Cachea íconos escalados a 96×96 px en memoria para fluidez en el cajón y accesos.
 * - Lanza apps respetando la política de ventana por app (ventana principal / pantalla completa).
 */
class AppCatalogRepository(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()
    private val _apps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val apps: StateFlow<List<InstalledAppInfo>> = _apps.asStateFlow()

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            refresh()
        }
    }

    init {
        registerPackageReceiver()
        refresh()
    }

    fun refresh() {
        scope.launch {
            val pm = context.packageManager
            val queryIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolved = try {
                pm.queryIntentActivities(queryIntent, PackageManager.MATCH_ALL)
            } catch (_: Exception) {
                emptyList()
            }

            val collator = Collator.getInstance(Locale("es", "CO")).apply {
                strength = Collator.PRIMARY
            }

            val byPkg = linkedMapOf<String, InstalledAppInfo>()
            for (ri in resolved) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == context.packageName) continue
                if (byPkg.containsKey(pkg)) continue

                val label = try {
                    ri.loadLabel(pm).toString().trim().ifBlank { pkg }
                } catch (_: Exception) {
                    pkg
                }

                val icon = iconCache[pkg] ?: try {
                    val drawable = ri.loadIcon(pm)
                    drawableToImageBitmap(drawable, 96)?.also { iconCache[pkg] = it }
                } catch (_: Exception) {
                    null
                }

                byPkg[pkg] = InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    icon = icon,
                )
            }

            _apps.value = byPkg.values.sortedWith { a, b ->
                collator.compare(a.label, b.label)
            }
        }
    }

    fun getApp(packageName: String): InstalledAppInfo? =
        _apps.value.firstOrNull { it.packageName == packageName }

    /**
     * Lanza la app según su política de ventana:
     * - Si está marcada en [LauncherSettings.fullscreenPackages], abre a pantalla completa.
     * - Si no, aplica los límites de la ventana principal según la estrategia configurada.
     */
    fun launchApp(packageName: String, settings: LauncherSettings): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        val forceFullscreen = packageName in settings.fullscreenPackages
        val useBounds = !forceFullscreen &&
            settings.windowStrategy != WindowStrategy.FULLSCREEN_FALLBACK

        return try {
            if (useBounds) {
                val adjusted = Rect(
                    188 + settings.windowOffsetLeftPx,
                    24 + settings.windowOffsetTopPx,
                    1976 + settings.windowOffsetRightPx,
                    1176 + settings.windowOffsetBottomPx,
                )
                val opts = FreeformActivityOptions.buildBundle(adjusted)
                context.startActivity(intent, opts)
            } else {
                if (forceFullscreen) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                }
                context.startActivity(intent, FreeformActivityOptions.buildFullscreenBundle())
            }
            true
        } catch (_: Exception) {
            try {
                context.startActivity(intent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun openAppInfo(packageName: String): Boolean {
        return try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun registerPackageReceiver() {
        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            }
            context.registerReceiver(packageReceiver, filter)
        } catch (_: Exception) {
        }
    }

    private fun drawableToImageBitmap(drawable: Drawable, targetPx: Int): ImageBitmap? {
        val rawBitmap = if (drawable is BitmapDrawable && drawable.bitmap != null) {
            drawable.bitmap
        } else {
            val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: targetPx
            val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: targetPx
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bmp
        }
        val scaled = if (rawBitmap.width > targetPx || rawBitmap.height > targetPx) {
            Bitmap.createScaledBitmap(rawBitmap, targetPx, targetPx, true)
        } else {
            rawBitmap
        }
        return scaled.asImageBitmap()
    }
}
