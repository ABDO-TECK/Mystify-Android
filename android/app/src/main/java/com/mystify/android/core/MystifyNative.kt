package com.mystify.android.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * JNI gateway to the shared Rust library (`libmystify_android.so`).
 *
 * All blocking network/crypto calls run on [Dispatchers.IO]. Loading is guarded so host JVM
 * unit tests and Compose previews never crash when the Android native `.so` is absent.
 */
object MystifyNative {
    private const val LIBRARY_NAME = "mystify_android"

    val isLoaded: Boolean = try {
        System.loadLibrary(LIBRARY_NAME)
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    } catch (_: SecurityException) {
        false
    }

    @JvmStatic
    private external fun nativeCoreVersion(): String

    @JvmStatic
    private external fun nativeEngineInfoJson(): String

    @JvmStatic
    private external fun nativeInit(
        dataDir: String,
        storageKey: ByteArray,
        timeZone: String,
        acceptLanguage: String,
    ): String

    @JvmStatic
    private external fun nativeRestoreSession(): String

    @JvmStatic
    private external fun nativeStartDeviceLogin(): String

    @JvmStatic
    private external fun nativePollDeviceLogin(deviceCode: String): String

    @JvmStatic
    private external fun nativeLogout(): String

    @JvmStatic
    private external fun nativeGetProxy(): String

    @JvmStatic
    private external fun nativeSetProxy(settingsJson: String): String

    @JvmStatic
    private external fun nativeVerifyPlayPlay(): String

    @JvmStatic
    private external fun nativePlayerSnapshot(): String

    @JvmStatic
    private external fun nativeLoadLikedTracks(limit: Int): String

    @JvmStatic
    private external fun nativePlayLikedAt(index: Int): String

    @JvmStatic
    private external fun nativePlayTrackUri(uri: String): String

    @JvmStatic
    private external fun nativePlayerCommand(action: String, value: Long): String

    @JvmStatic
    private external fun nativeResumeSavedPlayback(
        trackJson: String,
        contextUri: String,
        contextLabel: String,
        positionMs: Long,
        shuffle: Boolean,
        repeat: String,
        autoPlay: Boolean,
    ): String

    @JvmStatic
    private external fun nativeSetAudioQuality(index: Int): String

    @JvmStatic
    private external fun nativeGetAudioQuality(): Int

    @JvmStatic
    private external fun nativeLoadHome(facet: String, useCache: Boolean): String

    @JvmStatic
    private external fun nativeSearch(query: String): String

    @JvmStatic
    private external fun nativeLoadLibrary(useCache: Boolean): String

    @JvmStatic
    private external fun nativeLoadAlbum(uri: String, useCache: Boolean): String

    @JvmStatic
    private external fun nativeLoadPlaylist(uri: String, useCache: Boolean): String

    @JvmStatic
    private external fun nativeLoadArtist(uri: String, useCache: Boolean): String

    @JvmStatic
    private external fun nativeLoadShow(uri: String, offset: Int, limit: Int, useCache: Boolean): String

    @JvmStatic
    private external fun nativePlayContext(contextUri: String, label: String, index: Int): String

    @JvmStatic
    private external fun nativeQueueTrack(uri: String, playNext: Boolean): String

    @JvmStatic
    private external fun nativeAreInLibrary(urisJson: String): String

    @JvmStatic
    private external fun nativeSetSaved(urisJson: String, saved: Boolean): String

    @JvmStatic
    private external fun nativeAddToPlaylist(playlistUri: String, trackUrisJson: String): String

    @JvmStatic
    private external fun nativeRemoveFromPlaylist(playlistUri: String, uidsJson: String): String

    @JvmStatic
    private external fun nativeCreatePlaylist(name: String): String

    @JvmStatic
    private external fun nativeSetLyricsProvider(provider: String): String

    @JvmStatic
    private external fun nativeLoadLyrics(trackUri: String, useCache: Boolean): String

    @JvmStatic
    private external fun nativeComputeReadings(linesJson: String): String

    @JvmStatic
    private external fun nativeLoadCanvas(trackUri: String): String

    @JvmStatic
    private external fun nativeConfigureEq(configJson: String): String

    @JvmStatic
    private external fun nativeSampleSpectrum(): String

    @JvmStatic
    private external fun nativeSetTransitions(configJson: String): String

    @JvmStatic
    private external fun nativeApplyMixTransition(configJson: String, preview: Boolean): String

    @JvmStatic
    private external fun nativeClearMix(contextUri: String): String

    @JvmStatic
    private external fun nativeListOfflineDownloads(): String

    @JvmStatic
    private external fun nativeSaveOfflinePlaylist(uri: String): String

    @JvmStatic
    private external fun nativeDownloadTrackPin(trackUri: String): String

    @JvmStatic
    private external fun nativeRemoveOfflinePlaylist(uri: String): String

    @JvmStatic
    private external fun nativeGetOfflinePlaylistTracks(uri: String): String

    @JvmStatic
    private external fun nativeExportTrack(trackUri: String, destDir: String): String

    @JvmStatic
    private external fun nativeScanLocalFolders(foldersJson: String): String

    @JvmStatic
    private external fun nativeLoadQuickDiscover(seedUri: String): String

    @JvmStatic
    private external fun nativeStartAiDj(prompt: String): String

    @JvmStatic
    private external fun nativeLoadNextAiDj(): String

    @JvmStatic
    private external fun nativeLoadFriends(): String

    @JvmStatic
    private external fun nativeLoadWhatsNew(days: Int): String

    @JvmStatic
    private external fun nativeListConnectDevices(): String

    @JvmStatic
    private external fun nativeTransferConnect(deviceId: String, play: Boolean): String

    @JvmStatic
    private external fun nativeConnectCommand(command: String, value: Long, deviceId: String): String

    @JvmStatic
    private external fun nativeDiscoverLanDevices(timeoutMs: Int): String

    @JvmStatic
    private external fun nativeStartCastSpeaker(speakerId: String): String

    @JvmStatic
    private external fun nativeCastUpnpTrack(deviceId: String): String

    @JvmStatic
    private external fun nativeUpnpCommand(action: String, value: Long): String

    @JvmStatic
    private external fun nativeGetCastStatus(): String

    @JvmStatic
    private external fun nativeJamResolveLink(rawLink: String): String

    @JvmStatic
    private external fun nativeJamState(): String

    @JvmStatic
    private external fun nativeJamStart(): String

    @JvmStatic
    private external fun nativeJamJoin(linkOrToken: String, listenOnHost: Boolean): String

    @JvmStatic
    private external fun nativeJamLeave(sessionId: String, endForAll: Boolean): String

    @JvmStatic
    private external fun nativeJamSetQueueOnly(sessionId: String, queueOnly: Boolean): String

    @JvmStatic
    private external fun nativeJamKick(sessionId: String, memberId: String): String

    @JvmStatic
    private external fun nativeSetPrivateSession(enabled: Boolean): String

    @JvmStatic
    private external fun nativeSha256File(path: String): String

    @JvmStatic
    private external fun nativeInspectDeltaHeader(patchPath: String): String

    @JvmStatic
    private external fun nativeApplyDeltaPatch(
        basePath: String,
        patchPath: String,
        outPath: String,
        expectedPatchSha256: String,
        expectedTargetSha256: String,
    ): String

    fun coreVersion(): String? = if (isLoaded) {
        runCatching { nativeCoreVersion() }.getOrNull()
    } else {
        null
    }

    fun engineInfoJson(): String? = if (isLoaded) {
        runCatching { nativeEngineInfoJson() }.getOrNull()
    } else {
        null
    }

    suspend fun init(
        dataDir: String,
        storageKey: ByteArray,
        timeZone: String,
        acceptLanguage: String,
    ): InitResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext InitResult(ok = false, error = "Rust core not loaded")
        runCatching {
            InitResult.parse(nativeInit(dataDir, storageKey, timeZone, acceptLanguage))
        }.getOrElse { InitResult(ok = false, error = it.message ?: "Init failed") }
    }

    suspend fun restoreSession(): RestoreResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext RestoreResult(ok = false, error = "Rust core not loaded")
        runCatching {
            RestoreResult.parse(nativeRestoreSession())
        }.getOrElse { RestoreResult(ok = false, error = it.message ?: "Restore failed") }
    }

    suspend fun startDeviceLogin(): DeviceCodeResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext DeviceCodeResult(ok = false, error = "Rust core not loaded")
        runCatching {
            DeviceCodeResult.parse(nativeStartDeviceLogin())
        }.getOrElse { DeviceCodeResult(ok = false, error = it.message ?: "Device login failed") }
    }

    suspend fun pollDeviceLogin(deviceCode: String): PollResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext PollResult(status = PollStatus.ERROR, error = "Rust core not loaded")
        runCatching {
            PollResult.parse(nativePollDeviceLogin(deviceCode))
        }.getOrElse { PollResult(status = PollStatus.ERROR, retryable = true, error = it.message) }
    }

    suspend fun logout(): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching {
            SimpleResult.parse(nativeLogout())
        }.getOrElse { SimpleResult(ok = false, error = it.message ?: "Logout failed") }
    }

    suspend fun getProxy(): ProxyConfig = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext ProxyConfig()
        runCatching {
            ProxyConfig.parse(nativeGetProxy())
        }.getOrDefault(ProxyConfig())
    }

    suspend fun setProxy(config: ProxyConfig): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching {
            SimpleResult.parse(nativeSetProxy(config.toJson()))
        }.getOrElse { SimpleResult(ok = false, error = it.message ?: "Failed saving proxy") }
    }

    suspend fun verifyPlayPlay(): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching {
            SimpleResult.parse(nativeVerifyPlayPlay(), detailKey = "protocol")
        }.getOrElse { SimpleResult(ok = false, error = it.message ?: "PlayPlay check failed") }
    }

    suspend fun playerSnapshot(): PlayerSnapshot = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext PlayerSnapshot()
        runCatching { PlayerSnapshot.parse(nativePlayerSnapshot()) }.getOrDefault(PlayerSnapshot())
    }

    suspend fun loadLikedTracks(limit: Int = 50): LikedTracksResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext LikedTracksResult(ok = false, error = "Rust core not loaded")
        runCatching {
            LikedTracksResult.parse(nativeLoadLikedTracks(limit))
        }.getOrElse { LikedTracksResult(ok = false, error = it.message ?: "Failed loading Liked Songs") }
    }

    suspend fun playLikedAt(index: Int): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching {
            SimpleResult.parse(nativePlayLikedAt(index))
        }.getOrElse { SimpleResult(ok = false, error = it.message ?: "Playback failed") }
    }

    suspend fun playTrackUri(uri: String): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching {
            SimpleResult.parse(nativePlayTrackUri(uri))
        }.getOrElse { SimpleResult(ok = false, error = it.message ?: "Playback failed") }
    }

    suspend fun playerCommand(action: String, value: Long = 0L): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching {
            SimpleResult.parse(nativePlayerCommand(action, value))
        }.getOrElse { SimpleResult(ok = false, error = it.message ?: "Command failed") }
    }

    /**
     * Non-blocking direct JNI command dispatch safe to invoke from `Service.onDestroy()`.
     * The Rust side only enqueues on an unbounded `mpsc::Sender` and never blocks on I/O.
     */
    fun playerCommandImmediate(action: String, value: Long = 0L): Boolean {
        if (!isLoaded) return false
        return runCatching {
            SimpleResult.parse(nativePlayerCommand(action, value)).ok
        }.getOrDefault(false)
    }

    suspend fun setAudioQuality(index: Int): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching {
            SimpleResult.parse(nativeSetAudioQuality(index), detailKey = "label")
        }.getOrElse { SimpleResult(ok = false, error = it.message ?: "Quality update failed") }
    }

    suspend fun getAudioQuality(): AudioQualityOption = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext AudioQualityOption.AUTO
        runCatching { AudioQualityOption.fromIndex(nativeGetAudioQuality()) }.getOrDefault(AudioQualityOption.AUTO)
    }

    suspend fun loadHome(facet: String = "", useCache: Boolean = false): HomePageData = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext HomePageData(ok = false, error = "Rust core not loaded")
        runCatching { HomePageData.parse(nativeLoadHome(facet, useCache)) }
            .getOrElse { HomePageData(ok = false, error = it.message ?: "Failed loading home") }
    }

    suspend fun search(query: String): SearchPageData = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SearchPageData(ok = false, error = "Rust core not loaded")
        runCatching { SearchPageData.parse(nativeSearch(query)) }
            .getOrElse { SearchPageData(ok = false, error = it.message ?: "Search failed") }
    }

    suspend fun loadLibrary(useCache: Boolean = false): LibraryPageData = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext LibraryPageData(ok = false, error = "Rust core not loaded")
        runCatching { LibraryPageData.parse(nativeLoadLibrary(useCache)) }
            .getOrElse { LibraryPageData(ok = false, error = it.message ?: "Failed loading library") }
    }

    suspend fun loadAlbum(uri: String, useCache: Boolean = false): AlbumPageData = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext AlbumPageData(ok = false, error = "Rust core not loaded")
        runCatching { AlbumPageData.parse(nativeLoadAlbum(uri, useCache)) }
            .getOrElse { AlbumPageData(ok = false, error = it.message ?: "Failed loading album") }
    }

    suspend fun loadPlaylist(uri: String, useCache: Boolean = false): PlaylistPageData = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext PlaylistPageData(ok = false, error = "Rust core not loaded")
        runCatching { PlaylistPageData.parse(nativeLoadPlaylist(uri, useCache)) }
            .getOrElse { PlaylistPageData(ok = false, error = it.message ?: "Failed loading playlist") }
    }

    suspend fun loadArtist(uri: String, useCache: Boolean = false): ArtistPageData = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext ArtistPageData(ok = false, error = "Rust core not loaded")
        runCatching { ArtistPageData.parse(nativeLoadArtist(uri, useCache)) }
            .getOrElse { ArtistPageData(ok = false, error = it.message ?: "Failed loading artist") }
    }

    suspend fun loadShow(
        uri: String,
        offset: Int = 0,
        limit: Int = 40,
        useCache: Boolean = false,
    ): ShowPageData = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext ShowPageData(ok = false, error = "Rust core not loaded")
        runCatching { ShowPageData.parse(nativeLoadShow(uri, offset, limit, useCache)) }
            .getOrElse { ShowPageData(ok = false, error = it.message ?: "Failed loading show") }
    }

    suspend fun playContext(contextUri: String, label: String, index: Int): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching { SimpleResult.parse(nativePlayContext(contextUri, label, index)) }
            .getOrElse { SimpleResult(ok = false, error = it.message ?: "Playback failed") }
    }

    suspend fun queueTrack(uri: String, playNext: Boolean): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching { SimpleResult.parse(nativeQueueTrack(uri, playNext)) }
            .getOrElse { SimpleResult(ok = false, error = it.message ?: "Queue failed") }
    }

    suspend fun areInLibrary(uris: List<String>): SavedMapResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SavedMapResult(ok = false, error = "Rust core not loaded")
        runCatching { SavedMapResult.parse(nativeAreInLibrary(urisToJsonArray(uris))) }
            .getOrElse { SavedMapResult(ok = false, error = it.message ?: "Library lookup failed") }
    }

    suspend fun setSaved(uris: List<String>, saved: Boolean): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching { SimpleResult.parse(nativeSetSaved(urisToJsonArray(uris), saved)) }
            .getOrElse { SimpleResult(ok = false, error = it.message ?: "Failed updating library") }
    }

    suspend fun addToPlaylist(playlistUri: String, trackUris: List<String>): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching { SimpleResult.parse(nativeAddToPlaylist(playlistUri, urisToJsonArray(trackUris))) }
            .getOrElse { SimpleResult(ok = false, error = it.message ?: "Failed adding to playlist") }
    }

    suspend fun removeFromPlaylist(playlistUri: String, uids: List<String>): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching { SimpleResult.parse(nativeRemoveFromPlaylist(playlistUri, urisToJsonArray(uids))) }
            .getOrElse { SimpleResult(ok = false, error = it.message ?: "Failed removing from playlist") }
    }

    suspend fun createPlaylist(name: String): CreatePlaylistResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext CreatePlaylistResult(ok = false, error = "Rust core not loaded")
        runCatching { CreatePlaylistResult.parse(nativeCreatePlaylist(name)) }
            .getOrElse { CreatePlaylistResult(ok = false, error = it.message ?: "Failed creating playlist") }
    }

    suspend fun setLyricsProvider(provider: String): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching { SimpleResult.parse(nativeSetLyricsProvider(provider)) }
            .getOrElse { SimpleResult(ok = false, error = it.message ?: "Failed setting lyrics provider") }
    }

    suspend fun loadLyrics(trackUri: String, useCache: Boolean = false): LyricsData = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext LyricsData(ok = false, error = "Rust core not loaded")
        runCatching { LyricsData.parse(nativeLoadLyrics(trackUri, useCache)) }
            .getOrElse { LyricsData(ok = false, error = it.message ?: "Failed loading lyrics") }
    }

    suspend fun loadCanvas(trackUri: String): CanvasData = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext CanvasData(ok = false, error = "Rust core not loaded")
        runCatching { CanvasData.parse(nativeLoadCanvas(trackUri)) }
            .getOrElse { CanvasData(ok = false, error = it.message ?: "Failed loading canvas") }
    }

    suspend fun configureEq(settings: EqSettings): EqApplyResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext EqApplyResult(ok = false, error = "Rust core not loaded")
        runCatching { EqApplyResult.parse(nativeConfigureEq(settings.toJson())) }
            .getOrElse { EqApplyResult(ok = false, error = it.message ?: "EQ update failed") }
    }

    suspend fun sampleSpectrum(): SpectrumFrame = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SpectrumFrame()
        runCatching { SpectrumFrame.parse(nativeSampleSpectrum()) }
            .getOrDefault(SpectrumFrame())
    }

    suspend fun setTransitions(settings: TransitionsSettings): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching { SimpleResult.parse(nativeSetTransitions(settings.toJson())) }
            .getOrElse { SimpleResult(ok = false, error = it.message ?: "Transitions update failed") }
    }

    suspend fun applyMixTransition(settings: MixPairSettings, preview: Boolean): MixApplyResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext MixApplyResult(ok = false, error = "Rust core not loaded")
        runCatching { MixApplyResult.parse(nativeApplyMixTransition(settings.toJson(), preview)) }
            .getOrElse { MixApplyResult(ok = false, error = it.message ?: "Mix update failed") }
    }

    suspend fun clearMix(contextUri: String): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching { SimpleResult.parse(nativeClearMix(contextUri)) }
            .getOrElse { SimpleResult(ok = false, error = it.message ?: "Clear mix failed") }
    }

    suspend fun listOfflineDownloads(): OfflineDownloadsList = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext OfflineDownloadsList(ok = false, error = "Rust core not loaded")
        runCatching { OfflineDownloadsList.parse(nativeListOfflineDownloads()) }
            .getOrElse { OfflineDownloadsList(ok = false, error = it.message ?: "Failed listing downloads") }
    }

    suspend fun saveOfflinePlaylist(uri: String): SaveOfflineResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SaveOfflineResult(ok = false, error = "Rust core not loaded")
        runCatching { SaveOfflineResult.parse(nativeSaveOfflinePlaylist(uri)) }
            .getOrElse { SaveOfflineResult(ok = false, error = it.message ?: "Failed saving offline playlist") }
    }

    suspend fun downloadTrackPin(trackUri: String): DownloadPinResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext DownloadPinResult(ok = false, error = "Rust core not loaded")
        runCatching { DownloadPinResult.parse(nativeDownloadTrackPin(trackUri)) }
            .getOrElse { DownloadPinResult(ok = false, error = it.message ?: "Failed downloading track") }
    }

    suspend fun removeOfflinePlaylist(uri: String): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching { SimpleResult.parse(nativeRemoveOfflinePlaylist(uri)) }
            .getOrElse { SimpleResult(ok = false, error = it.message ?: "Failed removing download") }
    }

    suspend fun getOfflinePlaylistTracks(uri: String): PlaylistPageData = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext PlaylistPageData(ok = false, error = "Rust core not loaded")
        runCatching { PlaylistPageData.parse(nativeGetOfflinePlaylistTracks(uri)) }
            .getOrElse { PlaylistPageData(ok = false, error = it.message ?: "Failed loading offline playlist") }
    }

    suspend fun exportTrack(trackUri: String, destDir: String): ExportTrackResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext ExportTrackResult(ok = false, error = "Rust core not loaded")
        runCatching { ExportTrackResult.parse(nativeExportTrack(trackUri, destDir)) }
            .getOrElse { ExportTrackResult(ok = false, error = it.message ?: "Export failed") }
    }

    suspend fun scanLocalFolders(folders: List<String>): LocalFilesResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext LocalFilesResult(ok = false, error = "Rust core not loaded")
        runCatching { LocalFilesResult.parse(nativeScanLocalFolders(urisToJsonArray(folders))) }
            .getOrElse { LocalFilesResult(ok = false, error = it.message ?: "Local scan failed") }
    }

    suspend fun loadQuickDiscover(seedUri: String = ""): QuickDiscoverResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext QuickDiscoverResult(ok = false, error = "Rust core not loaded")
        runCatching { QuickDiscoverResult.parse(nativeLoadQuickDiscover(seedUri)) }
            .getOrElse { QuickDiscoverResult(ok = false, error = it.message ?: "Discover failed") }
    }

    suspend fun startAiDj(prompt: String = ""): AiDjResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext AiDjResult(ok = false, error = "Rust core not loaded")
        runCatching { AiDjResult.parse(nativeStartAiDj(prompt)) }
            .getOrElse { AiDjResult(ok = false, error = it.message ?: "AI DJ failed") }
    }

    suspend fun loadNextAiDj(): AiDjResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext AiDjResult(ok = false, error = "Rust core not loaded")
        runCatching { AiDjResult.parse(nativeLoadNextAiDj()) }
            .getOrElse { AiDjResult(ok = false, error = it.message ?: "AI DJ next set failed") }
    }

    suspend fun loadFriends(): FriendsResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext FriendsResult(ok = false, error = "Rust core not loaded")
        runCatching { FriendsResult.parse(nativeLoadFriends()) }
            .getOrElse { FriendsResult(ok = false, error = it.message ?: "Friends load failed") }
    }

    suspend fun loadWhatsNew(days: Int = 60): WhatsNewResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext WhatsNewResult(ok = false, error = "Rust core not loaded")
        runCatching { WhatsNewResult.parse(nativeLoadWhatsNew(days)) }
            .getOrElse { WhatsNewResult(ok = false, error = it.message ?: "What's New load failed") }
    }

    suspend fun listConnectDevices(): ConnectDevicesResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext ConnectDevicesResult(ok = false, error = "Rust core not loaded")
        runCatching { ConnectDevicesResult.parse(nativeListConnectDevices()) }
            .getOrElse { ConnectDevicesResult(ok = false, error = it.message ?: "Connect devices failed") }
    }

    suspend fun transferConnect(deviceId: String, play: Boolean = true): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching { SimpleResult.parse(nativeTransferConnect(deviceId, play)) }
            .getOrElse { SimpleResult(ok = false, error = it.message ?: "Transfer failed") }
    }

    suspend fun connectCommand(command: String, value: Long = 0L, deviceId: String = ""): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching { SimpleResult.parse(nativeConnectCommand(command, value, deviceId)) }
            .getOrElse { SimpleResult(ok = false, error = it.message ?: "Remote command failed") }
    }

    suspend fun discoverLanDevices(timeoutMs: Int = 2500): LanDevicesResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext LanDevicesResult(ok = false, error = "Rust core not loaded")
        runCatching { LanDevicesResult.parse(nativeDiscoverLanDevices(timeoutMs)) }
            .getOrElse { LanDevicesResult(ok = false, error = it.message ?: "LAN scan failed") }
    }

    suspend fun startCastSpeaker(speakerId: String): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching { SimpleResult.parse(nativeStartCastSpeaker(speakerId), detailKey = "name") }
            .getOrElse { SimpleResult(ok = false, error = it.message ?: "Cast launch failed") }
    }

    suspend fun castUpnpTrack(deviceId: String): CastSessionStatus = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext CastSessionStatus(error = "Rust core not loaded")
        runCatching { CastSessionStatus.parse(nativeCastUpnpTrack(deviceId)) }
            .getOrElse { CastSessionStatus(error = it.message ?: "UPnP cast failed") }
    }

    suspend fun upnpCommand(action: String, value: Long = 0L): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching { SimpleResult.parse(nativeUpnpCommand(action, value)) }
            .getOrElse { SimpleResult(ok = false, error = it.message ?: "UPnP command failed") }
    }

    suspend fun getCastStatus(): CastSessionStatus = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext CastSessionStatus()
        runCatching { CastSessionStatus.parse(nativeGetCastStatus()) }.getOrDefault(CastSessionStatus())
    }

    suspend fun jamResolveLink(rawLink: String): JamStateResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext JamStateResult(ok = false, error = "Rust core not loaded")
        runCatching { JamStateResult.parse(nativeJamResolveLink(rawLink)) }
            .getOrElse { JamStateResult(ok = false, error = it.message ?: "Invalid Jam link") }
    }

    suspend fun jamState(): JamStateResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext JamStateResult(ok = false, error = "Rust core not loaded")
        runCatching { JamStateResult.parse(nativeJamState()) }
            .getOrElse { JamStateResult(ok = false, error = it.message ?: "Failed checking Jam") }
    }

    suspend fun jamStart(): JamStateResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext JamStateResult(ok = false, error = "Rust core not loaded")
        runCatching { JamStateResult.parse(nativeJamStart()) }
            .getOrElse { JamStateResult(ok = false, error = it.message ?: "Failed starting Jam") }
    }

    suspend fun jamJoin(linkOrToken: String, listenOnHost: Boolean): JamStateResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext JamStateResult(ok = false, error = "Rust core not loaded")
        runCatching { JamStateResult.parse(nativeJamJoin(linkOrToken, listenOnHost)) }
            .getOrElse { JamStateResult(ok = false, error = it.message ?: "Failed joining Jam") }
    }

    suspend fun jamLeave(sessionId: String, endForAll: Boolean): JamStateResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext JamStateResult(ok = false, error = "Rust core not loaded")
        runCatching { JamStateResult.parse(nativeJamLeave(sessionId, endForAll)) }
            .getOrElse { JamStateResult(ok = false, error = it.message ?: "Failed leaving Jam") }
    }

    suspend fun jamSetQueueOnly(sessionId: String, queueOnly: Boolean): JamStateResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext JamStateResult(ok = false, error = "Rust core not loaded")
        runCatching { JamStateResult.parse(nativeJamSetQueueOnly(sessionId, queueOnly)) }
            .getOrElse { JamStateResult(ok = false, error = it.message ?: "Failed updating Jam permissions") }
    }

    suspend fun jamKick(sessionId: String, memberId: String): JamStateResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext JamStateResult(ok = false, error = "Rust core not loaded")
        runCatching { JamStateResult.parse(nativeJamKick(sessionId, memberId)) }
            .getOrElse { JamStateResult(ok = false, error = it.message ?: "Failed removing member") }
    }

    suspend fun resumeSavedPlayback(
        state: SavedPlaybackState,
        autoPlay: Boolean,
    ): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching {
            SimpleResult.parse(
                nativeResumeSavedPlayback(
                    trackJson = state.trackToJson(),
                    contextUri = state.contextUri,
                    contextLabel = state.contextLabel,
                    positionMs = state.positionMs,
                    shuffle = state.shuffle,
                    repeat = state.repeat,
                    autoPlay = autoPlay,
                )
            )
        }.getOrElse { SimpleResult(ok = false, error = it.message ?: "Failed resuming playback") }
    }

    suspend fun setPrivateSession(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext false
        runCatching {
            org.json.JSONObject(nativeSetPrivateSession(enabled)).optBoolean("ok", false)
        }.getOrDefault(false)
    }

    suspend fun sha256File(path: String): String? = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext null
        runCatching {
            val obj = org.json.JSONObject(nativeSha256File(path))
            if (obj.optBoolean("ok", false)) obj.optString("sha256").takeIf { it.length == 64 } else null
        }.getOrNull()
    }

    suspend fun applyDeltaPatch(
        basePath: String,
        patchPath: String,
        outPath: String,
        expectedPatchSha256: String,
        expectedTargetSha256: String,
    ): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching {
            SimpleResult.parse(
                nativeApplyDeltaPatch(basePath, patchPath, outPath, expectedPatchSha256, expectedTargetSha256),
                detailKey = "target_sha256",
            )
        }.getOrElse { SimpleResult(ok = false, error = it.message ?: "Delta patch failed") }
    }
}
