package com.mystify.android

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.os.PowerManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.roundToLong
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.mystify.android.core.AppUpdater
import com.mystify.android.core.AudioQualityOption
import com.mystify.android.core.AuthProfileCache
import com.mystify.android.core.LocalExportManager
import com.mystify.android.core.LocalIsOnline
import com.mystify.android.core.LocalizedErrorMapper
import com.mystify.android.core.NetworkMonitor
import com.mystify.android.core.UpdateExperiencePolicy
import com.mystify.android.core.UpdateExperiencePrefs
import com.mystify.android.core.PlaybackRestorePolicy
import com.mystify.android.core.PlaybackStateStore
import com.mystify.android.core.SavedPlaybackState
import com.mystify.android.core.SpotifyDeepLink
import com.mystify.android.core.SpotifyLinkParser
import com.mystify.android.core.clampPersistedVolume
import com.mystify.android.core.UpdateOffer
import com.mystify.android.core.UpdateProgress
import com.mystify.android.core.COLLECTION_TRACKS_URI
import com.mystify.android.core.CatalogCard
import com.mystify.android.core.CoverShapeStyle
import com.mystify.android.core.DynamicAccentScope
import com.mystify.android.core.EqSettings
import com.mystify.android.core.LyricsProviderOption
import com.mystify.android.core.VisualizerPalette
import com.mystify.android.core.VisualizerStyle
import com.mystify.android.core.clampCoverCacheLimitMb
import com.mystify.android.core.clampLyricGlowIntensity
import com.mystify.android.core.clampLyricInactiveOpacity
import com.mystify.android.ui.components.GlassQuality
import com.mystify.android.ui.components.LocalGlassQuality
import com.mystify.android.core.HistoryStore
import com.mystify.android.core.KeystoreManager
import com.mystify.android.core.LocaleHelper
import com.mystify.android.core.clearPageDiskCache
import com.mystify.android.core.LibraryItemData
import com.mystify.android.core.LibraryPageData
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.PlayHistoryEvent
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.core.PlaylistPageData
import com.mystify.android.core.PluginStore
import com.mystify.android.core.PollStatus
import com.mystify.android.core.ProxyConfig
import com.mystify.android.core.SleepTimerMode
import com.mystify.android.core.TrackItem
import com.mystify.android.core.TransitionsSettings
import com.mystify.android.core.UserProfileInfo
import com.mystify.android.core.applyOptimisticPlayerCommand
import com.mystify.android.core.computeListeningStats
import com.mystify.android.core.computeSleepFadeGain
import com.mystify.android.core.mergeActivePluginCss
import com.mystify.android.playback.MystifyColdStartHelper
import com.mystify.android.playback.MystifyPlaybackService
import com.mystify.android.playback.NotificationLifecyclePolicy
import com.mystify.android.playback.OfflineDownloadWorker
import com.mystify.android.playback.StatsCardRenderer
import com.mystify.android.playback.currentActiveOutputDevice
import com.mystify.android.playback.observeActiveOutputDevice
import java.io.File
import com.mystify.android.ui.components.AppRoute
import com.mystify.android.ui.components.CreatePlaylistDialog
import com.mystify.android.ui.components.ExpandedNowPlayingPane
import com.mystify.android.ui.components.LiquidGlassToastOverlay
import com.mystify.android.ui.components.LiquidGlassUpdateSheet
import com.mystify.android.ui.components.LiquidGlassWhatsNewModal
import com.mystify.android.ui.components.LiquidOverlayLayer
import com.mystify.android.ui.components.defaultWhatsNewHighlights
import com.mystify.android.ui.components.LocalBackgroundBackdrop
import com.mystify.android.ui.components.LocalInsideContentBackdrop
import com.mystify.android.ui.components.LocalLiquidBackdrop
import com.mystify.android.ui.components.LocalLiquidOverlayHost
import com.mystify.android.ui.components.LocalLiquidToastHost
import com.mystify.android.ui.components.MainTab
import com.mystify.android.ui.components.MiniPlayerBar
import com.mystify.android.ui.components.MystifyBackground
import com.mystify.android.ui.components.MystifyBottomBar
import com.mystify.android.ui.components.MystifyNavigationRail
import com.mystify.android.ui.components.PendingUndo
import com.mystify.android.ui.components.SaveToPlaylistSheet
import com.mystify.android.ui.components.TrackContextMenuSheet
import com.mystify.android.ui.components.UndoBanner
import com.mystify.android.ui.components.WindowWidthClass
import com.mystify.android.ui.components.classifyWindowWidth
import com.mystify.android.ui.components.liquidBackdropSource
import com.mystify.android.ui.components.mystifyBackdropBlur
import com.mystify.android.ui.components.rememberLiquidBackdropState
import com.mystify.android.ui.components.rememberLiquidOverlayHostState
import com.mystify.android.ui.components.rememberLiquidToastHostState
import com.mystify.android.ui.screens.AccountHubScreen
import com.mystify.android.ui.screens.AiDjScreen
import com.mystify.android.ui.screens.AlbumDetailScreen
import com.mystify.android.ui.screens.ArtistDetailScreen
import com.mystify.android.ui.screens.AuthUiState
import com.mystify.android.ui.screens.CastConnectScreen
import com.mystify.android.ui.screens.FriendsActivityScreen
import com.mystify.android.ui.screens.HomeScreen
import com.mystify.android.ui.screens.LibraryScreen
import com.mystify.android.ui.screens.ListeningStatsScreen
import com.mystify.android.ui.screens.LocalFilesScreen
import com.mystify.android.ui.screens.LoginScreen
import com.mystify.android.ui.screens.OfflineDownloadsScreen
import com.mystify.android.ui.screens.PlaylistDetailScreen
import com.mystify.android.ui.screens.PluginsScreen
import com.mystify.android.ui.screens.QuickDiscoverScreen
import com.mystify.android.ui.screens.SearchScreen
import com.mystify.android.ui.screens.SettingsHubScreen
import com.mystify.android.ui.screens.ShowDetailScreen
import com.mystify.android.ui.screens.StageScreen
import com.mystify.android.ui.screens.ThemeStudioScreen
import com.mystify.android.ui.screens.WhatsNewScreen
import com.mystify.android.ui.screens.computeNextStageProgress
import com.mystify.android.ui.screens.computeStageContainerExpandMorph
import com.mystify.android.ui.screens.computeStageDropletMorph
import com.mystify.android.ui.screens.computeStageSwipeDismissVisual
import com.mystify.android.ui.screens.computeStageTransitionAlpha
import com.mystify.android.ui.screens.resolveStageSettleTarget
import kotlin.math.abs
import kotlin.math.roundToInt
import com.mystify.android.ui.theme.ExtractedCoverPalette
import com.mystify.android.ui.theme.MystifyPreset
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.MystifySprings
import com.mystify.android.ui.theme.MystifyTheme
import com.mystify.android.ui.theme.extractCoverPaletteFromUrl
import com.mystify.android.ui.theme.fallbackCoverPaletteFromRgb
import com.mystify.android.ui.theme.findGalleryTheme
import com.mystify.android.ui.theme.parseCssTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

private data class MenuContext(
    val track: TrackItem,
    val playlist: PlaylistPageData? = null,
)

private class BoundsRectRef(
    var left: Float = 0f,
    var top: Float = 0f,
    var width: Float = 0f,
    var height: Float = 0f,
)

private class OffsetWindowRef(
    var x: Float = 0f,
    var y: Float = 0f,
)

/**
 * Pure adaptive snapshot polling cadence returning `(pollDelayMs, minPositionEmitDeltaMs)`
 * so lyrics stay silky-accurate inside Stage while browse screens stay ultra-light on low-end phones.
 */
fun computeSnapshotPollCadence(
    stageOpen: Boolean,
    isPlayingOrLoading: Boolean,
    quality: GlassQuality,
): Pair<Long, Long> = when {
    stageOpen && isPlayingOrLoading -> 80L to 0L
    !stageOpen && isPlayingOrLoading && quality == GlassQuality.HIGH -> 250L to 450L
    !stageOpen && isPlayingOrLoading -> 400L to 900L
    else -> 1000L to 0L
}

class MainActivity : ComponentActivity() {
    @Volatile
    private var latestSnapshotForSave: PlayerSnapshot = PlayerSnapshot()
    @Volatile
    private var hasLiveEngineSnapshot: Boolean = false
    private val resumeSurfaceEpochState = mutableIntStateOf(0)
    private val pendingDeepLinkState = mutableStateOf<SpotifyDeepLink?>(null)

    override fun onStart() {
        super.onStart()
        resumeSurfaceEpochState.intValue += 1
    }

    override fun onStop() {
        super.onStop()
        if (hasLiveEngineSnapshot && latestSnapshotForSave.hasTrack) {
            PlaybackStateStore.save(applicationContext, latestSnapshotForSave, force = true)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        resumeSurfaceEpochState.intValue += 1
        val parsed = SpotifyLinkParser.parse(intent.dataString)
        if (parsed != null) {
            pendingDeepLinkState.value = parsed
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        SpotifyLinkParser.parse(intent?.dataString)?.let { pendingDeepLinkState.value = it }

        val prefs = getSharedPreferences("mystify_ui_prefs", Context.MODE_PRIVATE)
        val pluginStoreFile = File(applicationContext.filesDir, "plugins.json")
        if (!prefs.getBoolean("defaults_v097_applied", false)) {
            prefs.edit()
                .putString("preset_id", "midnight")
                .putFloat("glass_opacity", 0.40f)
                .putString("glass_quality", GlassQuality.REDUCED.id)
                .putBoolean("defaults_v097_applied", true)
                .apply()
            val migrateStore = com.mystify.android.core.PluginStore(pluginStoreFile)
            val existing = migrateStore.load()
            val migrated = existing.map { p ->
                if (p.builtIn) {
                    p.copy(enabled = p.id == "amoled-pure" || p.id == "high-contrast-rim")
                } else {
                    p
                }
            }
            migrateStore.save(migrated)
        }
        val initialSkin = if (prefs.getString("skin", "glass") == "flat") {
            MystifySkin.MYSTIFY_FLAT
        } else {
            MystifySkin.LIQUID_GLASS
        }
        val initialPreset = prefs.getString("preset_id", "midnight")
        val initialGalleryId = prefs.getString("gallery_theme_id", null)
        val initialCustomCss = prefs.getString("custom_css", "").orEmpty()
        val initialGlassOpacity = prefs.getFloat("glass_opacity", 0.40f).coerceIn(0.4f, 1.4f)
        val initialGlassQuality = GlassQuality.fromId(prefs.getString("glass_quality", GlassQuality.REDUCED.id))
        val initialCoverCacheLimitMb = clampCoverCacheLimitMb(prefs.getInt("cover_cache_limit_mb", 100))
        val initialLanguageTag = prefs.getString("app_language", "").orEmpty()
        val initialDynamicAccent = prefs.getBoolean("dynamic_accent", true)
        val initialDynamicAccentScope = DynamicAccentScope.fromId(prefs.getString("dynamic_accent_scope", null))
        val initialCoverShapeStyle = CoverShapeStyle.fromId(prefs.getString("cover_shape_style", null))
        val initialCanvasEnabled = prefs.getBoolean("canvas_enabled", true)
        val initialVisualizerEnabled = prefs.getBoolean("visualizer_enabled", true)
        val initialVisualizerStyle = VisualizerStyle.fromId(prefs.getString("visualizer_style", null))
        val initialVisualizerPalette = VisualizerPalette.fromId(prefs.getString("visualizer_palette", null))
        val initialPerDeviceEq = prefs.getBoolean("per_device_eq", true)
        val initialTransitions = TransitionsSettings.parse(prefs.getString("transitions_json", null))
        val initialDevice = currentActiveOutputDevice(applicationContext)
        val initialEqKey = if (initialPerDeviceEq) "eq_device_${initialDevice.key}" else "eq_default"
        val initialEq = EqSettings.parse(prefs.getString(initialEqKey, prefs.getString("eq_default", null)))
        val initialFurigana = prefs.getBoolean("lyrics_furigana", true)
        val initialRomanization = prefs.getBoolean("lyrics_romanization", true)
        val initialLibraryGrid = prefs.getBoolean("library_grid_mode", false)
        val initialPrivateSession = prefs.getBoolean("private_session", false)
        val initialHideLyricsToolbar = prefs.getBoolean("hide_lyrics_toolbar", false)
        val initialKeepQueueOnSwitch = prefs.getBoolean("keep_queue_on_switch", false)
        val initialLyricsProvider = LyricsProviderOption.fromId(prefs.getString("lyrics_provider", null))
        val initialLyricInactiveOpacity = clampLyricInactiveOpacity(prefs.getFloat("lyric_inactive_opacity", 0.55f))
        val initialLyricGlowIntensity = clampLyricGlowIntensity(prefs.getFloat("lyric_glow_intensity", 0.75f))
        val coreVersion = MystifyNative.coreVersion()

        setContent {
            var activeSkin by remember { mutableStateOf(initialSkin) }
            var selectedPresetId by remember { mutableStateOf(initialPreset) }
            var selectedGalleryId by remember { mutableStateOf(initialGalleryId) }
            var customCss by remember { mutableStateOf(initialCustomCss) }
            var glassOpacity by remember { mutableFloatStateOf(initialGlassOpacity) }
            var glassQuality by remember { mutableStateOf(initialGlassQuality) }
            var coverCacheLimitMb by remember { mutableIntStateOf(initialCoverCacheLimitMb) }
            var activeLanguageTag by remember { mutableStateOf(initialLanguageTag) }
            val pluginStore = remember { PluginStore(pluginStoreFile) }
            var plugins by remember { mutableStateOf<List<com.mystify.android.core.MystifyPlugin>>(emptyList()) }
            LaunchedEffect(Unit) {
                plugins = withContext(Dispatchers.IO) { pluginStore.load() }
            }
            var dynamicAccentEnabled by remember { mutableStateOf(initialDynamicAccent) }
            var dynamicAccentScope by remember { mutableStateOf(initialDynamicAccentScope) }
            var coverShapeStyle by remember { mutableStateOf(initialCoverShapeStyle) }
            var canvasEnabled by remember { mutableStateOf(initialCanvasEnabled) }
            var visualizerEnabled by remember { mutableStateOf(initialVisualizerEnabled) }
            var visualizerStyle by remember { mutableStateOf(initialVisualizerStyle) }
            var visualizerPalette by remember { mutableStateOf(initialVisualizerPalette) }
            var perDeviceEqEnabled by remember { mutableStateOf(initialPerDeviceEq) }
            var eqSettings by remember { mutableStateOf(initialEq) }
            var appliedPreampDb by remember { mutableFloatStateOf(0f) }
            var eqCurveDb by remember { mutableStateOf(List(32) { 0f }) }
            var transitionsSettings by remember { mutableStateOf(initialTransitions) }
            var sleepTimer by remember { mutableStateOf<SleepTimerMode>(SleepTimerMode.Off) }
            var showFurigana by remember { mutableStateOf(initialFurigana) }
            var showRomanization by remember { mutableStateOf(initialRomanization) }
            var libraryGridMode by remember { mutableStateOf(initialLibraryGrid) }
            var privateSessionEnabled by remember { mutableStateOf(initialPrivateSession) }
            var hideLyricsToolbar by remember { mutableStateOf(initialHideLyricsToolbar) }
            var keepQueueOnSwitch by remember { mutableStateOf(initialKeepQueueOnSwitch) }
            var lyricsProvider by remember { mutableStateOf(initialLyricsProvider) }
            var lyricInactiveOpacity by remember { mutableFloatStateOf(initialLyricInactiveOpacity) }
            var lyricGlowIntensity by remember { mutableFloatStateOf(initialLyricGlowIntensity) }
            val powerManager = remember { getSystemService(Context.POWER_SERVICE) as? PowerManager }
            val reduceMotion = powerManager?.isPowerSaveMode == true
            val activePreset = MystifyPreset.find(selectedPresetId)
            val activeDeviceFlow = remember { observeActiveOutputDevice(applicationContext) }
            val activeDevice by activeDeviceFlow.collectAsState(initial = initialDevice)
            val historyStore = remember { HistoryStore(File(applicationContext.filesDir, "listening_history.json")) }
            var historyEvents by remember { mutableStateOf<List<PlayHistoryEvent>>(emptyList()) }
            var lastRecordedUri by remember { mutableStateOf("") }
            LaunchedEffect(Unit) {
                historyEvents = withContext(Dispatchers.IO) { historyStore.load() }
            }

            var authState by remember { mutableStateOf<AuthUiState>(AuthUiState.Checking) }
            var signedInProfile by remember { mutableStateOf(AuthProfileCache.load(applicationContext)) }
            var sessionReady by remember { mutableStateOf(false) }
            var proxyConfig by remember { mutableStateOf(ProxyConfig()) }
            var pairingJob by remember { mutableStateOf<Job?>(null) }

            var activeTab by remember { mutableStateOf(MainTab.HOME) }
            var navStack by remember { mutableStateOf<List<AppRoute>>(emptyList()) }
            var libraryData by remember { mutableStateOf<LibraryPageData?>(null) }
            var libraryLoading by remember { mutableStateOf(false) }
            var playlistRefreshCounter by remember { mutableIntStateOf(0) }

            val initialSavedVolume = remember { PlaybackStateStore.loadVolume(applicationContext) }
            var snapshot by remember {
                val restored = PlaybackRestorePolicy.resolveInitialRestoredSnapshot(
                    saved = PlaybackStateStore.loadFresh(applicationContext),
                    volume = initialSavedVolume,
                )
                latestSnapshotForSave = restored
                mutableStateOf(restored)
            }
            var audioQuality by remember { mutableStateOf(AudioQualityOption.AUTO) }
            var stageOpen by remember { mutableStateOf(false) }
            var stageDragging by remember { mutableStateOf(false) }
            var dragProgressLive by remember { mutableFloatStateOf(0f) }
            val stageProgress = remember { Animatable(0f) }
            var rootWidthPx by remember { mutableFloatStateOf(1f) }
            var rootHeightPx by remember { mutableFloatStateOf(1f) }
            val rootWindowOffsetRef = remember { OffsetWindowRef() }
            val miniBoundsRef = remember { BoundsRectRef() }
            val stageCornerShapes = remember {
                listOf(0, 6, 12, 18, 24, 30, 34, 38, 42).map { RoundedCornerShape(it.dp) }
            }
            var currentLyricsOffsetMs by remember { mutableLongStateOf(0L) }
            var updateOffer by remember { mutableStateOf<UpdateOffer?>(null) }
            var showUpdateSheet by remember { mutableStateOf(false) }
            var showWhatsNewModal by remember {
                mutableStateOf(
                    UpdateExperiencePolicy.shouldShowWhatsNew(
                        currentVersionCode = BuildConfig.VERSION_CODE,
                        lastSeenVersionCode = UpdateExperiencePrefs.getLastSeenVersionCode(applicationContext),
                    )
                )
            }
            val networkMonitor = remember { NetworkMonitor(applicationContext) }
            val isOnline by networkMonitor.isOnline.collectAsState()
            var prevOnline by remember { mutableStateOf(isOnline) }
            androidx.compose.runtime.DisposableEffect(networkMonitor) {
                onDispose { networkMonitor.close() }
            }
            var updateChecking by remember { mutableStateOf(false) }
            var updateDownloading by remember { mutableStateOf(false) }
            var updateProgress by remember { mutableStateOf<UpdateProgress?>(null) }
            var readyUpdateApk by remember { mutableStateOf<File?>(null) }
            var updateError by remember { mutableStateOf<String?>(null) }

            val activeTrackUri by remember { derivedStateOf { snapshot.nowPlaying?.uri.orEmpty() } }
            val activeArtUrl by remember { derivedStateOf { snapshot.nowPlaying?.artUrl.orEmpty() } }
            val activeTrackRawColor by remember { derivedStateOf { snapshot.nowPlaying?.color } }
            val hasTrack by remember { derivedStateOf { snapshot.hasTrack } }
            val isSnapshotPlaying by remember { derivedStateOf { snapshot.playing } }
            val isStageCovering by remember {
                derivedStateOf { (if (stageDragging) dragProgressLive else stageProgress.value) > 0.995f }
            }
            val isStageTransitioning by remember {
                derivedStateOf {
                    val p = if (stageDragging) dragProgressLive else stageProgress.value
                    stageDragging || (p > 0.005f && p < 0.995f)
                }
            }
            val isStageMounted by remember {
                derivedStateOf {
                    val p = if (stageDragging) dragProgressLive else stageProgress.value
                    hasTrack && (stageOpen || stageDragging || p > 0.002f)
                }
            }
            var extractedCoverPalette by remember { mutableStateOf<ExtractedCoverPalette?>(null) }

            LaunchedEffect(activeArtUrl, activeTrackRawColor, dynamicAccentEnabled) {
                if (!dynamicAccentEnabled) {
                    extractedCoverPalette = null
                    return@LaunchedEffect
                }
                if (activeArtUrl.isEmpty()) {
                    extractedCoverPalette = activeTrackRawColor?.let(::fallbackCoverPaletteFromRgb)
                    return@LaunchedEffect
                }
                activeTrackRawColor?.let {
                    if (extractedCoverPalette == null) {
                        extractedCoverPalette = fallbackCoverPaletteFromRgb(it)
                    }
                }
                val smart = extractCoverPaletteFromUrl(applicationContext, activeArtUrl)
                extractedCoverPalette = smart ?: activeTrackRawColor?.let(::fallbackCoverPaletteFromRgb)
            }
            LaunchedEffect(activeTrackUri) {
                currentLyricsOffsetMs = if (activeTrackUri.isNotEmpty()) {
                    prefs.getLong("lyrics_offset_$activeTrackUri", 0L).coerceIn(-5000L, 5000L)
                } else {
                    0L
                }
            }

            // Record listening history once a track plays continuously for 15 seconds (paused in Private Session).
            LaunchedEffect(activeTrackUri, isSnapshotPlaying, privateSessionEnabled) {
                val track = snapshot.nowPlaying ?: return@LaunchedEffect
                if (privateSessionEnabled || !isSnapshotPlaying || track.uri.isEmpty() || track.uri == lastRecordedUri) return@LaunchedEffect
                delay(15_000L)
                if (privateSessionEnabled) return@LaunchedEffect
                lastRecordedUri = track.uri
                val event = PlayHistoryEvent(
                    trackUri = track.uri,
                    title = track.title,
                    artist = track.artists,
                    album = track.album,
                    artUrl = track.artUrl,
                    durationMs = track.durationMs,
                    playedAtMs = System.currentTimeMillis(),
                )
                historyEvents = withContext(Dispatchers.IO) { historyStore.record(event) }
            }

            // Keep Spotify Connect private session flag, keep-queue, lyrics provider, and persisted volume synchronized.
            LaunchedEffect(sessionReady, privateSessionEnabled) {
                if (sessionReady) {
                    MystifyNative.setPrivateSession(privateSessionEnabled)
                }
            }
            LaunchedEffect(sessionReady, keepQueueOnSwitch) {
                if (sessionReady) {
                    MystifyNative.playerCommand("keep_queue", if (keepQueueOnSwitch) 1L else 0L)
                }
            }
            LaunchedEffect(sessionReady, lyricsProvider) {
                if (sessionReady) {
                    MystifyNative.setLyricsProvider(lyricsProvider.id)
                }
            }
            LaunchedEffect(sessionReady) {
                if (sessionReady) {
                    val savedVol = PlaybackStateStore.loadVolume(applicationContext)
                    MystifyNative.playerCommand("volume", (savedVol * 1000f).roundToLong())
                    if (!snapshot.remoteActive) {
                        snapshot = snapshot.copy(volume = savedVol)
                    }
                }
            }

            // Context menu, playlist dialogs & optimistic state
            val savedStates = remember { mutableStateMapOf<String, Boolean>() }
            val removedPlaylistUids = remember { mutableStateMapOf<String, Set<String>>() }
            var activeMenu by remember { mutableStateOf<MenuContext?>(null) }
            var trackForPlaylistSheet by remember { mutableStateOf<TrackItem?>(null) }
            var batchUrisForPlaylistSheet by remember { mutableStateOf<List<String>>(emptyList()) }
            var showCreatePlaylistDialog by remember { mutableStateOf(false) }
            var pendingTrackAfterCreate by remember { mutableStateOf<TrackItem?>(null) }

            var pendingUndo by remember { mutableStateOf<PendingUndo?>(null) }
            var undoSeq by remember { mutableLongStateOf(0L) }
            var undoJob by remember { mutableStateOf<Job?>(null) }

            val scope = rememberCoroutineScope()
            val rootOverlayHost = rememberLiquidOverlayHostState()
            val rootToastHost = rememberLiquidToastHostState()
            var stageAnimJob by remember { mutableStateOf<Job?>(null) }

            fun openStageSmoothly() {
                if (!hasTrack) return
                stageAnimJob?.cancel()
                dragProgressLive = 1f
                stageDragging = false
                stageOpen = true
                stageAnimJob = scope.launch {
                    stageProgress.animateTo(1f, MystifySprings.droplet())
                }
            }

            fun dismissStageSmoothly() {
                stageAnimJob?.cancel()
                dragProgressLive = 0f
                stageDragging = false
                stageOpen = false
                stageAnimJob = scope.launch {
                    stageProgress.animateTo(0f, MystifySprings.droplet())
                }
            }

            fun setPrivateSession(enabled: Boolean) {
                privateSessionEnabled = enabled
                prefs.edit().putBoolean("private_session", enabled).apply()
                scope.launch {
                    MystifyNative.setPrivateSession(enabled)
                }
            }

            LaunchedEffect(stageOpen, hasTrack) {
                if (!hasTrack) {
                    stageAnimJob?.cancel()
                    stageOpen = false
                    stageDragging = false
                    dragProgressLive = 0f
                    stageProgress.snapTo(0f)
                    return@LaunchedEffect
                }
                if (!stageDragging && stageAnimJob?.isActive != true) {
                    dragProgressLive = if (stageOpen) 1f else 0f
                    stageProgress.animateTo(
                        targetValue = if (stageOpen) 1f else 0f,
                        animationSpec = MystifySprings.droplet(),
                    )
                }
            }

            fun applyAndPersistEq(next: EqSettings, deviceKey: String = activeDevice.key) {
                eqSettings = next
                val raw = next.toJson()
                val editor = prefs.edit().putString("eq_default", raw)
                if (perDeviceEqEnabled) {
                    editor.putString("eq_device_$deviceKey", raw)
                }
                editor.apply()
                scope.launch {
                    val res = MystifyNative.configureEq(next)
                    if (res.ok) {
                        appliedPreampDb = res.appliedPreampDb
                        eqCurveDb = res.curveDb
                    }
                }
            }

            fun applyAndPersistTransitions(next: TransitionsSettings) {
                transitionsSettings = next
                prefs.edit().putString("transitions_json", next.toJson()).apply()
                scope.launch {
                    MystifyNative.setTransitions(next)
                }
            }

            // Auto-switch EQ profile when active audio output changes (Bluetooth/USB/Wired/Speaker).
            LaunchedEffect(activeDevice.key, perDeviceEqEnabled, signedInProfile != null) {
                if (signedInProfile == null) return@LaunchedEffect
                val raw = if (perDeviceEqEnabled) {
                    prefs.getString("eq_device_${activeDevice.key}", prefs.getString("eq_default", null))
                } else {
                    prefs.getString("eq_default", null)
                }
                val loaded = EqSettings.parse(raw)
                eqSettings = loaded
                val res = MystifyNative.configureEq(loaded)
                if (res.ok) {
                    appliedPreampDb = res.appliedPreampDb
                    eqCurveDb = res.curveDb
                }
                MystifyNative.setTransitions(transitionsSettings)
            }

            // Sleep timer scheduler with smooth 20s cosine fade-out.
            LaunchedEffect(sleepTimer, activeTrackUri) {
                when (val mode = sleepTimer) {
                    SleepTimerMode.Off -> {
                        MystifyNative.playerCommand("sleep_at_end", 0L)
                        MystifyNative.playerCommand("sleep_gain", 1000L)
                    }
                    is SleepTimerMode.EndOfTrack -> {
                        MystifyNative.playerCommand("sleep_at_end", 1L)
                        if (activeTrackUri.isNotEmpty() && activeTrackUri != mode.targetUri) {
                            MystifyNative.playerCommand("pause", 0L)
                            MystifyNative.playerCommand("sleep_at_end", 0L)
                            sleepTimer = SleepTimerMode.Off
                        }
                    }
                    is SleepTimerMode.Countdown -> {
                        MystifyNative.playerCommand("sleep_at_end", 0L)
                        val fadeWindowMs = mode.fadeOutSecs * 1000L
                        while (isActive) {
                            val remaining = mode.endAtMs - System.currentTimeMillis()
                            if (remaining <= 0L) {
                                MystifyNative.playerCommand("pause", 0L)
                                MystifyNative.playerCommand("sleep_gain", 1000L)
                                sleepTimer = SleepTimerMode.Off
                                break
                            }
                            val gain = computeSleepFadeGain(remaining, fadeWindowMs)
                            MystifyNative.playerCommand("sleep_gain", (gain * 1000f).toLong().coerceIn(0L, 1000L))
                            delay(500L)
                        }
                    }
                }
            }

            fun showToast(msg: String) {
                rootToastHost.show(msg)
            }

            fun persistAppearance(skin: MystifySkin, presetId: String?, dynAccent: Boolean) {
                prefs.edit()
                    .putString("skin", if (skin == MystifySkin.MYSTIFY_FLAT) "flat" else "glass")
                    .putString("preset_id", presetId)
                    .putBoolean("dynamic_accent", dynAccent)
                    .apply()
            }

            fun showUndo(message: String, onUndo: () -> Unit) {
                undoJob?.cancel()
                val id = ++undoSeq
                pendingUndo = PendingUndo(
                    id = id,
                    message = message,
                    secondsLeft = 30,
                    onUndo = {
                        undoJob?.cancel()
                        pendingUndo = null
                        onUndo()
                    },
                )
                undoJob = scope.launch {
                    for (sec in 29 downTo 1) {
                        delay(1000L)
                        val cur = pendingUndo
                        if (cur == null || cur.id != id) return@launch
                        pendingUndo = cur.copy(secondsLeft = sec)
                    }
                    delay(1000L)
                    if (pendingUndo?.id == id) pendingUndo = null
                }
            }

            fun localizeErr(raw: String?): String =
                LocalizedErrorMapper.localizeError(this@MainActivity, raw, isOnline)

            fun loadLibrary(allowCache: Boolean) {
                scope.launch {
                    if (allowCache || !isOnline) {
                        val cached = MystifyNative.loadLibrary(useCache = true)
                        if (cached.ok) libraryData = cached
                    }
                    if (!isOnline) {
                        libraryLoading = false
                        return@launch
                    }
                    libraryLoading = true
                    val fresh = MystifyNative.loadLibrary(useCache = false)
                    if (fresh.ok || libraryData == null) libraryData = fresh
                    libraryLoading = false
                }
            }

            fun ensureSavedChecked(uri: String) {
                if (uri.isEmpty() || savedStates.containsKey(uri)) return
                scope.launch {
                    val res = MystifyNative.areInLibrary(listOf(uri))
                    if (res.ok) {
                        res.saved.forEach { (k, v) -> savedStates[k] = v }
                    }
                }
            }

            fun toggleSaved(uri: String, label: String, wantSaved: Boolean, isArtist: Boolean = false) {
                val previous = savedStates[uri] ?: !wantSaved
                savedStates[uri] = wantSaved
                scope.launch {
                    val res = MystifyNative.setSaved(listOf(uri), wantSaved)
                    if (!res.ok) {
                        savedStates[uri] = previous
                        showToast(getString(R.string.toast_action_failed, localizeErr(res.error)))
                    } else {
                        loadLibrary(allowCache = false)
                        if (wantSaved) {
                            showToast(getString(R.string.toast_saved))
                        } else {
                            val msg = if (isArtist) {
                                getString(R.string.undo_unfollowed, label)
                            } else {
                                getString(R.string.undo_unsaved_item, label)
                            }
                            showUndo(msg) {
                                savedStates[uri] = true
                                scope.launch {
                                    val undoRes = MystifyNative.setSaved(listOf(uri), true)
                                    if (undoRes.ok) {
                                        loadLibrary(allowCache = false)
                                        showToast(getString(R.string.undo_restored))
                                    } else {
                                        savedStates[uri] = false
                                        showToast(getString(R.string.toast_action_failed, localizeErr(undoRes.error)))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            fun removeTrackOptimistic(playlist: PlaylistPageData, track: TrackItem) {
                val uid = track.uid ?: return
                val curRemoved = removedPlaylistUids[playlist.uri].orEmpty()
                removedPlaylistUids[playlist.uri] = curRemoved + uid
                scope.launch {
                    val res = MystifyNative.removeFromPlaylist(playlist.uri, listOf(uid))
                    if (!res.ok) {
                        removedPlaylistUids[playlist.uri] = removedPlaylistUids[playlist.uri].orEmpty() - uid
                        showToast(getString(R.string.toast_action_failed, localizeErr(res.error)))
                    } else {
                        showUndo(getString(R.string.undo_removed_track, track.title)) {
                            scope.launch {
                                val undoRes = MystifyNative.addToPlaylist(playlist.uri, listOf(track.uri))
                                if (undoRes.ok) {
                                    removedPlaylistUids[playlist.uri] = removedPlaylistUids[playlist.uri].orEmpty() - uid
                                    playlistRefreshCounter++
                                    showToast(getString(R.string.undo_restored))
                                } else {
                                    showToast(getString(R.string.toast_action_failed, localizeErr(undoRes.error)))
                                }
                            }
                        }
                    }
                }
            }

            fun removeTracksBatchOptimistic(playlist: PlaylistPageData, tracks: List<TrackItem>) {
                val uids = tracks.mapNotNull { it.uid }.distinct()
                val uris = tracks.map { it.uri }
                if (uids.isEmpty()) return
                val curRemoved = removedPlaylistUids[playlist.uri].orEmpty()
                removedPlaylistUids[playlist.uri] = curRemoved + uids
                scope.launch {
                    val res = MystifyNative.removeFromPlaylist(playlist.uri, uids)
                    if (!res.ok) {
                        removedPlaylistUids[playlist.uri] = removedPlaylistUids[playlist.uri].orEmpty() - uids.toSet()
                        showToast(getString(R.string.toast_action_failed, localizeErr(res.error)))
                    } else {
                        showUndo(getString(R.string.undo_removed_tracks_count, uids.size)) {
                            scope.launch {
                                val undoRes = MystifyNative.addToPlaylist(playlist.uri, uris)
                                if (undoRes.ok) {
                                    removedPlaylistUids[playlist.uri] = removedPlaylistUids[playlist.uri].orEmpty() - uids.toSet()
                                    playlistRefreshCounter++
                                    showToast(getString(R.string.undo_restored))
                                } else {
                                    showToast(getString(R.string.toast_action_failed, localizeErr(undoRes.error)))
                                }
                            }
                        }
                    }
                }
            }

            fun openRoute(route: AppRoute) {
                navStack = navStack + route
            }

            fun openCard(card: CatalogCard) {
                when {
                    card.uri.startsWith("spotify:album:") || card.kind == "album" ->
                        openRoute(AppRoute.Album(card.uri, card.title))
                    card.uri.startsWith("spotify:playlist:") || card.kind == "playlist" ->
                        openRoute(AppRoute.Playlist(card.uri, card.title))
                    card.uri.startsWith("spotify:artist:") || card.kind == "artist" ->
                        openRoute(AppRoute.Artist(card.uri, card.title))
                    card.uri.startsWith("spotify:show:") || card.uri.startsWith("spotify:audiobook:") ->
                        openRoute(AppRoute.Show(card.uri, card.title))
                    card.track != null || card.uri.startsWith("spotify:track:") || card.uri.startsWith("spotify:episode:") -> {
                        val targetTrack = card.track
                        val targetUri = targetTrack?.uri ?: card.uri
                        snapshot = snapshot.copy(
                            hasTrack = if (targetTrack != null) true else snapshot.hasTrack,
                            nowPlaying = targetTrack ?: snapshot.nowPlaying,
                            audioLoading = true,
                            playing = true,
                            paused = false,
                        )
                        scope.launch {
                            val res = MystifyNative.playTrackUri(targetUri)
                            MystifyPlaybackService.ensureActiveForPlayback(applicationContext)
                            if (!res.ok) {
                                showToast(getString(R.string.toast_action_failed, localizeErr(res.error)))
                            }
                            val refreshed = MystifyNative.playerSnapshot()
                            if (refreshed.hasTrack) hasLiveEngineSnapshot = true
                            if (refreshed != snapshot) snapshot = refreshed
                        }
                    }
                }
            }

            fun openLibraryItem(item: LibraryItemData) {
                when (item.kind) {
                    "liked_songs" -> openRoute(AppRoute.Playlist(COLLECTION_TRACKS_URI, getString(R.string.liked_songs_title)))
                    "album" -> openRoute(AppRoute.Album(item.uri, item.name))
                    "playlist" -> openRoute(AppRoute.Playlist(item.uri, item.name))
                    "artist" -> openRoute(AppRoute.Artist(item.uri, item.name))
                    "show", "audiobook" -> openRoute(AppRoute.Show(item.uri, item.name))
                }
            }

            fun dispatchPlayerCommand(action: String, value: Long = 0L) {
                val current = snapshot
                val prevPlaying = current.playing
                val prevShuffle = current.shuffle
                val prevRepeat = current.repeat
                snapshot = applyOptimisticPlayerCommand(current, action, value)
                if (!current.remoteActive) {
                    latestSnapshotForSave = snapshot
                    if (action == "volume") {
                        val persistedVol = clampPersistedVolume(value / 1000f)
                        PlaybackStateStore.saveVolume(applicationContext, persistedVol)
                    }
                }

                if (current.remoteActive && current.remoteDeviceId.isNotEmpty()) {
                    val deviceId = current.remoteDeviceId
                    scope.launch {
                        val (remoteCmd, remoteVal) = when (action) {
                            "toggle" -> (if (prevPlaying) "pause" else "play") to 0L
                            "play", "pause", "next", "previous" -> action to 0L
                            "seek" -> "seek" to value.coerceAtLeast(0L)
                            "volume" -> "volume" to (value / 10L).coerceIn(0L, 100L)
                            "toggle_shuffle" -> "shuffle" to (if (!prevShuffle) 1L else 0L)
                            "cycle_repeat" -> when (prevRepeat) {
                                "off" -> "repeat_context" to 0L
                                "context" -> "repeat_track" to 0L
                                else -> "repeat_off" to 0L
                            }
                            else -> return@launch
                        }
                        MystifyNative.connectCommand(remoteCmd, remoteVal, deviceId)
                        delay(180L)
                        val refreshed = MystifyNative.playerSnapshot()
                        if (refreshed.hasTrack && refreshed != snapshot) {
                            snapshot = refreshed
                        }
                    }
                    return
                }

                if (NotificationLifecyclePolicy.shouldEnsureServiceOnCommand(action, prevPlaying)) {
                    MystifyPlaybackService.ensureActiveForPlayback(applicationContext)
                }
                scope.launch {
                    val needsHydrationCheck = action in setOf("toggle", "play", "next", "previous", "seek")
                    if (needsHydrationCheck) {
                        val nativeSnap = MystifyNative.playerSnapshot()
                        if (PlaybackRestorePolicy.shouldHydrateNativePlayerBeforeCommand(action, nativeSnap.hasTrack)) {
                            val sessionOk = MystifyColdStartHelper.ensureNativeSessionReady(applicationContext)
                            val saved = PlaybackStateStore.load(applicationContext)
                                ?: SavedPlaybackState.fromSnapshot(current)
                            if (sessionOk && saved != null) {
                                val resumeRes = MystifyNative.resumeSavedPlayback(saved, autoPlay = true)
                                if (resumeRes.ok) {
                                    if (action == "next") MystifyNative.playerCommand("next", 0L)
                                    if (action == "previous") MystifyNative.playerCommand("previous", 0L)
                                    if (action == "seek") MystifyNative.playerCommand("seek", value)
                                    delay(80L)
                                    val refreshed = MystifyNative.playerSnapshot()
                                    if (refreshed.hasTrack) {
                                        hasLiveEngineSnapshot = true
                                        snapshot = refreshed
                                        latestSnapshotForSave = refreshed
                                        PlaybackStateStore.save(applicationContext, refreshed, force = true)
                                        MystifyPlaybackService.ensureActiveForPlayback(applicationContext)
                                        return@launch
                                    }
                                }
                            }
                            hasLiveEngineSnapshot = false
                            val cleared = PlayerSnapshot(volume = current.volume)
                            snapshot = cleared
                            latestSnapshotForSave = cleared
                            PlaybackStateStore.clear(applicationContext)
                            showToast(getString(R.string.track_unavailable))
                            return@launch
                        }
                    }
                    val cmdRes = MystifyNative.playerCommand(action, value)
                    if (!cmdRes.ok && action in setOf("toggle", "play", "next", "previous")) {
                        val saved = PlaybackStateStore.load(applicationContext)
                        if (saved != null) {
                            MystifyNative.resumeSavedPlayback(saved, autoPlay = true)
                        }
                    }
                    delay(40L)
                    val refreshed = MystifyNative.playerSnapshot()
                    if (refreshed != snapshot && refreshed.hasTrack) {
                        hasLiveEngineSnapshot = true
                        snapshot = refreshed
                        latestSnapshotForSave = refreshed
                        PlaybackStateStore.save(applicationContext, refreshed)
                    }
                }
            }

            fun playContext(uri: String, label: String, index: Int, shuffle: Boolean) {
                val wasShuffled = snapshot.shuffle
                snapshot = snapshot.copy(
                    audioLoading = true,
                    playing = true,
                    paused = false,
                    contextUri = uri,
                    contextLabel = label,
                    shuffle = if (shuffle) true else wasShuffled,
                )
                scope.launch {
                    if (shuffle && !wasShuffled) {
                        MystifyNative.playerCommand("toggle_shuffle", 0L)
                    }
                    val res = MystifyNative.playContext(uri, label, index)
                    MystifyPlaybackService.ensureActiveForPlayback(applicationContext)
                    if (!res.ok) {
                        showToast(getString(R.string.toast_action_failed, localizeErr(res.error)))
                    }
                    val refreshed = MystifyNative.playerSnapshot()
                    if (refreshed.hasTrack) hasLiveEngineSnapshot = true
                    if (refreshed != snapshot) snapshot = refreshed
                }
            }

            fun playTrack(track: TrackItem) {
                if (!track.playable) {
                    showToast(getString(R.string.track_unavailable))
                    return
                }
                snapshot = snapshot.copy(
                    hasTrack = true,
                    nowPlaying = track,
                    audioLoading = true,
                    playing = true,
                    paused = false,
                )
                scope.launch {
                    val res = MystifyNative.playTrackUri(track.uri)
                    MystifyPlaybackService.ensureActiveForPlayback(applicationContext)
                    if (!res.ok) {
                        showToast(getString(R.string.toast_action_failed, localizeErr(res.error)))
                    }
                    val refreshed = MystifyNative.playerSnapshot()
                    if (refreshed.hasTrack) hasLiveEngineSnapshot = true
                    if (refreshed != snapshot) snapshot = refreshed
                }
            }

            fun triggerUpdateCheck() {
                if (updateChecking) return
                updateChecking = true
                scope.launch {
                    val res = AppUpdater.checkForBetaUpdate(applicationContext)
                    updateChecking = false
                    when {
                        res.ok && res.offer != null -> {
                            updateOffer = res.offer
                            readyUpdateApk = null
                            updateError = null
                            showUpdateSheet = true
                        }
                        res.ok && res.upToDate -> showToast(getString(R.string.p9_up_to_date))
                        else -> showToast(localizeErr(res.error))
                    }
                }
            }

            fun restoreAccount() {
                pairingJob?.cancel()
                authState = AuthUiState.Checking
                scope.launch {
                    val res = MystifyNative.restoreSession()
                    if (res.ok && res.profile != null) {
                        signedInProfile = res.profile
                        AuthProfileCache.save(applicationContext, res.profile)
                        sessionReady = true
                        MystifyColdStartHelper.markSessionRestored()
                        audioQuality = MystifyNative.getAudioQuality()
                        loadLibrary(allowCache = true)
                    } else if (res.retryable && res.hasSavedSession) {
                        // Stay signed in on transient offline errors if cached profile exists.
                        val cached = AuthProfileCache.load(applicationContext)
                        if (cached != null) {
                            signedInProfile = cached
                            sessionReady = true
                        } else {
                            authState = AuthUiState.Start(
                                message = getString(R.string.error_unreachable),
                                canRetry = true,
                            )
                        }
                    } else {
                        AuthProfileCache.clear(applicationContext)
                        MystifyColdStartHelper.resetSession()
                        signedInProfile = null
                        sessionReady = false
                        val message = when {
                            res.retryable -> getString(R.string.error_unreachable)
                            res.hasSavedSession -> localizeErr(res.error)
                            else -> getString(R.string.sign_in_prompt)
                        }
                        authState = AuthUiState.Start(
                            message = message,
                            canRetry = res.retryable && res.hasSavedSession,
                        )
                    }
                }
            }

            fun beginPairing() {
                pairingJob?.cancel()
                authState = AuthUiState.Checking
                pairingJob = scope.launch {
                    val code = MystifyNative.startDeviceLogin()
                    if (!code.ok || code.deviceCode.isEmpty()) {
                        authState = AuthUiState.Start(
                            message = if (code.error != null) localizeErr(code.error) else getString(R.string.error_request_code),
                        )
                        return@launch
                    }

                    val expiresAtMs = System.currentTimeMillis() + code.expiresIn * 1000L
                    var waitMs = code.interval * 1000L
                    authState = AuthUiState.Waiting(code = code, expiresAtMs = expiresAtMs)

                    while (System.currentTimeMillis() < expiresAtMs) {
                        delay(waitMs)
                        val poll = MystifyNative.pollDeviceLogin(code.deviceCode)
                        when (poll.status) {
                            PollStatus.PENDING -> Unit
                            PollStatus.SLOW_DOWN -> waitMs += 5_000L
                            PollStatus.DENIED -> {
                                authState = AuthUiState.Start(getString(R.string.error_denied))
                                return@launch
                            }
                            PollStatus.EXPIRED -> {
                                authState = AuthUiState.Start(getString(R.string.error_expired))
                                return@launch
                            }
                            PollStatus.APPROVED -> {
                                if (poll.profile != null) {
                                    signedInProfile = poll.profile
                                    AuthProfileCache.save(applicationContext, poll.profile)
                                    sessionReady = true
                                    MystifyColdStartHelper.markSessionRestored()
                                    audioQuality = MystifyNative.getAudioQuality()
                                    loadLibrary(allowCache = true)
                                } else {
                                    restoreAccount()
                                }
                                return@launch
                            }
                            PollStatus.ERROR -> {
                                if (!poll.retryable) {
                                    authState = AuthUiState.Start(
                                        message = if (poll.error != null) localizeErr(poll.error) else getString(R.string.error_verify_code),
                                    )
                                    return@launch
                                }
                            }
                        }
                    }
                    authState = AuthUiState.Start(getString(R.string.error_expired))
                }
            }

            // Reconcile any restored MiniPlayerBar against live engine, TTL expiry, and offline playability.
            LaunchedEffect(sessionReady, isOnline, resumeSurfaceEpochState.intValue) {
                if (!sessionReady) return@LaunchedEffect
                val live = MystifyNative.playerSnapshot()
                if (live.hasTrack) {
                    hasLiveEngineSnapshot = true
                    snapshot = live
                    if (!live.remoteActive) {
                        latestSnapshotForSave = live
                    }
                    return@LaunchedEffect
                }
                if (snapshot.hasTrack && !snapshot.remoteActive) {
                    val fresh = PlaybackStateStore.loadFresh(applicationContext)
                    if (fresh == null) {
                        hasLiveEngineSnapshot = false
                        val cleared = PlayerSnapshot(volume = snapshot.volume)
                        snapshot = cleared
                        latestSnapshotForSave = cleared
                        return@LaunchedEffect
                    }
                    if (!isOnline) {
                        val offlineUris = withContext(Dispatchers.IO) {
                            buildSet {
                                if (fresh.contextUri.isNotBlank()) {
                                    val ctxPage = MystifyNative.getOfflinePlaylistTracks(fresh.contextUri)
                                    if (ctxPage.ok) {
                                        ctxPage.tracks.forEach { add(it.uri) }
                                    }
                                }
                                if (fresh.track.uri !in this) {
                                    val downloads = MystifyNative.listOfflineDownloads()
                                    if (downloads.ok) {
                                        downloads.playlists
                                            .filter { it.pinnedTracks > 0 || it.isComplete }
                                            .forEach { pl ->
                                                val page = MystifyNative.getOfflinePlaylistTracks(pl.uri)
                                                if (page.ok) {
                                                    page.tracks.forEach { add(it.uri) }
                                                }
                                            }
                                    }
                                }
                            }
                        }
                        if (!PlaybackRestorePolicy.isTrackPlayableOffline(fresh.track.uri, offlineUris)) {
                            hasLiveEngineSnapshot = false
                            val cleared = PlayerSnapshot(volume = snapshot.volume)
                            snapshot = cleared
                            latestSnapshotForSave = cleared
                        }
                    }
                }
            }

            LaunchedEffect(signedInProfile != null, sessionReady) {
                if (signedInProfile == null || !sessionReady) return@LaunchedEffect
                lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    while (isActive) {
                        val next = MystifyNative.playerSnapshot()
                        if (next.hasTrack) {
                            hasLiveEngineSnapshot = true
                            val cur = snapshot
                            val sameCoreState = cur.hasTrack == next.hasTrack &&
                                cur.nowPlaying?.uri == next.nowPlaying?.uri &&
                                cur.nowPlaying?.title == next.nowPlaying?.title &&
                                cur.nowPlaying?.artUrl == next.nowPlaying?.artUrl &&
                                cur.playing == next.playing &&
                                cur.paused == next.paused &&
                                cur.audioLoading == next.audioLoading &&
                                cur.error == next.error &&
                                cur.shuffle == next.shuffle &&
                                cur.repeat == next.repeat &&
                                cur.volume == next.volume &&
                                cur.remoteActive == next.remoteActive &&
                                cur.upcoming.size == next.upcoming.size
                            val (pollDelayMs, minPosDeltaMs) = computeSnapshotPollCadence(
                                stageOpen = stageOpen,
                                isPlayingOrLoading = next.playing || next.audioLoading,
                                quality = glassQuality,
                            )
                            val posDelta = abs(next.positionMs - cur.positionMs)
                            // Throttle non-Stage positionMs emissions to eliminate root recomposition storms.
                            if (!sameCoreState || stageOpen || posDelta >= minPosDeltaMs) {
                                if (next != cur) {
                                    snapshot = next
                                    if (!next.remoteActive) {
                                        latestSnapshotForSave = next
                                    }
                                }
                            }
                            if (!next.remoteActive) {
                                PlaybackStateStore.save(applicationContext, next)
                            }
                        } else if (snapshot.remoteActive) {
                            hasLiveEngineSnapshot = false
                            val restored = PlaybackRestorePolicy.resolveInitialRestoredSnapshot(
                                saved = PlaybackStateStore.loadFresh(applicationContext),
                                volume = PlaybackStateStore.loadVolume(applicationContext),
                            )
                            snapshot = restored
                            latestSnapshotForSave = restored
                        } else if (!next.hasTrack && hasLiveEngineSnapshot) {
                            hasLiveEngineSnapshot = false
                            val cleared = PlayerSnapshot(volume = snapshot.volume)
                            snapshot = cleared
                            latestSnapshotForSave = cleared
                        }
                        if (!next.remoteActive && NotificationLifecyclePolicy.shouldStartService(
                                isPlaying = next.playing,
                                isLoading = next.audioLoading,
                                hasTrack = next.hasTrack,
                                serviceRunning = MystifyPlaybackService.isRunning,
                            )
                        ) {
                            MystifyPlaybackService.startIfNeeded(applicationContext)
                        }
                        val (loopDelayMs, _) = computeSnapshotPollCadence(
                            stageOpen = stageOpen,
                            isPlayingOrLoading = next.playing || next.audioLoading,
                            quality = glassQuality,
                        )
                        delay(loopDelayMs)
                    }
                }
            }

            // Instant auto-reconnect when internet comes back online.
            LaunchedEffect(isOnline) {
                val reconnected = !prevOnline && isOnline
                prevOnline = isOnline
                if (reconnected) {
                    if (signedInProfile != null && !sessionReady) {
                        restoreAccount()
                    } else if (sessionReady) {
                        loadLibrary(allowCache = false)
                    }
                }
            }

            // Instant Beta-only update check on launch:
            // Step A: show security-validated cached offer immediately (<50ms) when eligible.
            // Step B: refresh in parallel via fast per_page=5 + gzip + cached APK SHA-256.
            LaunchedEffect(isOnline) {
                if (!isOnline) return@LaunchedEffect
                val dismissedTag = UpdateExperiencePrefs.getLastDismissedTag(applicationContext)
                val cached = withContext(Dispatchers.IO) {
                    UpdateExperiencePrefs.loadCachedOffer(applicationContext, BuildConfig.VERSION_NAME)
                }
                if (cached != null) {
                    updateOffer = cached
                    if (UpdateExperiencePolicy.shouldAutoPromptUpdate(cached.tag, dismissedTag)) {
                        showUpdateSheet = true
                    }
                }
                val res = AppUpdater.checkForBetaUpdate(applicationContext)
                if (res.ok && res.offer != null) {
                    updateOffer = res.offer
                    if (UpdateExperiencePolicy.shouldAutoPromptUpdate(
                            offerTag = res.offer.tag,
                            lastDismissedTag = UpdateExperiencePrefs.getLastDismissedTag(applicationContext),
                        )
                    ) {
                        showUpdateSheet = true
                    }
                } else if (res.ok && res.upToDate && !updateDownloading && readyUpdateApk == null) {
                    showUpdateSheet = false
                    updateOffer = null
                }
            }

            // Handle validated incoming spotify: / https://open.spotify.com deep links (upstream v0.10.3 PR #197).
            val pendingDeepLink = pendingDeepLinkState.value
            LaunchedEffect(pendingDeepLink, sessionReady, signedInProfile, authState) {
                val link = pendingDeepLink ?: return@LaunchedEffect
                if (signedInProfile == null) {
                    if (authState is AuthUiState.Start) {
                        showToast(getString(R.string.p103_link_sign_in_required))
                    }
                    return@LaunchedEffect
                }
                if (!sessionReady) return@LaunchedEffect
                pendingDeepLinkState.value = null
                when (link) {
                    is SpotifyDeepLink.Album -> openRoute(AppRoute.Album(link.uri))
                    is SpotifyDeepLink.Playlist -> openRoute(AppRoute.Playlist(link.uri))
                    is SpotifyDeepLink.Artist -> openRoute(AppRoute.Artist(link.uri))
                    is SpotifyDeepLink.Show -> openRoute(AppRoute.Show(link.uri))
                    is SpotifyDeepLink.Jam -> openRoute(AppRoute.CastConnect(link.rawUrl))
                    is SpotifyDeepLink.Track -> {
                        val res = MystifyNative.playTrackUri(link.uri)
                        MystifyPlaybackService.ensureActiveForPlayback(applicationContext)
                        if (res.ok) {
                            val refreshed = MystifyNative.playerSnapshot()
                            if (refreshed.hasTrack) {
                                snapshot = refreshed
                                openStageSmoothly()
                            }
                        } else {
                            showToast(getString(R.string.toast_action_failed, localizeErr(res.error)))
                        }
                    }
                    is SpotifyDeepLink.Episode -> {
                        val res = MystifyNative.playTrackUri(link.uri)
                        MystifyPlaybackService.ensureActiveForPlayback(applicationContext)
                        if (res.ok) {
                            val refreshed = MystifyNative.playerSnapshot()
                            if (refreshed.hasTrack) {
                                snapshot = refreshed
                                openStageSmoothly()
                            }
                        } else {
                            showToast(getString(R.string.toast_action_failed, localizeErr(res.error)))
                        }
                    }
                }
            }

            LaunchedEffect(navStack.lastOrNull()) {
                when (val route = navStack.lastOrNull()) {
                    is AppRoute.Album -> ensureSavedChecked(route.uri)
                    is AppRoute.Artist -> ensureSavedChecked(route.uri)
                    is AppRoute.Show -> ensureSavedChecked(route.uri)
                    else -> Unit
                }
            }

            LaunchedEffect(Unit) {
                if (!MystifyNative.isLoaded) {
                    authState = AuthUiState.Start(getString(R.string.rust_core_fallback))
                    return@LaunchedEffect
                }
                val masterKey = KeystoreManager.getOrCreateMasterKey(applicationContext)
                val tz = TimeZone.getDefault().id ?: "UTC"
                val lang = LocaleHelper.currentLanguageTag(applicationContext)
                val initRes = MystifyNative.init(
                    dataDir = applicationContext.filesDir.absolutePath,
                    storageKey = masterKey,
                    timeZone = tz,
                    acceptLanguage = lang,
                )
                proxyConfig = MystifyNative.getProxy()
                if (!initRes.ok) {
                    authState = AuthUiState.Start(localizeErr(initRes.error))
                } else {
                    MystifyColdStartHelper.markInitialized()
                    if (initRes.hasSavedSession) {
                        restoreAccount()
                    } else {
                        AuthProfileCache.clear(applicationContext)
                        MystifyColdStartHelper.resetSession()
                        signedInProfile = null
                        sessionReady = false
                        authState = AuthUiState.Start(getString(R.string.sign_in_prompt))
                    }
                }
            }

            BackHandler(enabled = stageOpen || navStack.isNotEmpty() || activeTab != MainTab.HOME) {
                when {
                    stageOpen -> dismissStageSmoothly()
                    navStack.isNotEmpty() -> navStack = navStack.dropLast(1)
                    activeTab != MainTab.HOME -> activeTab = MainTab.HOME
                }
            }

            val dynamicAccentColor by remember(dynamicAccentEnabled, dynamicAccentScope) {
                derivedStateOf {
                    if (dynamicAccentEnabled && dynamicAccentScope == DynamicAccentScope.WHOLE_APP) {
                        snapshot.nowPlaying?.color
                    } else {
                        null
                    }
                }
            }
            val activeGalleryTheme = findGalleryTheme(selectedGalleryId)
            val currentHour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
            val mergedCssText = remember(customCss, plugins, currentHour) {
                buildString {
                    val pluginCss = mergeActivePluginCss(plugins, currentHour)
                    if (pluginCss.isNotEmpty()) appendLine(pluginCss)
                    if (customCss.isNotBlank()) append(customCss)
                }
            }
            val cssOverrides = remember(mergedCssText) { parseCssTheme(mergedCssText) }

            val activeCoverPalette = if (dynamicAccentEnabled && dynamicAccentScope == DynamicAccentScope.WHOLE_APP) {
                extractedCoverPalette
            } else {
                null
            }
            MystifyTheme(
                skin = activeSkin,
                preset = activePreset,
                dynamicAccentColor = dynamicAccentColor,
                dynamicCoverPalette = activeCoverPalette,
                galleryTheme = activeGalleryTheme,
                cssOverrides = cssOverrides,
                glassOpacityScale = glassOpacity,
            ) {
                CompositionLocalProvider(
                    LocalGlassQuality provides glassQuality,
                    LocalIsOnline provides isOnline,
                    LocalLiquidOverlayHost provides rootOverlayHost,
                    LocalLiquidToastHost provides rootToastHost,
                ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { sz ->
                            if (sz.width > 1) {
                                rootWidthPx = sz.width.toFloat()
                            }
                            if (sz.height > 1) {
                                rootHeightPx = sz.height.toFloat()
                            }
                        }
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInWindow()
                            rootWindowOffsetRef.x = pos.x
                            rootWindowOffsetRef.y = pos.y
                        },
                ) {
                val profile = signedInProfile
                if (profile != null) {
                    val bgBackdropState = rememberLiquidBackdropState()
                    val backdropState = rememberLiquidBackdropState()
                    val rootSceneBackdrop = rememberLiquidBackdropState()
                    val activeColorsForBg = com.mystify.android.ui.theme.LocalMystifyColors.current
                    var isWindowResumed by remember {
                        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
                    }
                    androidx.compose.runtime.DisposableEffect(lifecycle) {
                        val observer = LifecycleEventObserver { _, event ->
                            when (event) {
                                Lifecycle.Event.ON_STOP -> {
                                    isWindowResumed = false
                                    bgBackdropState.invalidateCapture()
                                    backdropState.invalidateCapture()
                                    rootSceneBackdrop.invalidateCapture()
                                }
                                Lifecycle.Event.ON_RESUME -> {
                                    bgBackdropState.invalidateCapture()
                                    backdropState.invalidateCapture()
                                    rootSceneBackdrop.invalidateCapture()
                                    isWindowResumed = true
                                }
                                else -> Unit
                            }
                        }
                        lifecycle.addObserver(observer)
                        onDispose { lifecycle.removeObserver(observer) }
                    }
                    LaunchedEffect(resumeSurfaceEpochState.intValue) {
                        bgBackdropState.invalidateCapture()
                        backdropState.invalidateCapture()
                        rootSceneBackdrop.invalidateCapture()
                    }
                    LaunchedEffect(
                        activeColorsForBg.bgTop,
                        activeColorsForBg.bgBottom,
                        activeColorsForBg.bgGlow,
                        activeColorsForBg.bgGlowSecondary,
                    ) {
                        bgBackdropState.invalidateCapture()
                    }
                    val browseSnapshot = remember(
                        snapshot.hasTrack,
                        snapshot.nowPlaying?.uri,
                        snapshot.playing,
                        snapshot.paused,
                        snapshot.shuffle,
                        snapshot.repeat,
                        snapshot.contextUri,
                    ) { snapshot.copy(positionMs = 0L) }
                    val useHardwareGlass = com.mystify.android.ui.components.shouldUseHardwareGlassShader(
                        android.os.Build.VERSION.SDK_INT,
                        glassQuality,
                    )
                    val anyModalOpen = rootOverlayHost.hasActiveOverlay ||
                        (showUpdateSheet && updateOffer != null) ||
                        showWhatsNewModal ||
                        activeMenu != null ||
                        trackForPlaylistSheet != null ||
                        showCreatePlaylistDialog

                    CompositionLocalProvider(
                        LocalBackgroundBackdrop provides bgBackdropState,
                        LocalLiquidBackdrop provides backdropState,
                    ) {
                    Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { sz ->
                            if (sz.width > 1) {
                                rootWidthPx = sz.width.toFloat()
                            }
                            if (sz.height > 1) {
                                rootHeightPx = sz.height.toFloat()
                            }
                        }
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInWindow()
                            rootWindowOffsetRef.x = pos.x
                            rootWindowOffsetRef.y = pos.y
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .liquidBackdropSource(
                                state = rootSceneBackdrop,
                                enabled = isWindowResumed && anyModalOpen && useHardwareGlass,
                                freezeWhenRecorded = true,
                            ),
                    ) {
                        // Dedicated empty sibling backdrop layer so in-content glass cards
                        // NEVER record their own ancestor GraphicsLayer (prevents Account crash).
                        MystifyBackground(
                            modifier = Modifier
                                .fillMaxSize()
                                .liquidBackdropSource(
                                    state = bgBackdropState,
                                    enabled = isWindowResumed && useHardwareGlass,
                                    freezeWhenRecorded = true,
                                ),
                        ) {}

                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxSize()
                                .safeDrawingPadding(),
                        ) {
                            val widthClass = classifyWindowWidth(maxWidth.value)
                            val useRail = widthClass != WindowWidthClass.COMPACT
                            val useTwoPane = widthClass == WindowWidthClass.EXPANDED
                            val bottomSpace = when {
                                useRail && hasTrack && !useTwoPane -> 94.dp
                                useRail -> 28.dp
                                hasTrack -> 158.dp
                                else -> 88.dp
                            }

                            Row(modifier = Modifier.fillMaxSize()) {
                                if (useRail) {
                                    MystifyNavigationRail(
                                        activeTab = activeTab,
                                        onSelectTab = { tab ->
                                            activeTab = tab
                                            navStack = emptyList()
                                            if (tab == MainTab.LIBRARY && libraryData == null && !libraryLoading) {
                                                loadLibrary(allowCache = true)
                                            }
                                        },
                                        modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 10.dp),
                                    )
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            val currentRoute = navStack.lastOrNull()
                            val navKey: Any = currentRoute ?: activeTab
                            val contentLayerOffsetRef = remember { OffsetWindowRef() }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onGloballyPositioned { coords ->
                                        val pos = coords.positionInWindow()
                                        contentLayerOffsetRef.x = pos.x
                                        contentLayerOffsetRef.y = pos.y
                                    }
                                    .liquidBackdropSource(
                                        state = backdropState,
                                        enabled = isWindowResumed && useHardwareGlass,
                                        freezeWhenRecorded = anyModalOpen || isStageCovering,
                                    )
                                    .drawBehind {
                                        if (useHardwareGlass && bgBackdropState.isReady) {
                                            val dx = bgBackdropState.rootOffset.x - contentLayerOffsetRef.x
                                            val dy = bgBackdropState.rootOffset.y - contentLayerOffsetRef.y
                                            translate(left = dx, top = dy) {
                                                drawLayer(bgBackdropState.layer)
                                            }
                                        }
                                    },
                            ) {
                            CompositionLocalProvider(LocalInsideContentBackdrop provides true) {
                            AnimatedContent(
                                targetState = navKey,
                                transitionSpec = {
                                    if (reduceMotion) {
                                        EnterTransition.None togetherWith ExitTransition.None
                                    } else if (glassQuality != GlassQuality.HIGH) {
                                        fadeIn(animationSpec = tween(130)) togetherWith
                                            fadeOut(animationSpec = tween(100))
                                    } else {
                                        (fadeIn(animationSpec = tween(160)) +
                                            slideInVertically(animationSpec = tween(160)) { it / 32 }) togetherWith
                                            fadeOut(animationSpec = tween(110))
                                    }
                                },
                                label = "mainNavTransition",
                            ) { target ->
                            if (target is AppRoute) {
                                val targetRoute = target
                                when (targetRoute) {
                                    is AppRoute.Album -> AlbumDetailScreen(
                                        uri = targetRoute.uri,
                                        titleHint = targetRoute.titleHint,
                                        snapshot = browseSnapshot,
                                        isSaved = savedStates[targetRoute.uri],
                                        bottomPadding = bottomSpace,
                                        onBack = { navStack = navStack.dropLast(1) },
                                        onPlayContext = ::playContext,
                                        onToggleSave = { u, label, want -> toggleSaved(u, label, want) },
                                        onTrackMore = { t ->
                                            ensureSavedChecked(t.uri)
                                            activeMenu = MenuContext(t)
                                        },
                                        onOpenArtist = { artistUri -> openRoute(AppRoute.Artist(artistUri)) },
                                        onTogglePlay = { dispatchPlayerCommand("toggle", 0L) },
                                        onToggleShuffle = { dispatchPlayerCommand("toggle_shuffle", 0L) },
                                    )
                                    is AppRoute.Playlist -> PlaylistDetailScreen(
                                        uri = targetRoute.uri,
                                        titleHint = targetRoute.titleHint,
                                        snapshot = browseSnapshot,
                                        removedUids = removedPlaylistUids[targetRoute.uri].orEmpty(),
                                        refreshSignal = playlistRefreshCounter,
                                        bottomPadding = bottomSpace,
                                        onBack = { navStack = navStack.dropLast(1) },
                                        onPlayContext = ::playContext,
                                        onDownloadOffline = { pl ->
                                            scope.launch {
                                                val saved = MystifyNative.saveOfflinePlaylist(pl.uri)
                                                if (saved.ok && saved.downloadUris.isNotEmpty()) {
                                                    OfflineDownloadWorker.enqueue(
                                                        applicationContext,
                                                        saved.uri,
                                                        saved.title,
                                                        saved.downloadUris,
                                                    )
                                                    showToast(getString(R.string.p7_download_started, saved.title))
                                                } else if (!saved.ok) {
                                                    showToast(getString(R.string.toast_action_failed, localizeErr(saved.error)))
                                                }
                                            }
                                        },
                                        onQuickDiscoverSeed = { seed -> openRoute(AppRoute.QuickDiscover(seed)) },
                                        onTogglePlay = { dispatchPlayerCommand("toggle", 0L) },
                                        onToggleShuffle = { dispatchPlayerCommand("toggle_shuffle", 0L) },
                                        onTrackMore = { t, pl ->
                                            ensureSavedChecked(t.uri)
                                            activeMenu = MenuContext(t, pl)
                                        },
                                        onBatchAddToPlaylist = { uris ->
                                            if (uris.isNotEmpty()) {
                                                if (libraryData == null) loadLibrary(allowCache = true)
                                                batchUrisForPlaylistSheet = uris
                                            }
                                        },
                                        onBatchRemoveTracks = ::removeTracksBatchOptimistic,
                                    )
                                    is AppRoute.Downloads -> OfflineDownloadsScreen(
                                        bottomPadding = bottomSpace,
                                        onBack = { navStack = navStack.dropLast(1) },
                                        onPlayOfflinePlaylist = { pl ->
                                            scope.launch {
                                                val res = MystifyNative.getOfflinePlaylistTracks(pl.uri)
                                                if (res.ok) {
                                                    playContext(res.uri, res.title, 0, false)
                                                } else {
                                                    showToast(getString(R.string.toast_action_failed, localizeErr(res.error)))
                                                }
                                            }
                                        },
                                        onShowMessage = ::showToast,
                                    )
                                    is AppRoute.LocalFiles -> LocalFilesScreen(
                                        snapshot = browseSnapshot,
                                        bottomPadding = bottomSpace,
                                        onBack = { navStack = navStack.dropLast(1) },
                                        onPlayContext = ::playContext,
                                        onTrackMore = { t ->
                                            ensureSavedChecked(t.uri)
                                            activeMenu = MenuContext(t)
                                        },
                                        onShowMessage = ::showToast,
                                    )
                                    is AppRoute.QuickDiscover -> QuickDiscoverScreen(
                                        seedUri = targetRoute.seedUri,
                                        bottomPadding = bottomSpace,
                                        onBack = { navStack = navStack.dropLast(1) },
                                        onPlayTrack = ::playTrack,
                                        onQueueTrack = { t ->
                                            scope.launch {
                                                val res = MystifyNative.queueTrack(t.uri, playNext = false)
                                                if (res.ok) showToast(getString(R.string.toast_added_queue))
                                            }
                                        },
                                        onLikeTrack = { t -> toggleSaved(t.uri, t.title, true) },
                                    )
                                    is AppRoute.AiDj -> AiDjScreen(
                                        snapshot = browseSnapshot,
                                        bottomPadding = bottomSpace,
                                        onBack = { navStack = navStack.dropLast(1) },
                                        onTrackMore = { t ->
                                            ensureSavedChecked(t.uri)
                                            activeMenu = MenuContext(t)
                                        },
                                        onPlayTrack = ::playTrack,
                                    )
                                    is AppRoute.Friends -> FriendsActivityScreen(
                                        bottomPadding = bottomSpace,
                                        onBack = { navStack = navStack.dropLast(1) },
                                        onPlayTrackUri = { u ->
                                            snapshot = snapshot.copy(audioLoading = true, playing = true, paused = false)
                                            scope.launch {
                                                MystifyPlaybackService.ensureActiveForPlayback(applicationContext)
                                                MystifyNative.playTrackUri(u)
                                                val refreshed = MystifyNative.playerSnapshot()
                                                if (refreshed != snapshot) snapshot = refreshed
                                            }
                                        },
                                    )
                                    is AppRoute.WhatsNew -> WhatsNewScreen(
                                        bottomPadding = bottomSpace,
                                        onBack = { navStack = navStack.dropLast(1) },
                                        onOpenCard = ::openCard,
                                    )
                                    is AppRoute.ListeningStats -> ListeningStatsScreen(
                                        username = profile.username,
                                        stats = remember(historyEvents) { computeListeningStats(historyEvents) },
                                        allEvents = historyEvents,
                                        bottomPadding = bottomSpace,
                                        onBack = { navStack = navStack.dropLast(1) },
                                        onPlayTrackUri = { u ->
                                            snapshot = snapshot.copy(audioLoading = true, playing = true, paused = false)
                                            scope.launch {
                                                MystifyPlaybackService.ensureActiveForPlayback(applicationContext)
                                                MystifyNative.playTrackUri(u)
                                                val refreshed = MystifyNative.playerSnapshot()
                                                if (refreshed != snapshot) snapshot = refreshed
                                            }
                                        },
                                        onClearHistory = {
                                            historyStore.clear()
                                            historyEvents = emptyList()
                                        },
                                        onShowMessage = ::showToast,
                                    )
                                    is AppRoute.CastConnect -> CastConnectScreen(
                                        bottomPadding = bottomSpace,
                                        initialJamLink = targetRoute.initialJamLink,
                                        onBack = { navStack = navStack.dropLast(1) },
                                        onShowMessage = ::showToast,
                                    )
                                    is AppRoute.ThemeStudio -> ThemeStudioScreen(
                                        activeSkin = activeSkin,
                                        selectedPresetId = selectedPresetId,
                                        selectedGalleryId = selectedGalleryId,
                                        glassOpacity = glassOpacity,
                                        customCss = customCss,
                                        bottomPadding = bottomSpace,
                                        onBack = { navStack = navStack.dropLast(1) },
                                        onSkinChange = {
                                            activeSkin = it
                                            selectedGalleryId = null
                                            prefs.edit().remove("gallery_theme_id").apply()
                                            persistAppearance(it, selectedPresetId, dynamicAccentEnabled)
                                        },
                                        onPresetSelect = {
                                            selectedPresetId = it
                                            persistAppearance(activeSkin, it, dynamicAccentEnabled)
                                        },
                                        onGallerySelect = { gid ->
                                            selectedGalleryId = gid
                                            val editor = prefs.edit()
                                            if (gid == null) editor.remove("gallery_theme_id")
                                            else editor.putString("gallery_theme_id", gid)
                                            editor.apply()
                                        },
                                        onGlassOpacityChange = { op ->
                                            val clamped = op.coerceIn(0.4f, 1.4f)
                                            glassOpacity = clamped
                                            prefs.edit().putFloat("glass_opacity", clamped).apply()
                                        },
                                        onApplyCss = { nextCss ->
                                            customCss = nextCss
                                            prefs.edit().putString("custom_css", nextCss).apply()
                                        },
                                        onShowMessage = ::showToast,
                                    )
                                    is AppRoute.Plugins -> PluginsScreen(
                                        plugins = plugins,
                                        bottomPadding = bottomSpace,
                                        onBack = { navStack = navStack.dropLast(1) },
                                        onTogglePlugin = { id, enabled ->
                                            val updated = plugins.map { if (it.id == id) it.copy(enabled = enabled) else it }
                                            plugins = updated
                                            scope.launch(Dispatchers.IO) { pluginStore.save(updated) }
                                        },
                                        onAddPlugin = { created ->
                                            val updated = plugins + created
                                            plugins = updated
                                            scope.launch(Dispatchers.IO) { pluginStore.save(updated) }
                                        },
                                        onDeletePlugin = { id ->
                                            val updated = plugins.filterNot { it.id == id }
                                            plugins = updated
                                            scope.launch(Dispatchers.IO) { pluginStore.save(updated) }
                                        },
                                    )
                                    is AppRoute.Settings -> SettingsHubScreen(
                                        activeSkin = activeSkin,
                                        glassQuality = glassQuality,
                                        coverCacheLimitMb = coverCacheLimitMb,
                                        audioQuality = audioQuality,
                                        dynamicAccentEnabled = dynamicAccentEnabled,
                                        dynamicAccentScope = dynamicAccentScope,
                                        coverShapeStyle = coverShapeStyle,
                                        canvasEnabled = canvasEnabled,
                                        visualizerEnabled = visualizerEnabled,
                                        visualizerStyle = visualizerStyle,
                                        visualizerPalette = visualizerPalette,
                                        activeDeviceLabel = activeDevice.localizedLabel(this@MainActivity),
                                        eqSummary = if (eqSettings.enabled) {
                                            when (eqSettings.presetName) {
                                                "Flat" -> getString(R.string.eq_preset_flat)
                                                "Custom" -> getString(R.string.eq_preset_custom)
                                                else -> eqSettings.presetName
                                            }
                                        } else getString(R.string.p94_eq_off),
                                        activeLanguageTag = activeLanguageTag,
                                        enabledPluginsCount = plugins.count { it.enabled },
                                        bottomPadding = bottomSpace,
                                        onBack = { navStack = navStack.dropLast(1) },
                                        onSkinChange = {
                                            activeSkin = it
                                            selectedGalleryId = null
                                            prefs.edit().remove("gallery_theme_id").apply()
                                            persistAppearance(it, selectedPresetId, dynamicAccentEnabled)
                                        },
                                        onGlassQualityChange = { qOpt ->
                                            glassQuality = qOpt
                                            prefs.edit().putString("glass_quality", qOpt.id).apply()
                                        },
                                        onCoverCacheLimitChange = { mb ->
                                            val clamped = clampCoverCacheLimitMb(mb)
                                            coverCacheLimitMb = clamped
                                            prefs.edit().putInt("cover_cache_limit_mb", clamped).apply()
                                        },
                                        onSelectQuality = { opt ->
                                            audioQuality = opt
                                            scope.launch { MystifyNative.setAudioQuality(opt.index) }
                                        },
                                        onOpenThemeStudio = { openRoute(AppRoute.ThemeStudio) },
                                        onOpenCast = { openRoute(AppRoute.CastConnect()) },
                                        onOpenPlugins = { openRoute(AppRoute.Plugins) },
                                        onDynamicAccentChange = {
                                            dynamicAccentEnabled = it
                                            persistAppearance(activeSkin, selectedPresetId, it)
                                        },
                                        onDynamicAccentScopeChange = { scopeOpt ->
                                            dynamicAccentScope = scopeOpt
                                            prefs.edit().putString("dynamic_accent_scope", scopeOpt.id).apply()
                                        },
                                        onCoverShapeStyleChange = { shapeOpt ->
                                            coverShapeStyle = shapeOpt
                                            prefs.edit().putString("cover_shape_style", shapeOpt.id).apply()
                                        },
                                        onCanvasChange = {
                                            canvasEnabled = it
                                            prefs.edit().putBoolean("canvas_enabled", it).apply()
                                        },
                                        onVisualizerChange = {
                                            visualizerEnabled = it
                                            prefs.edit().putBoolean("visualizer_enabled", it).apply()
                                        },
                                        onVisualizerStyleChange = { st ->
                                            visualizerStyle = st
                                            prefs.edit().putString("visualizer_style", st.id).apply()
                                        },
                                        onVisualizerPaletteChange = { pal ->
                                            visualizerPalette = pal
                                            prefs.edit().putString("visualizer_palette", pal.id).apply()
                                        },
                                        onSelectLanguage = { tag ->
                                            if (tag != activeLanguageTag) {
                                                activeLanguageTag = tag
                                                prefs.edit().putString("app_language", tag).commit()
                                                LocaleHelper.applyLocaleToApplication(applicationContext)
                                                clearPageDiskCache(applicationContext.filesDir)
                                                recreate()
                                            }
                                        },
                                        onCheckUpdates = ::triggerUpdateCheck,
                                        updateChecking = updateChecking,
                                        privateSessionEnabled = privateSessionEnabled,
                                        onPrivateSessionChange = ::setPrivateSession,
                                        hideLyricsToolbar = hideLyricsToolbar,
                                        onHideLyricsToolbarChange = { hide ->
                                            hideLyricsToolbar = hide
                                            prefs.edit().putBoolean("hide_lyrics_toolbar", hide).apply()
                                        },
                                        keepQueueOnSwitch = keepQueueOnSwitch,
                                        onKeepQueueOnSwitchChange = { enabled ->
                                            keepQueueOnSwitch = enabled
                                            prefs.edit().putBoolean("keep_queue_on_switch", enabled).apply()
                                            scope.launch {
                                                MystifyNative.playerCommand("keep_queue", if (enabled) 1L else 0L)
                                            }
                                        },
                                        lyricsProvider = lyricsProvider,
                                        onLyricsProviderChange = { prov ->
                                            lyricsProvider = prov
                                            prefs.edit().putString("lyrics_provider", prov.id).apply()
                                            scope.launch {
                                                MystifyNative.setLyricsProvider(prov.id)
                                            }
                                        },
                                        lyricInactiveOpacity = lyricInactiveOpacity,
                                        onLyricInactiveOpacityChange = { op ->
                                            val clamped = clampLyricInactiveOpacity(op)
                                            lyricInactiveOpacity = clamped
                                            prefs.edit().putFloat("lyric_inactive_opacity", clamped).apply()
                                        },
                                        lyricGlowIntensity = lyricGlowIntensity,
                                        onLyricGlowIntensityChange = { glow ->
                                            val clamped = clampLyricGlowIntensity(glow)
                                            lyricGlowIntensity = clamped
                                            prefs.edit().putFloat("lyric_glow_intensity", clamped).apply()
                                        },
                                        onShowMessage = ::showToast,
                                    )
                                    is AppRoute.Artist -> ArtistDetailScreen(
                                        uri = targetRoute.uri,
                                        titleHint = targetRoute.titleHint,
                                        snapshot = browseSnapshot,
                                        isFollowing = savedStates[targetRoute.uri],
                                        bottomPadding = bottomSpace,
                                        onBack = { navStack = navStack.dropLast(1) },
                                        onPlayContext = ::playContext,
                                        onToggleFollow = { u, label, want -> toggleSaved(u, label, want, isArtist = true) },
                                        onTrackMore = { t ->
                                            ensureSavedChecked(t.uri)
                                            activeMenu = MenuContext(t)
                                        },
                                        onOpenCard = ::openCard,
                                    )
                                    is AppRoute.Show -> ShowDetailScreen(
                                        uri = targetRoute.uri,
                                        titleHint = targetRoute.titleHint,
                                        snapshot = browseSnapshot,
                                        isSaved = savedStates[targetRoute.uri],
                                        bottomPadding = bottomSpace,
                                        onBack = { navStack = navStack.dropLast(1) },
                                        onPlayContext = ::playContext,
                                        onToggleSave = { u, label, want -> toggleSaved(u, label, want) },
                                        onTrackMore = { t ->
                                            ensureSavedChecked(t.uri)
                                            activeMenu = MenuContext(t)
                                        },
                                    )
                                }
                            } else {
                                when (target as MainTab) {
                                    MainTab.HOME -> HomeScreen(
                                        bottomPadding = bottomSpace,
                                        sessionReady = sessionReady,
                                        onOpenCard = ::openCard,
                                        onOpenRoute = ::openRoute,
                                    )
                                    MainTab.SEARCH -> SearchScreen(
                                        snapshot = browseSnapshot,
                                        bottomPadding = bottomSpace,
                                        onPlayTrack = ::playTrack,
                                        onTrackMore = { t ->
                                            ensureSavedChecked(t.uri)
                                            activeMenu = MenuContext(t)
                                        },
                                        onOpenCard = ::openCard,
                                        onOpenJamLink = { link -> openRoute(AppRoute.CastConnect(link)) },
                                    )
                                    MainTab.LIBRARY -> LibraryScreen(
                                        library = libraryData,
                                        loading = libraryLoading,
                                        bottomPadding = bottomSpace,
                                        initialGridMode = libraryGridMode,
                                        onGridModeChange = { next ->
                                            libraryGridMode = next
                                            prefs.edit().putBoolean("library_grid_mode", next).apply()
                                        },
                                        onRefresh = { loadLibrary(allowCache = false) },
                                        onNewPlaylist = {
                                            pendingTrackAfterCreate = null
                                            showCreatePlaylistDialog = true
                                        },
                                        onOpenItem = ::openLibraryItem,
                                        onOpenLikedSongs = {
                                            openRoute(AppRoute.Playlist(COLLECTION_TRACKS_URI, getString(R.string.liked_songs_title)))
                                        },
                                    )
                                    MainTab.ACCOUNT -> AccountHubScreen(
                                        profile = profile,
                                        activeDeviceLabel = activeDevice.localizedLabel(this@MainActivity),
                                        eqSummary = if (eqSettings.enabled) {
                                            when (eqSettings.presetName) {
                                                "Flat" -> getString(R.string.eq_preset_flat)
                                                "Custom" -> getString(R.string.eq_preset_custom)
                                                else -> eqSettings.presetName
                                            }
                                        } else getString(R.string.p94_eq_off),
                                        updateChecking = updateChecking,
                                        privateSessionEnabled = privateSessionEnabled,
                                        onTogglePrivateSession = ::setPrivateSession,
                                        bottomPadding = bottomSpace,
                                        onOpenLikedSongs = {
                                            openRoute(AppRoute.Playlist(COLLECTION_TRACKS_URI, getString(R.string.liked_songs_title)))
                                        },
                                        onOpenDownloads = { openRoute(AppRoute.Downloads) },
                                        onOpenLocalFiles = { openRoute(AppRoute.LocalFiles) },
                                        onOpenStats = { openRoute(AppRoute.ListeningStats) },
                                        onOpenSettings = { openRoute(AppRoute.Settings) },
                                        onOpenCast = { openRoute(AppRoute.CastConnect()) },
                                        onOpenThemeStudio = { openRoute(AppRoute.ThemeStudio) },
                                        onOpenPlugins = { openRoute(AppRoute.Plugins) },
                                        onCheckUpdates = ::triggerUpdateCheck,
                                        onSignOut = {
                                            scope.launch {
                                                undoJob?.cancel()
                                                pendingUndo = null
                                                stageOpen = false
                                                navStack = emptyList()
                                                activeTab = MainTab.HOME
                                                libraryData = null
                                                savedStates.clear()
                                                removedPlaylistUids.clear()
                                                MystifyPlaybackService.stop(applicationContext)
                                                MystifyNative.logout()
                                                AuthProfileCache.clear(applicationContext)
                                                PlaybackStateStore.clear(applicationContext)
                                                MystifyColdStartHelper.resetSession()
                                                sessionReady = false
                                                signedInProfile = null
                                                hasLiveEngineSnapshot = false
                                                snapshot = PlayerSnapshot()
                                                latestSnapshotForSave = PlayerSnapshot()
                                                authState = AuthUiState.Start(getString(R.string.sign_in_prompt))
                                            }
                                        },
                                    )
                                }
                            }
                            }
                            }
                            }

                            // Bottom chrome: UndoBanner + MiniPlayerBar + adaptive navigation bar
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                UndoBanner(pending = pendingUndo)
                                if (hasTrack && !useTwoPane) {
                                    MiniPlayerBar(
                                        snapshot = snapshot,
                                        modifier = Modifier
                                            .onGloballyPositioned { coords ->
                                                val pos = coords.positionInWindow()
                                                miniBoundsRef.left = pos.x - rootWindowOffsetRef.x
                                                miniBoundsRef.top = pos.y - rootWindowOffsetRef.y
                                                miniBoundsRef.width = coords.size.width.toFloat()
                                                miniBoundsRef.height = coords.size.height.toFloat()
                                            }
                                            .graphicsLayer {
                                                val p = (if (stageDragging) dragProgressLive else stageProgress.value).coerceIn(0f, 1f)
                                                val m = computeStageContainerExpandMorph(
                                                    progress = p,
                                                    rootWidthPx = rootWidthPx,
                                                    rootHeightPx = rootHeightPx,
                                                    miniLeftPx = miniBoundsRef.left,
                                                    miniTopPx = miniBoundsRef.top,
                                                    miniWidthPx = miniBoundsRef.width,
                                                    miniHeightPx = miniBoundsRef.height,
                                                )
                                                alpha = m.miniPlayerAlpha
                                                scaleX = 1f
                                                scaleY = 1f
                                            },
                                        onOpenStage = ::openStageSmoothly,
                                        onPrevious = { dispatchPlayerCommand("previous", 0L) },
                                        onTogglePlay = { dispatchPlayerCommand("toggle", 0L) },
                                        onNext = { dispatchPlayerCommand("next", 0L) },
                                        coverShapeStyle = coverShapeStyle,
                                        onSwipeUpStart = {
                                            if (hasTrack) {
                                                stageAnimJob?.cancel()
                                                dragProgressLive = stageProgress.value
                                                stageDragging = true
                                            }
                                        },
                                        onSwipeUpDelta = { deltaY ->
                                            dragProgressLive = computeNextStageProgress(dragProgressLive, deltaY, rootHeightPx)
                                        },
                                        onSwipeUpEnd = { velY ->
                                            val finalP = dragProgressLive
                                            val shouldOpen = resolveStageSettleTarget(finalP, velY, startedOpen = false)
                                            val initV = (-velY / rootHeightPx.coerceAtLeast(1f)).coerceIn(-6f, 6f)
                                            stageAnimJob?.cancel()
                                            stageDragging = false
                                            stageOpen = shouldOpen
                                            stageAnimJob = scope.launch {
                                                stageProgress.snapTo(finalP)
                                                stageProgress.animateTo(
                                                    targetValue = if (shouldOpen) 1f else 0f,
                                                    animationSpec = MystifySprings.droplet(),
                                                    initialVelocity = initV,
                                                )
                                            }
                                        },
                                    )
                                }
                                if (!useRail) {
                                    MystifyBottomBar(
                                        activeTab = activeTab,
                                        onSelectTab = { tab ->
                                            activeTab = tab
                                            navStack = emptyList()
                                            if (tab == MainTab.LIBRARY && libraryData == null && !libraryLoading) {
                                                loadLibrary(allowCache = true)
                                            }
                                        },
                                    )
                                }
                            }
                                } // end weight(1f) content Box

                                if (useTwoPane) {
                                    ExpandedNowPlayingPane(
                                        snapshot = snapshot,
                                        onOpenStage = ::openStageSmoothly,
                                        onPrev = { dispatchPlayerCommand("previous", 0L) },
                                        onTogglePlay = { dispatchPlayerCommand("toggle", 0L) },
                                        onNext = { dispatchPlayerCommand("next", 0L) },
                                        modifier = Modifier.padding(end = 10.dp, top = 10.dp, bottom = 10.dp),
                                    )
                                }
                            } // end adaptive Row
                        }
                    }
                    // In-window overlays refract the real captured full-scene backdrop pixels
                    // (matching StageScreen's proven Artwork Lightbox architecture).
                    CompositionLocalProvider(
                        LocalLiquidBackdrop provides rootSceneBackdrop,
                        LocalBackgroundBackdrop provides bgBackdropState,
                        LocalInsideContentBackdrop provides false,
                    ) {
                        LiquidOverlayLayer(state = rootOverlayHost)
                    }
                    }
                    }

                    // Beta Binary Delta Update Sheet
                    if (showUpdateSheet && updateOffer != null) {
                        LiquidGlassUpdateSheet(
                            offer = updateOffer!!,
                            downloading = updateDownloading,
                            progress = updateProgress,
                            readyApk = readyUpdateApk,
                            errorMessage = updateError,
                            onStartDownload = {
                                var targetOffer = updateOffer ?: return@LiquidGlassUpdateSheet
                                updateDownloading = true
                                updateError = null
                                scope.launch {
                                    // Re-check for a newer release before downloading so users jump straight to latest.
                                    val fresh = AppUpdater.checkForBetaUpdate(applicationContext)
                                    val freshOffer = fresh.offer
                                    val freshVer = freshOffer?.let { com.mystify.android.core.UpdatePolicy.parseSemVer(it.version) }
                                    val targetVer = com.mystify.android.core.UpdatePolicy.parseSemVer(targetOffer.version)
                                    if (fresh.ok && freshOffer != null && freshVer != null && targetVer != null && freshVer > targetVer) {
                                        targetOffer = freshOffer
                                        updateOffer = freshOffer
                                        showToast(getString(R.string.p96_update_switched))
                                    }
                                    val result = AppUpdater.downloadAndVerifyUpdate(
                                        context = this@MainActivity,
                                        offer = targetOffer,
                                    ) { p -> updateProgress = p }
                                    updateDownloading = false
                                    result.onSuccess { apk ->
                                        readyUpdateApk = apk
                                    }.onFailure { err ->
                                        updateError = LocalizedErrorMapper.localizeError(
                                            this@MainActivity,
                                            err.message,
                                            isOnline,
                                        ).ifBlank { getString(R.string.error_update_failed) }
                                    }
                                }
                            },
                            onInstallReady = { apk ->
                                if (!AppUpdater.canInstallPackages(applicationContext)) {
                                    showToast(getString(R.string.p9_install_perm_needed))
                                    AppUpdater.openInstallPermissionSettings(this@MainActivity)
                                } else {
                                    updateOffer?.let { off ->
                                        UpdateExperiencePrefs.savePendingReleaseNotes(
                                            applicationContext,
                                            off.version,
                                            off.releaseNotes,
                                        )
                                    }
                                    AppUpdater.launchApkInstaller(this@MainActivity, apk)
                                        .onFailure { updateError = getString(R.string.error_install_failed) }
                                }
                            },
                            onDismiss = {
                                updateOffer?.let { off ->
                                    UpdateExperiencePrefs.markDismissedTag(applicationContext, off.tag)
                                }
                                showUpdateSheet = false
                                updateError = null
                            },
                        )
                    } else if (showWhatsNewModal) {
                        LiquidGlassWhatsNewModal(
                            versionName = BuildConfig.VERSION_NAME,
                            highlights = defaultWhatsNewHighlights(BuildConfig.VERSION_NAME),
                            customNotes = UpdateExperiencePrefs.getPendingReleaseNotes(
                                applicationContext,
                                BuildConfig.VERSION_NAME,
                            ),
                            onDismiss = {
                                UpdateExperiencePrefs.markSeenVersionCode(applicationContext, BuildConfig.VERSION_CODE)
                                showWhatsNewModal = false
                            },
                        )
                    }

                    // Track Context Menu Sheet
                    activeMenu?.let { ctx ->
                        val t = ctx.track
                        val pl = ctx.playlist
                        val canRemove = pl != null && pl.isOwned && !t.uid.isNullOrEmpty()
                        TrackContextMenuSheet(
                            track = t,
                            isSaved = savedStates[t.uri],
                            canRemoveFromPlaylist = canRemove,
                            onDismiss = { activeMenu = null },
                            onPlayNext = {
                                scope.launch {
                                    val res = MystifyNative.queueTrack(t.uri, playNext = true)
                                    if (res.ok) showToast(getString(R.string.toast_added_next))
                                    else showToast(getString(R.string.toast_action_failed, localizeErr(res.error)))
                                }
                            },
                            onAddToQueue = {
                                scope.launch {
                                    val res = MystifyNative.queueTrack(t.uri, playNext = false)
                                    if (res.ok) showToast(getString(R.string.toast_added_queue))
                                    else showToast(getString(R.string.toast_action_failed, localizeErr(res.error)))
                                }
                            },
                            onToggleSave = {
                                val nextSaved = !(savedStates[t.uri] ?: false)
                                toggleSaved(t.uri, t.title, nextSaved)
                            },
                            onAddToPlaylist = {
                                if (libraryData == null) loadLibrary(allowCache = true)
                                trackForPlaylistSheet = t
                            },
                            onRemoveFromPlaylist = if (canRemove && pl != null) {
                                { removeTrackOptimistic(pl, t) }
                            } else null,
                            onExportTrack = if (t.uri.startsWith("spotify:track:")) {
                                {
                                    scope.launch {
                                        showToast(getString(R.string.p910_saving_audio))
                                        val res = LocalExportManager.exportTrackToPermanentFolder(applicationContext, t)
                                        if (res.ok) {
                                            showToast(getString(R.string.p910_saved_to_folder, res.folderLabel))
                                        } else {
                                            showToast(getString(R.string.toast_action_failed, localizeErr(res.error)))
                                        }
                                    }
                                }
                            } else null,
                            onGoToAlbum = if (t.albumUri.isNotEmpty()) {
                                { openRoute(AppRoute.Album(t.albumUri, t.album)) }
                            } else null,
                            onGoToArtist = if (t.artistUri.isNotEmpty()) {
                                { openRoute(AppRoute.Artist(t.artistUri, t.artists)) }
                            } else null,
                        )
                    }

                    // Save to Playlist Sheet (single track or multi-select batch)
                    val targetSaveUris = when {
                        trackForPlaylistSheet != null -> listOf(trackForPlaylistSheet!!.uri)
                        batchUrisForPlaylistSheet.isNotEmpty() -> batchUrisForPlaylistSheet
                        else -> emptyList()
                    }
                    if (targetSaveUris.isNotEmpty()) {
                        val playlists = libraryData?.items.orEmpty().filter {
                            it.kind == "playlist"
                        }
                        SaveToPlaylistSheet(
                            playlists = playlists,
                            loading = libraryLoading && playlists.isEmpty(),
                            onDismiss = {
                                trackForPlaylistSheet = null
                                batchUrisForPlaylistSheet = emptyList()
                            },
                            onSelectPlaylist = { pl ->
                                val urisToAdd = targetSaveUris
                                scope.launch {
                                    val res = MystifyNative.addToPlaylist(pl.uri, urisToAdd)
                                    if (res.ok) {
                                        playlistRefreshCounter++
                                        showToast(getString(R.string.toast_added_playlist, pl.name))
                                    } else {
                                        showToast(getString(R.string.toast_action_failed, localizeErr(res.error)))
                                    }
                                }
                            },
                            onCreateNew = {
                                pendingTrackAfterCreate = trackForPlaylistSheet
                                trackForPlaylistSheet = null
                                batchUrisForPlaylistSheet = emptyList()
                                showCreatePlaylistDialog = true
                            },
                        )
                    }

                    // Create Playlist Dialog
                    if (showCreatePlaylistDialog) {
                        CreatePlaylistDialog(
                            onDismiss = {
                                showCreatePlaylistDialog = false
                                pendingTrackAfterCreate = null
                            },
                            onCreate = { name ->
                                val pendingTrack = pendingTrackAfterCreate
                                showCreatePlaylistDialog = false
                                pendingTrackAfterCreate = null
                                scope.launch {
                                    val created = MystifyNative.createPlaylist(name)
                                    if (created.ok) {
                                        if (pendingTrack != null) {
                                            MystifyNative.addToPlaylist(created.uri, listOf(pendingTrack.uri))
                                            showToast(getString(R.string.toast_added_playlist, name))
                                        } else {
                                            showToast(getString(R.string.toast_created_playlist, name))
                                        }
                                        loadLibrary(allowCache = false)
                                    } else {
                                        showToast(getString(R.string.toast_action_failed, localizeErr(created.error)))
                                    }
                                }
                            },
                        )
                    }

                    // Full-screen Now Playing Stage overlay (continuous container expand/collapse anchored 1:1 to MiniPlayerBar)
                    if (isStageMounted) {
                        val effectiveLyricInactive = cssOverrides.lyricInactiveOpacity ?: lyricInactiveOpacity
                        val effectiveLyricGlow = cssOverrides.lyricGlowOpacity ?: lyricGlowIntensity
                        val expandBaseColor = extractedCoverPalette?.deepRgb?.let { Color(it or 0xFF000000.toInt()) }
                            ?: activeColorsForBg.bgBottom
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawBehind {
                                    val p = (if (stageDragging) dragProgressLive else stageProgress.value).coerceIn(0f, 1f)
                                    val m = computeStageContainerExpandMorph(
                                        progress = p,
                                        rootWidthPx = rootWidthPx,
                                        rootHeightPx = rootHeightPx,
                                        miniLeftPx = miniBoundsRef.left,
                                        miniTopPx = miniBoundsRef.top,
                                        miniWidthPx = miniBoundsRef.width,
                                        miniHeightPx = miniBoundsRef.height,
                                    )
                                    if (m.scrimAlpha > 0.005f) {
                                        drawRect(Color.Black.copy(alpha = m.scrimAlpha))
                                    }
                                },
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = (if (stageDragging) dragProgressLive else stageProgress.value).coerceIn(0f, 1f)
                                    val m = computeStageContainerExpandMorph(
                                        progress = p,
                                        rootWidthPx = rootWidthPx,
                                        rootHeightPx = rootHeightPx,
                                        miniLeftPx = miniBoundsRef.left,
                                        miniTopPx = miniBoundsRef.top,
                                        miniWidthPx = miniBoundsRef.width,
                                        miniHeightPx = miniBoundsRef.height,
                                    )
                                    alpha = m.surfaceAlpha
                                    if (p >= 0.995f) {
                                        clip = false
                                    } else {
                                        val rPx = m.cornerRadiusDp.dp.toPx()
                                        shape = object : Shape {
                                            override fun createOutline(
                                                size: androidx.compose.ui.geometry.Size,
                                                layoutDirection: LayoutDirection,
                                                density: Density,
                                            ): Outline = Outline.Rounded(
                                                RoundRect(
                                                    left = m.leftPx,
                                                    top = m.topPx,
                                                    right = m.leftPx + m.widthPx,
                                                    bottom = m.topPx + m.heightPx,
                                                    cornerRadius = CornerRadius(rPx, rPx),
                                                )
                                            )
                                        }
                                        clip = true
                                    }
                                }
                                .drawBehind {
                                    val p = (if (stageDragging) dragProgressLive else stageProgress.value).coerceIn(0f, 1f)
                                    if (p < 0.995f && p > 0.001f) {
                                        val m = computeStageContainerExpandMorph(
                                            progress = p,
                                            rootWidthPx = rootWidthPx,
                                            rootHeightPx = rootHeightPx,
                                            miniLeftPx = miniBoundsRef.left,
                                            miniTopPx = miniBoundsRef.top,
                                            miniWidthPx = miniBoundsRef.width,
                                            miniHeightPx = miniBoundsRef.height,
                                        )
                                        val rPx = m.cornerRadiusDp.dp.toPx()
                                        drawRoundRect(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(
                                                    expandBaseColor.copy(alpha = 0.96f),
                                                    activeColorsForBg.bgBottom.copy(alpha = 0.98f),
                                                ),
                                                startY = m.topPx,
                                                endY = m.topPx + m.heightPx,
                                            ),
                                            topLeft = Offset(m.leftPx, m.topPx),
                                            size = androidx.compose.ui.geometry.Size(m.widthPx, m.heightPx),
                                            cornerRadius = CornerRadius(rPx, rPx),
                                        )
                                    }
                                }
                                .drawWithContent {
                                    drawContent()
                                    val p = (if (stageDragging) dragProgressLive else stageProgress.value).coerceIn(0f, 1f)
                                    if (p in 0.005f..0.995f) {
                                        val m = computeStageContainerExpandMorph(
                                            progress = p,
                                            rootWidthPx = rootWidthPx,
                                            rootHeightPx = rootHeightPx,
                                            miniLeftPx = miniBoundsRef.left,
                                            miniTopPx = miniBoundsRef.top,
                                            miniWidthPx = miniBoundsRef.width,
                                            miniHeightPx = miniBoundsRef.height,
                                        )
                                        val rPx = m.cornerRadiusDp.dp.toPx()
                                        val rectTopLeft = Offset(m.leftPx, m.topPx)
                                        val rectSize = androidx.compose.ui.geometry.Size(m.widthPx, m.heightPx)
                                        if (m.glassVeilAlpha > 0.005f) {
                                            drawRoundRect(
                                                brush = Brush.verticalGradient(
                                                    colors = listOf(
                                                        Color.White.copy(alpha = m.glassVeilAlpha * 0.40f),
                                                        Color.Transparent,
                                                        Color.White.copy(alpha = m.glassVeilAlpha * 0.18f),
                                                    ),
                                                    startY = m.topPx,
                                                    endY = m.topPx + m.heightPx,
                                                ),
                                                topLeft = rectTopLeft,
                                                size = rectSize,
                                                cornerRadius = CornerRadius(rPx, rPx),
                                            )
                                        }
                                        if (m.glassRimAlpha > 0.01f) {
                                            drawRoundRect(
                                                brush = Brush.verticalGradient(
                                                    colors = listOf(
                                                        Color.White.copy(alpha = m.glassRimAlpha * 0.85f),
                                                        Color.White.copy(alpha = m.glassRimAlpha * 0.28f),
                                                        Color.White.copy(alpha = m.glassRimAlpha * 0.56f),
                                                    ),
                                                    startY = m.topPx,
                                                    endY = m.topPx + m.heightPx,
                                                ),
                                                topLeft = rectTopLeft,
                                                size = rectSize,
                                                cornerRadius = CornerRadius(rPx, rPx),
                                                style = Stroke(width = 1.6.dp.toPx()),
                                            )
                                        }
                                    }
                                },
                        ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = (if (stageDragging) dragProgressLive else stageProgress.value).coerceIn(0f, 1f)
                                    val m = computeStageContainerExpandMorph(
                                        progress = p,
                                        rootWidthPx = rootWidthPx,
                                        rootHeightPx = rootHeightPx,
                                        miniLeftPx = miniBoundsRef.left,
                                        miniTopPx = miniBoundsRef.top,
                                        miniWidthPx = miniBoundsRef.width,
                                        miniHeightPx = miniBoundsRef.height,
                                    )
                                    translationY = m.contentOffsetYPx
                                    scaleX = m.contentScale
                                    scaleY = m.contentScale
                                    alpha = m.stageContentAlpha
                                },
                        ) {
                        MystifyTheme(
                            skin = activeSkin,
                            preset = activePreset,
                            dynamicAccentColor = if (dynamicAccentEnabled) activeTrackRawColor else null,
                            dynamicCoverPalette = if (dynamicAccentEnabled) extractedCoverPalette else null,
                            galleryTheme = activeGalleryTheme,
                            cssOverrides = cssOverrides,
                            glassOpacityScale = glassOpacity,
                        ) {
                        StageScreen(
                            snapshot = snapshot,
                            audioQuality = audioQuality,
                            canvasEnabled = canvasEnabled,
                            visualizerEnabled = visualizerEnabled,
                            visualizerStyle = visualizerStyle,
                            visualizerPalette = visualizerPalette,
                            coverShapeStyle = coverShapeStyle,
                            showFurigana = showFurigana,
                            showRomanization = showRomanization,
                            lyricsOffsetMs = currentLyricsOffsetMs,
                            activeDevice = activeDevice,
                            perDeviceEqEnabled = perDeviceEqEnabled,
                            eqSettings = eqSettings,
                            appliedPreampDb = appliedPreampDb,
                            curveDb = eqCurveDb,
                            transitions = transitionsSettings,
                            sleepTimer = sleepTimer,
                            onDismiss = ::dismissStageSmoothly,
                            onOpenCast = {
                                dismissStageSmoothly()
                                openRoute(AppRoute.CastConnect())
                            },
                            onCommand = { action, value -> dispatchPlayerCommand(action, value) },
                            onSelectQuality = { opt ->
                                audioQuality = opt
                                scope.launch { MystifyNative.setAudioQuality(opt.index) }
                            },
                            onToggleFurigana = {
                                val next = !showFurigana
                                showFurigana = next
                                prefs.edit().putBoolean("lyrics_furigana", next).apply()
                            },
                            onToggleRomanization = {
                                val next = !showRomanization
                                showRomanization = next
                                prefs.edit().putBoolean("lyrics_romanization", next).apply()
                            },
                            onLyricsOffsetChange = { next ->
                                val clamped = next.coerceIn(-5000L, 5000L)
                                currentLyricsOffsetMs = clamped
                                if (activeTrackUri.isNotEmpty()) {
                                    prefs.edit().putLong("lyrics_offset_$activeTrackUri", clamped).apply()
                                }
                            },
                            onPerDeviceEqToggle = { enabled ->
                                perDeviceEqEnabled = enabled
                                prefs.edit().putBoolean("per_device_eq", enabled).apply()
                            },
                            onEqChange = { updated -> applyAndPersistEq(updated) },
                            onTransitionsChange = { updated -> applyAndPersistTransitions(updated) },
                            onSetSleepTimer = { mode -> sleepTimer = mode },
                            onToggleCanvas = {
                                val next = !canvasEnabled
                                canvasEnabled = next
                                prefs.edit().putBoolean("canvas_enabled", next).apply()
                            },
                            hideLyricsToolbar = hideLyricsToolbar,
                            lyricsProviderId = lyricsProvider.id,
                            lyricInactiveOpacity = effectiveLyricInactive,
                            lyricGlowIntensity = effectiveLyricGlow,
                            onExportTrack = {
                                val current = snapshot.nowPlaying ?: return@StageScreen
                                if (current.uri.startsWith("spotify:track:")) {
                                    scope.launch {
                                        showToast(getString(R.string.p910_saving_audio))
                                        val res = LocalExportManager.exportTrackToPermanentFolder(applicationContext, current)
                                        if (res.ok) {
                                            showToast(getString(R.string.p910_saved_to_folder, res.folderLabel))
                                        } else {
                                            showToast(getString(R.string.toast_action_failed, localizeErr(res.error)))
                                        }
                                    }
                                }
                            },
                            extractedCoverPalette = if (dynamicAccentEnabled) extractedCoverPalette else null,
                            isTransitioning = isStageTransitioning,
                            onSwipeDragStart = {
                                stageAnimJob?.cancel()
                                dragProgressLive = stageProgress.value
                                stageDragging = true
                            },
                            onSwipeDragDelta = { deltaY ->
                                dragProgressLive = computeNextStageProgress(dragProgressLive, deltaY, rootHeightPx)
                            },
                            onSwipeDragEnd = { velY ->
                                val finalP = dragProgressLive
                                val shouldOpen = resolveStageSettleTarget(finalP, velY, startedOpen = true)
                                val initV = (-velY / rootHeightPx.coerceAtLeast(1f)).coerceIn(-6f, 6f)
                                stageAnimJob?.cancel()
                                stageDragging = false
                                stageOpen = shouldOpen
                                stageAnimJob = scope.launch {
                                    stageProgress.snapTo(finalP)
                                    stageProgress.animateTo(
                                        targetValue = if (shouldOpen) 1f else 0f,
                                        animationSpec = MystifySprings.droplet(),
                                        initialVelocity = initV,
                                    )
                                }
                            },
                        )
                        }
                        }
                        }
                    }
                } else {
                    LoginScreen(
                        authState = authState,
                        proxyConfig = proxyConfig,
                        onSignInClick = { beginPairing() },
                        onRetryClick = { restoreAccount() },
                        onCancelPairing = {
                            pairingJob?.cancel()
                            authState = AuthUiState.Start(getString(R.string.sign_in_ready))
                        },
                        onApplyProxy = { updated ->
                            scope.launch {
                                val res = MystifyNative.setProxy(updated)
                                if (res.ok) {
                                    proxyConfig = updated
                                    restoreAccount()
                                } else {
                                    authState = AuthUiState.Start(localizeErr(res.error))
                                }
                            }
                        },
                    )
                }
                // Floating Liquid Glass toast capsule rendered above all app & Stage surfaces.
                LiquidGlassToastOverlay(state = rootToastHost)
                }
                }
            }
        }
    }
}
