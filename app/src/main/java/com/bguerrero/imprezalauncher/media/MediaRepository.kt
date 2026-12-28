package com.bguerrero.imprezalauncher.media

import android.app.SearchManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Rect
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.bguerrero.imprezalauncher.core.MediaSourceId
import com.bguerrero.imprezalauncher.core.MediaUiState
import com.bguerrero.imprezalauncher.core.RollingLogger
import com.bguerrero.imprezalauncher.windows.FreeformActivityOptions
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Repositorio central de control multimedia (§7.4 y §12).
 * Gestiona MediaSessionManager, selección inteligente de sesión activa,
 * caché de carátula escalada, interpolación local de progreso y acciones de Radio FM.
 */
class MediaRepository(
    private val context: Context,
    private val logger: RollingLogger? = null,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val listenerComponent = ComponentName(context, MediaListenerService::class.java)
    private val sessionManager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager

    private val _state = MutableStateFlow(MediaUiState())
    val state: StateFlow<MediaUiState> = _state.asStateFlow()

    private var preferredSource: MediaSourceId = MediaSourceId.YOUTUBE_MUSIC
    private var xuperPackage: String = "com.netxxus.vip"
    private var isUiVisible: Boolean = true
    private var isSessionsListenerRegistered: Boolean = false

    private var activeController: MediaController? = null
    private var lastArtworkKey: String? = null
    private var lastArtworkGenId: Int = -1
    private var cachedArtwork: ImageBitmap? = null
    private var progressJob: Job? = null

    private var lastShuffleCustomAction: PlaybackState.CustomAction? = null
    private var lastRepeatCustomAction: PlaybackState.CustomAction? = null

    private var anchorPositionMs: Long = 0L
    private var anchorElapsedMs: Long = 0L
    private var playbackSpeed: Float = 1f

    private var broadcastFreqText: String? = null
    private var broadcastStationText: String? = null

    private val fmBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val act = intent?.action ?: return
            val extras = intent.extras
            val summary = buildExtrasSummary(extras)
            logger?.log("RADIO", "Broadcast $act [$summary]")
            extractFmFromBundle(extras)
            if (_state.value.source == MediaSourceId.RADIO_FM) {
                publishFmOverride()
            }
        }
    }

    private val sessionsChangedListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        handleSessionsChanged(controllers.orEmpty())
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishFromController(activeController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishFromController(activeController)
        }

        override fun onSessionDestroyed() {
            detachController()
            refreshSessions()
        }
    }

    init {
        MediaListenerService.onConnectionChanged = {
            mainHandler.post { refreshSessions() }
        }
        MediaListenerService.onFmDebugEvent = { msg ->
            logger?.log("RADIO", msg)
        }
        registerFmBroadcastReceiver()
        scope.launch {
            MediaListenerService.fmFrequencyText.collect { freq ->
                if (_state.value.source == MediaSourceId.RADIO_FM && freq != null) {
                    publishFmOverride()
                }
            }
        }
        scope.launch {
            MediaListenerService.fmStationText.collect { station ->
                if (_state.value.source == MediaSourceId.RADIO_FM && !station.isNullOrBlank()) {
                    publishFmOverride()
                }
            }
        }
    }

    private fun registerFmBroadcastReceiver() {
        val actions = listOf(
            "com.android.fmradio.freq",
            "com.android.fmradio.rds",
            "com.android.fmradio.station",
            "com.android.fmradio.action.FREQ_CHANGED",
            "com.android.fmradio.PLAY_STATE",
            "com.qf.fmradio.action.FREQ",
            "com.qf.radio.INFO",
            "com.qf.action.RADIO_INFO",
            "com.qf.fm.FREQ",
            "com.tw.radio.ACTION_RADIO_STATE",
            "com.microntek.radio.report",
            "com.syu.ms.radio",
            "action.hct.radio.info",
            "com.ts.radio.INFO",
            "android.media.METADATA_CHANGED",
        )
        val filter = IntentFilter()
        actions.forEach { filter.addAction(it) }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(fmBroadcastReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                context.registerReceiver(fmBroadcastReceiver, filter)
            }
        } catch (t: Throwable) {
            logger?.log("RADIO", "No se pudo registrar receptor FM: ${t.message}")
        }
    }

    private fun buildExtrasSummary(bundle: Bundle?): String {
        if (bundle == null) return ""
        return try {
            bundle.keySet().take(12).joinToString(", ") { k ->
                @Suppress("DEPRECATION")
                "$k=${bundle.get(k)}"
            }
        } catch (_: Throwable) {
            ""
        }
    }

    private fun extractFmFromBundle(bundle: Bundle?) {
        if (bundle == null) return
        val freqCandidate = listOf("freq", "frequency", "fm_freq", "channel").firstNotNullOfOrNull { key ->
            @Suppress("DEPRECATION")
            val v = bundle.get(key)
            parseFmFrequencyValue(v)
        }
        if (freqCandidate != null) {
            broadcastFreqText = freqCandidate
        }
        val stationCandidate = listOf("rds", "ps", "station", "station_name", "name", "title", "artist")
            .firstNotNullOfOrNull { key ->
                bundle.getCharSequence(key)?.toString()?.trim()?.takeIf { it.isNotBlank() }
            }
        if (stationCandidate != null) {
            broadcastStationText = stationCandidate
        }
    }

    private fun parseFmFrequencyValue(raw: Any?): String? {
        val text = raw?.toString()?.trim().orEmpty()
        if (text.isBlank()) return null
        val num = text.replace(',', '.').toDoubleOrNull()
        val mhz = when {
            num == null -> return FM_TEXT_REGEX.find(text)?.value
            num in 87.0..108.9 -> num
            num in 870.0..1089.0 -> num / 10.0
            num in 8700.0..10890.0 -> num / 100.0
            num in 87000.0..108900.0 -> num / 1000.0
            else -> return null
        }
        return String.format(Locale.US, "%.1f MHz", mhz)
    }

    private var lastLoggedSystemRadio: String? = null

    private fun readSystemRadioFallback(): String? {
        val keys = listOf("fm_freq", "radio_freq", "qf_radio_freq", "current_radio_freq")
        for (k in keys) {
            val valStr = runCatching { Settings.System.getString(context.contentResolver, k) }.getOrNull()
            val parsed = parseFmFrequencyValue(valStr)
            if (parsed != null) return parsed
        }
        val uris = listOf(Settings.System.CONTENT_URI, Settings.Global.CONTENT_URI)
        val foundPairs = mutableListOf<String>()
        var parsedFreq: String? = null
        for (uri in uris) {
            runCatching {
                context.contentResolver.query(uri, arrayOf("name", "value"), null, null, null)?.use { c ->
                    while (c.moveToNext()) {
                        val name = c.getString(0).orEmpty()
                        val value = c.getString(1).orEmpty()
                        val lower = name.lowercase(Locale.US)
                        if (lower.contains("radio") || lower.contains("fm_") || lower.startsWith("fm")) {
                            foundPairs += "$name=$value"
                            if (parsedFreq == null) {
                                parsedFreq = parseFmFrequencyValue(value)
                            }
                        }
                    }
                }
            }
        }
        val summary = foundPairs.take(10).joinToString(", ")
        if (summary.isNotBlank() && summary != lastLoggedSystemRadio) {
            lastLoggedSystemRadio = summary
            logger?.log("RADIO", "Settings radio keys: $summary")
        }
        return parsedFreq
    }

    private fun publishFmOverride() {
        val freq = broadcastFreqText
            ?: MediaListenerService.fmFrequencyText.value
            ?: readSystemRadioFallback()
        val station = broadcastStationText ?: MediaListenerService.fmStationText.value
        val cur = _state.value
        val nextTitle = if (!freq.isNullOrBlank()) "Radio FM · $freq" else cur.title
        val nextArtist = when {
            !station.isNullOrBlank() -> station
            cur.artist.isBlank() || cur.artist == "Sintonizador de fábrica" -> "Sintonizador de fábrica"
            else -> cur.artist
        }
        if (nextTitle != cur.title || nextArtist != cur.artist) {
            _state.value = cur.copy(title = nextTitle, artist = nextArtist)
        }
    }

    fun updatePreferences(defaultSource: MediaSourceId, xuperPkg: String) {
        val prevDefault = preferredSource
        xuperPackage = xuperPkg.ifBlank { "com.netxxus.vip" }
        if (!_state.value.hasActiveSession && prevDefault != defaultSource) {
            preferredSource = defaultSource
            _state.value = _state.value.copy(
                source = defaultSource,
                canSeek = defaultSource.supportsSeek,
            )
        } else {
            preferredSource = defaultSource
        }
    }

    fun setUiVisible(visible: Boolean) {
        isUiVisible = visible
        if (visible) {
            refreshSessions()
            restartProgressLoopIfNeeded()
        } else {
            progressJob?.cancel()
            progressJob = null
        }
    }

    fun hasNotificationAccess(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners",
        ) ?: return false
        return enabled.split(':').any { entry ->
            val cn = ComponentName.unflattenFromString(entry)
            cn?.packageName == context.packageName
        }
    }

    fun refreshSessions() {
        val access = hasNotificationAccess()
        if (!access || sessionManager == null) {
            unregisterSessionsListener()
            detachController()
            _state.value = MediaUiState(
                source = preferredSource,
                title = "Sin reproducción activa",
                artist = if (access) "Abre una app multimedia" else "Concede acceso a notificaciones",
                hasActiveSession = false,
                hasNotificationAccess = access,
                canSeek = preferredSource.supportsSeek,
            )
            return
        }

        try {
            if (!isSessionsListenerRegistered) {
                sessionManager.addOnActiveSessionsChangedListener(
                    sessionsChangedListener,
                    listenerComponent,
                    mainHandler,
                )
                isSessionsListenerRegistered = true
            }
            val sessions = sessionManager.getActiveSessions(listenerComponent)
            handleSessionsChanged(sessions)
        } catch (_: SecurityException) {
            unregisterSessionsListener()
            detachController()
            _state.value = _state.value.copy(
                hasActiveSession = false,
                hasNotificationAccess = false,
            )
        } catch (_: Exception) {
            // Ignorar fallos transitorios del servicio de medios del sistema
        }
    }

    private fun unregisterSessionsListener() {
        if (isSessionsListenerRegistered && sessionManager != null) {
            try {
                sessionManager.removeOnActiveSessionsChangedListener(sessionsChangedListener)
            } catch (_: Exception) {
            }
            isSessionsListenerRegistered = false
        }
    }

    private fun handleSessionsChanged(controllers: List<MediaController>) {
        if (controllers.isEmpty()) {
            detachController()
            _state.value = MediaUiState(
                source = preferredSource,
                title = if (preferredSource == MediaSourceId.RADIO_FM) "Radio FM" else "Sin reproducción activa",
                artist = "Toca para abrir ${preferredSource.label}",
                hasActiveSession = false,
                hasNotificationAccess = hasNotificationAccess(),
                canSeek = preferredSource.supportsSeek,
            )
            return
        }

        // Prioridad (§7.4): 1) sesión reproduciendo, 2) fuente preferida, 3) primera activa
        val preferredPkg = packageForSource(preferredSource)
        val chosen = controllers.firstOrNull { isControllerPlaying(it) }
            ?: controllers.firstOrNull { it.packageName == preferredPkg }
            ?: controllers.first()

        if (activeController?.sessionToken != chosen.sessionToken) {
            detachController()
            activeController = chosen
            try {
                chosen.registerCallback(controllerCallback, mainHandler)
            } catch (_: Exception) {
            }
        }
        publishFromController(chosen)
    }

    private fun detachController() {
        progressJob?.cancel()
        progressJob = null
        activeController?.let { ctrl ->
            try {
                ctrl.unregisterCallback(controllerCallback)
            } catch (_: Exception) {
            }
        }
        activeController = null
        lastShuffleCustomAction = null
        lastRepeatCustomAction = null
    }

    private fun publishFromController(controller: MediaController?) {
        if (controller == null) return
        val pkg = controller.packageName
        val source = sourceForPackage(pkg)
        val metadata = controller.metadata
        val pb = controller.playbackState

        val isPlaying = pb?.state == PlaybackState.STATE_PLAYING || pb?.state == PlaybackState.STATE_BUFFERING
        val durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
        val actions = pb?.actions ?: 0L
        val canSeek = source.supportsSeek && durationMs > 0L && (actions and PlaybackState.ACTION_SEEK_TO != 0L)

        // Título y artista (con manejo especial para Radio FM)
        val rawTitle = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        val rawArtist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION)

        if (source == MediaSourceId.RADIO_FM) {
            extractFmFromBundle(pb?.extras)
            val metaSummary = listOfNotNull(rawTitle, rawArtist).joinToString(" | ")
            if (metaSummary.isNotBlank()) {
                logger?.log("RADIO", "MediaSession[$pkg]: $metaSummary")
            }
        }

        val fmFreq = broadcastFreqText
            ?: MediaListenerService.fmFrequencyText.value
            ?: if (source == MediaSourceId.RADIO_FM) readSystemRadioFallback() else null
        val fmStation = broadcastStationText ?: MediaListenerService.fmStationText.value
        val title = when {
            source == MediaSourceId.RADIO_FM && !fmFreq.isNullOrBlank() -> "Radio FM · $fmFreq"
            source == MediaSourceId.RADIO_FM && !rawTitle.isNullOrBlank() -> rawTitle
            source == MediaSourceId.RADIO_FM -> "Radio FM"
            !rawTitle.isNullOrBlank() -> rawTitle
            else -> source.label
        }
        val artist = when {
            source == MediaSourceId.RADIO_FM && !fmStation.isNullOrBlank() -> fmStation
            source == MediaSourceId.RADIO_FM && rawArtist.isNullOrBlank() -> "Sintonizador de fábrica"
            !rawArtist.isNullOrBlank() -> rawArtist
            else -> ""
        }

        // Cachear carátula escalada a máx. 280 px (§12), detectando carátulas tardías por generationId
        val rawArt = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val artKey = "$pkg|$title|$artist"
        val artGenId = rawArt?.generationId ?: -1
        val artBitmap = when {
            rawArt != null && (artKey != lastArtworkKey || artGenId != lastArtworkGenId || cachedArtwork == null) -> {
                val scaled = downscaleArtwork(rawArt, 280).asImageBitmap()
                lastArtworkKey = artKey
                lastArtworkGenId = artGenId
                cachedArtwork = scaled
                scaled
            }
            artKey == lastArtworkKey && cachedArtwork != null -> cachedArtwork
            else -> {
                lastArtworkKey = artKey
                lastArtworkGenId = -1
                cachedArtwork = null
                null
            }
        }

        // Acciones personalizadas (YouTube Music expone aleatorio/repetición aquí)
        val customActions = pb?.customActions.orEmpty()
        lastShuffleCustomAction = customActions.firstOrNull {
            val key = "${it.action} ${it.name}".lowercase()
            key.contains("shuffle") || key.contains("aleat")
        }
        lastRepeatCustomAction = customActions.firstOrNull {
            val key = "${it.action} ${it.name}".lowercase()
            key.contains("repeat") || key.contains("repet")
        }

        anchorPositionMs = pb?.position?.coerceAtLeast(0L) ?: 0L
        anchorElapsedMs = pb?.lastPositionUpdateTime?.takeIf { it > 0L } ?: SystemClock.elapsedRealtime()
        playbackSpeed = pb?.playbackSpeed?.takeIf { it > 0f } ?: 1f

        val computedPosMs = computeCurrentPositionMs(isPlaying, durationMs)

        _state.value = MediaUiState(
            source = source,
            title = title,
            artist = artist,
            artwork = artBitmap,
            isPlaying = isPlaying,
            positionSec = (computedPosMs / 1000L).toInt(),
            durationSec = (durationMs / 1000L).toInt(),
            canSeek = canSeek,
            shuffleOn = _state.value.shuffleOn && lastShuffleCustomAction != null,
            repeatOn = _state.value.repeatOn && lastRepeatCustomAction != null,
            hasActiveSession = true,
            hasNotificationAccess = true,
            activePackageName = pkg,
            hasShuffleAction = lastShuffleCustomAction != null,
            hasRepeatAction = lastRepeatCustomAction != null,
        )

        restartProgressLoopIfNeeded()
    }

    private fun computeCurrentPositionMs(isPlaying: Boolean, durationMs: Long): Long {
        val pos = if (isPlaying) {
            val elapsed = (SystemClock.elapsedRealtime() - anchorElapsedMs).coerceAtLeast(0L)
            anchorPositionMs + (elapsed * playbackSpeed).toLong()
        } else {
            anchorPositionMs
        }
        return if (durationMs > 0L) pos.coerceIn(0L, durationMs) else pos.coerceAtLeast(0L)
    }

    private fun restartProgressLoopIfNeeded() {
        progressJob?.cancel()
        val s = _state.value
        if (!isUiVisible || !s.isPlaying || !s.canSeek || s.durationSec <= 0) {
            progressJob = null
            return
        }
        progressJob = scope.launch {
            while (true) {
                delay(500L)
                val cur = _state.value
                if (!cur.isPlaying || !cur.canSeek || cur.durationSec <= 0) break
                val durationMs = cur.durationSec * 1000L
                val posSec = (computeCurrentPositionMs(true, durationMs) / 1000L).toInt()
                if (posSec != cur.positionSec) {
                    _state.value = cur.copy(positionSec = posSec)
                }
            }
        }
    }

    private fun downscaleArtwork(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, targetW, targetH, true)
    }

    // --- Controles de transporte ---

    fun playPause() {
        val ctrl = activeController
        if (ctrl == null) {
            launchSourceApp(preferredSource)
            return
        }
        val state = ctrl.playbackState?.state
        try {
            if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                ctrl.transportControls.pause()
            } else {
                ctrl.transportControls.play()
            }
        } catch (_: Exception) {
        }
    }

    fun skipToPrevious() {
        try {
            activeController?.transportControls?.skipToPrevious()
        } catch (_: Exception) {
        }
    }

    fun skipToNext() {
        try {
            activeController?.transportControls?.skipToNext()
        } catch (_: Exception) {
        }
    }

    fun seekTo(seconds: Int) {
        val ctrl = activeController ?: return
        val ms = seconds.coerceAtLeast(0) * 1000L
        try {
            ctrl.transportControls.seekTo(ms)
            anchorPositionMs = ms
            anchorElapsedMs = SystemClock.elapsedRealtime()
            _state.value = _state.value.copy(positionSec = seconds.coerceAtLeast(0))
        } catch (_: Exception) {
        }
    }

    fun toggleShuffle() {
        val action = lastShuffleCustomAction ?: return
        try {
            activeController?.transportControls?.sendCustomAction(action, null)
            _state.value = _state.value.copy(shuffleOn = !_state.value.shuffleOn)
        } catch (_: Exception) {
        }
    }

    fun toggleRepeat() {
        val action = lastRepeatCustomAction ?: return
        try {
            activeController?.transportControls?.sendCustomAction(action, null)
            _state.value = _state.value.copy(repeatOn = !_state.value.repeatOn)
        } catch (_: Exception) {
        }
    }

    fun selectSource(source: MediaSourceId): Boolean {
        preferredSource = source
        val pkg = packageForSource(source)

        // Si ya existe una sesión activa para esa fuente, conectarse a ella
        if (hasNotificationAccess() && sessionManager != null) {
            try {
                val existing = sessionManager.getActiveSessions(listenerComponent)
                    .firstOrNull { it.packageName == pkg }
                if (existing != null) {
                    handleSessionsChanged(listOf(existing))
                    return true
                }
            } catch (_: Exception) {
            }
        }

        // Si no tiene sesión activa, lanzar su app
        _state.value = _state.value.copy(
            source = source,
            canSeek = source.supportsSeek,
            title = source.label,
            artist = "Abriendo…",
        )
        return launchSourceApp(source)
    }

    fun openActiveSourceApp(): Boolean {
        return launchSourceApp(_state.value.source, bounds = null, forceFullscreen = true)
    }

    fun launchSourceApp(
        source: MediaSourceId,
        bounds: Rect? = null,
        forceFullscreen: Boolean = false,
    ): Boolean {
        val reuseBreakingFlags = if (forceFullscreen || bounds != null) {
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TASK or
                Intent.FLAG_ACTIVITY_MULTIPLE_TASK
        } else {
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        val explicit = componentForSource(source)
        if (explicit != null) {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = explicit
                addFlags(reuseBreakingFlags)
            }
            if (tryStart(intent, bounds, forceFullscreen)) return true
        }
        val pkg = packageForSource(source)
        val fallback = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(reuseBreakingFlags)
        }
        return fallback != null && tryStart(fallback, bounds, forceFullscreen)
    }

    /**
     * Inicia automáticamente la reproducción de YouTube Music (última cola o descargas)
     * en segundo plano sin abrir la UI encima del launcher (`MediaBrowserService`,
     * `MediaSessionManager`, broadcast widget y botón `KEYCODE_MEDIA_PLAY`).
     * Solo abre la app en pantalla si [allowForegroundLaunch] está activo explícitamente.
     */
    suspend fun autoPlayOnStartup(
        allowForegroundLaunch: Boolean = false,
        fallbackBounds: Rect? = null,
        onAfterForegroundLaunch: suspend () -> Unit = {},
    ): Boolean {
        val pkg = packageForSource(MediaSourceId.YOUTUBE_MUSIC)
        if (isPackageActivelyPlaying(pkg)) {
            logger?.log("MEDIA", "autoPlayOnStartup: YouTube Music ya está reproduciendo")
            return true
        }

        logger?.log("MEDIA", "autoPlayOnStartup: conectando servicio en segundo plano (headless) a YouTube Music")
        val browserTriggered = tryConnectMediaBrowserAndPlay(pkg)
        dispatchPlaySignalToPackage(pkg)

        repeat(4) { attempt ->
            delay(500L)
            refreshSessions()
            if (isPackageActivelyPlaying(pkg)) {
                logger?.log("MEDIA", "autoPlayOnStartup: reproducción iniciada sin abrir UI (intento #${attempt + 1}, browser=$browserTriggered)")
                return true
            }
            if (attempt == 1) {
                dispatchPlaySignalToPackage(pkg)
            }
        }

        if (!allowForegroundLaunch) {
            logger?.log("MEDIA", "autoPlayOnStartup: modo segundo plano completado sin abrir UI")
            return false
        }

        logger?.log("MEDIA", "autoPlayOnStartup: respaldo con ventana multimedia temporal")
        val launched = launchSourceApp(MediaSourceId.YOUTUBE_MUSIC, bounds = fallbackBounds, forceFullscreen = false)
        if (!launched) return false

        delay(2_800L)
        for (attempt in 0 until 5) {
            dispatchPlaySignalToPackage(pkg)
            delay(750L)
            refreshSessions()
            if (isPackageActivelyPlaying(pkg)) {
                logger?.log("MEDIA", "autoPlayOnStartup: reproducción activa en intento #${attempt + 1}; restaurando Base")
                onAfterForegroundLaunch()
                return true
            }
            if (attempt == 2) {
                tryPlayFromSearchFallback(pkg)
                delay(700L)
                refreshSessions()
                if (isPackageActivelyPlaying(pkg)) {
                    onAfterForegroundLaunch()
                    return true
                }
            }
        }

        onAfterForegroundLaunch()
        return false
    }

    private suspend fun tryConnectMediaBrowserAndPlay(packageName: String): Boolean {
        val serviceComponent = discoverMediaBrowserComponent(packageName) ?: return false
        return withContext(Dispatchers.Main.immediate) {
            withTimeoutOrNull(2_400L) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    var browserRef: MediaBrowser? = null
                    fun finish(ok: Boolean) {
                        runCatching { browserRef?.disconnect() }
                        if (cont.isActive) cont.resume(ok)
                    }
                    val callback = object : MediaBrowser.ConnectionCallback() {
                        override fun onConnected() {
                            val token = browserRef?.sessionToken
                            if (token == null) {
                                finish(false)
                                return
                            }
                            runCatching {
                                val ctrl = MediaController(context, token)
                                ctrl.transportControls.prepare()
                                ctrl.transportControls.play()
                            }
                            finish(true)
                        }

                        override fun onConnectionFailed() = finish(false)
                        override fun onConnectionSuspended() = finish(false)
                    }
                    runCatching {
                        browserRef = MediaBrowser(context, serviceComponent, callback, null)
                        browserRef?.connect()
                    }.onFailure { finish(false) }
                }
            } ?: false
        }
    }

    private fun discoverMediaBrowserComponent(packageName: String): ComponentName? {
        val intent = Intent("android.media.browse.MediaBrowserService").setPackage(packageName)
        val services = runCatching { context.packageManager.queryIntentServices(intent, 0) }.getOrNull()
        val first = services?.firstOrNull()?.serviceInfo ?: return ComponentName(
            packageName,
            "com.google.android.apps.youtube.music.mediabrowser.MusicBrowserService",
        )
        return ComponentName(first.packageName, first.name)
    }

    private fun tryPlayFromSearchFallback(packageName: String) {
        runCatching {
            val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                setPackage(packageName)
                putExtra(SearchManager.QUERY, "Mi Supermix")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun isPackageActivelyPlaying(packageName: String): Boolean {
        val curCtrl = activeController
        if (curCtrl?.packageName == packageName && isControllerPlaying(curCtrl)) {
            return true
        }
        val manager = sessionManager
        if (hasNotificationAccess() && manager != null) {
            runCatching {
                val match = manager.getActiveSessions(listenerComponent)
                    .firstOrNull { it.packageName == packageName }
                if (match != null && isControllerPlaying(match)) {
                    handleSessionsChanged(listOf(match))
                    return true
                }
            }
        }
        return false
    }

    private suspend fun dispatchPlaySignalToPackage(packageName: String) {
        val manager = sessionManager
        if (hasNotificationAccess() && manager != null) {
            runCatching {
                val ytCtrl = manager.getActiveSessions(listenerComponent)
                    .firstOrNull { it.packageName == packageName }
                ytCtrl?.transportControls?.play()
            }
        }

        if (packageName == "com.google.android.apps.youtube.music") {
            runCatching {
                val widgetPlay = Intent("com.google.android.youtube.music.pendingintent.controller_widget_play").apply {
                    setPackage(packageName)
                }
                context.sendBroadcast(widgetPlay)
            }
        }

        val downTime = SystemClock.uptimeMillis()
        val downEvent = KeyEvent(downTime, downTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY, 0)

        runCatching {
            val receivers = context.packageManager.queryBroadcastReceivers(
                Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(packageName),
                0,
            )
            for (info in receivers) {
                val ai = info.activityInfo ?: continue
                val comp = ComponentName(ai.packageName, ai.name)
                context.sendBroadcast(
                    Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                        component = comp
                        putExtra(Intent.EXTRA_KEY_EVENT, downEvent)
                    },
                )
            }
        }

        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        runCatching { audio?.dispatchMediaKeyEvent(downEvent) }
        delay(55L)
        val upTime = SystemClock.uptimeMillis()
        val upEvent = KeyEvent(downTime, upTime, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY, 0)

        runCatching {
            val receivers = context.packageManager.queryBroadcastReceivers(
                Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(packageName),
                0,
            )
            for (info in receivers) {
                val ai = info.activityInfo ?: continue
                val comp = ComponentName(ai.packageName, ai.name)
                context.sendBroadcast(
                    Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                        component = comp
                        putExtra(Intent.EXTRA_KEY_EVENT, upEvent)
                    },
                )
            }
        }
        runCatching { audio?.dispatchMediaKeyEvent(upEvent) }
    }

    fun openNotificationAccessSettings() {
        tryStart(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun tryStart(intent: Intent, bounds: Rect? = null, forceFullscreen: Boolean = false): Boolean {
        return try {
            when {
                bounds != null -> context.startActivity(intent, FreeformActivityOptions.buildBundle(bounds))
                forceFullscreen -> context.startActivity(intent, FreeformActivityOptions.buildFullscreenBundle())
                else -> context.startActivity(intent)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun isControllerPlaying(ctrl: MediaController): Boolean {
        val st = ctrl.playbackState?.state
        return st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING
    }

    fun packageForSource(source: MediaSourceId): String = when (source) {
        MediaSourceId.YOUTUBE_MUSIC -> "com.google.android.apps.youtube.music"
        MediaSourceId.YOUTUBE -> "com.google.android.youtube"
        MediaSourceId.SPOTIFY -> "com.spotify.music"
        MediaSourceId.RADIO_FM -> MediaListenerService.FM_RADIO_PACKAGE
        MediaSourceId.XUPER -> xuperPackage
        MediaSourceId.LOCAL_MUSIC -> "com.qf.musicplayer"
    }

    private fun componentForSource(source: MediaSourceId): ComponentName? = when (source) {
        MediaSourceId.YOUTUBE_MUSIC -> ComponentName(
            "com.google.android.apps.youtube.music",
            "com.google.android.apps.youtube.music.activities.MusicActivity",
        )
        MediaSourceId.YOUTUBE -> ComponentName(
            "com.google.android.youtube",
            "com.google.android.youtube.app.honeycomb.Shell\$HomeActivity",
        )
        MediaSourceId.RADIO_FM -> ComponentName(
            MediaListenerService.FM_RADIO_PACKAGE,
            "com.android.fmradio.FmMainActivity",
        )
        MediaSourceId.LOCAL_MUSIC -> ComponentName(
            "com.qf.musicplayer",
            "com.qf.musicplayer.ui.MainActivity",
        )
        MediaSourceId.SPOTIFY, MediaSourceId.XUPER -> null
    }

    private fun sourceForPackage(pkg: String): MediaSourceId = when {
        pkg == "com.google.android.apps.youtube.music" -> MediaSourceId.YOUTUBE_MUSIC
        pkg == "com.google.android.youtube" -> MediaSourceId.YOUTUBE
        pkg == "com.spotify.music" -> MediaSourceId.SPOTIFY
        pkg == MediaListenerService.FM_RADIO_PACKAGE || pkg.contains("fmradio", ignoreCase = true) -> MediaSourceId.RADIO_FM
        pkg == xuperPackage -> MediaSourceId.XUPER
        pkg == "com.qf.musicplayer" -> MediaSourceId.LOCAL_MUSIC
        else -> preferredSource
    }

    companion object {
        private val FM_TEXT_REGEX = Regex("""\b(?:8[7-9]|9\d|10[0-8])[.,]\d{1,2}\s*(?:MHz|FM)?\b""", RegexOption.IGNORE_CASE)
    }
}
