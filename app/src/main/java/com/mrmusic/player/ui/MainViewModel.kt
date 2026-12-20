package com.mrmusic.player.ui

import android.app.Application
import android.content.ComponentName
import android.graphics.BitmapFactory
import androidx.palette.graphics.Palette
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.mrmusic.player.MrMusicApp
import com.mrmusic.player.core.model.AppSettings
import com.mrmusic.player.core.model.ArchiveInfo
import com.mrmusic.player.core.model.HomeFilter
import com.mrmusic.player.core.model.Screen
import com.mrmusic.player.core.model.SearchFilter
import com.mrmusic.player.core.model.Track
import com.mrmusic.player.core.model.UiState
import com.mrmusic.player.core.model.UpdateInfo
import com.mrmusic.player.playback.PlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.net.URLEncoder

@OptIn(UnstableApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as MrMusicApp).container
    private val _state = MutableStateFlow(UiState())
    val state = _state.asStateFlow()
    private val _position = MutableStateFlow(0L)
    /** Playback position kept out of UiState so only the seek bar / lyrics recompose on each tick. */
    val position = _position.asStateFlow()
    private var controller: MediaController? = null

    init {
        viewModelScope.launch {
            container.library.tracksFlow.collect { list ->
                _state.update { s ->
                    s.copy(
                        tracks = list,
                        archive = s.archive.copy(
                            trackCount = list.size,
                            codecCounts = list.groupingBy { it.codec }.eachCount()
                        )
                    )
                }
            }
        }
        viewModelScope.launch {
            container.settings.settings.collect { settings -> _state.update { it.copy(settings = settings) } }
        }
        connectController()
        viewModelScope.launch { refreshHealth() }
        if (!container.settings.placementConfirmed()) _state.update { it.copy(showPlacementDialog = true) }
        viewModelScope.launch {
            while (isActive) {
                delay(250L)
                _position.value = controller?.currentPosition ?: 0L
            }
        }
        if (container.settings.settings.value.autoIndex && container.archive.assetBundleExists()) {
            viewModelScope.launch {
                val file = container.archive.ensureBundledArchive { }
                if (file != null) runIndex(file, "bundle.zip")
            }
        }
    }

    private fun connectController() {
        val context = getApplication<Application>()
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            controller = try {
                future.get()
            } catch (_: Exception) {
                null
            }
            controller?.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) = _state.update { it.copy(isPlaying = isPlaying) }
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = syncPlayerState()
                override fun onShuffleModeEnabledChanged(shuffle: Boolean) = _state.update { it.copy(shuffle = shuffle) }
                override fun onRepeatModeChanged(repeatMode: Int) = _state.update { it.copy(repeatMode = repeatMode) }
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) _state.update { it.copy(isPlaying = false) }
                }
            })
            syncPlayerState()
        }, MoreExecutors.directExecutor())
    }

    private fun syncPlayerState() {
        val ctl = controller ?: return
        val id = ctl.currentMediaItem?.mediaId
        val track = _state.value.tracks.firstOrNull { it.id == id }
        _state.update {
            it.copy(
                controller = ctl,
                isPlaying = ctl.isPlaying,
                shuffle = ctl.shuffleModeEnabled,
                repeatMode = ctl.repeatMode,
                currentTrack = track ?: it.currentTrack
            )
        }
        if (track != null && track.id != _state.value.accentTrackId) {
            _state.update { it.copy(accentTrackId = track.id) }
            updateAccent(track)
        }
    }

    // ---------- Navigation / filters ----------

    fun setScreen(screen: Screen) = _state.update { it.copy(screen = screen) }
    fun setQuery(query: String) = _state.update { it.copy(query = query) }
    fun setHomeFilter(filter: HomeFilter) = _state.update { it.copy(homeFilter = filter) }
    fun setSearchFilter(filter: SearchFilter) = _state.update { it.copy(searchFilter = filter) }

    // ---------- Playback ----------

    private fun mediaItems(queue: List<Track>): List<MediaItem> = queue.map { track ->
        val uri = if (track.source == "LOCAL" && !track.localUri.isNullOrBlank()) {
            Uri.parse(track.localUri)
        } else {
            val encoded = URLEncoder.encode(track.entryName, "UTF-8")
            "mrmusic://track/${track.id}".toUri()
                .buildUpon().appendQueryParameter("entry", encoded).appendQueryParameter("id", track.id).build()
        }
        MediaItem.Builder()
            .setUri(uri)
            .setMediaId(track.id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.displayTitle)
                    .setArtist(track.displayArtist)
                    .setAlbumTitle(track.displayAlbum)
                    .build()
            )
            .build()
    }

    private fun updateAccent(track: Track?) {
        val path = track?.thumbnailPath ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val bitmap = BitmapFactory.decodeFile(path) ?: return@launch
            val palette = Palette.from(bitmap).generate()
            val accent = (palette.vibrantSwatch ?: palette.dominantSwatch ?: palette.mutedSwatch)?.rgb
            if (accent != null) _state.update { it.copy(accentColor = accent) }
        }
    }

    fun play(track: Track, queue: List<Track> = _state.value.tracks) {
        val ctl = controller
        if (ctl == null) {
            snack("Player is still connecting…")
            return
        }
        if (queue.isEmpty()) {
            snack("Index the ZIP first")
            return
        }
        val index = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        ctl.setMediaItems(mediaItems(queue), index, 0L)
        ctl.prepare()
        ctl.play()
        _state.update { it.copy(queue = queue, currentTrack = track, accentTrackId = track.id) }
        updateAccent(track)
    }

    /** Imports songs from the phone's MediaStore into the local library. */
    fun scanDevice() = viewModelScope.launch {
        if (!container.deviceScanner.hasPermission()) {
            snack("Storage permission is required")
            return@launch
        }
        snack("Scanning phone music…")
        val found = container.deviceScanner.scan()
        container.library.replaceLocal(found)
        refreshArchiveStats()
        _state.update { it.copy(snackbar = "Imported ${found.size} songs from this phone") }
    }

    fun togglePlay() {
        val ctl = controller ?: return
        if (ctl.isPlaying) ctl.pause() else ctl.play()
    }

    fun next() = controller?.seekToNextMediaItem()

    fun previous() = controller?.seekToPreviousMediaItem()

    fun seek(ms: Long) = controller?.seekTo(ms)

    fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun cycleRepeat() {
        controller?.let { ctl ->
            ctl.repeatMode = when (ctl.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun moveQueue(from: Int, to: Int) {
        val queue = _state.value.queue.toMutableList()
        if (from !in queue.indices || to !in queue.indices || from == to) return
        val item = queue.removeAt(from)
        queue.add(to, item)
        val ctl = controller ?: return
        val currentIndex = ctl.currentMediaItemIndex
        ctl.setMediaItems(mediaItems(queue), currentIndex, ctl.currentPosition)
        _state.update { it.copy(queue = queue) }
    }

    // ---------- Archive ----------

    fun clearCache() {
        container.extraction.clear()
        refreshArchiveStats()
        snack("Temporary audio cache cleared")
    }

    private fun refreshArchiveStats(limitBytes: Long? = null) {
        val (bytes, count) = container.extraction.stats()
        _state.update { s ->
            val limit = limitBytes ?: s.settings.cacheLimitMb * 1024L * 1024L
            s.copy(
                archive = s.archive.copy(
                    cacheBytes = bytes,
                    cacheLimitBytes = limit,
                    cachedTrackCount = count,
                    localZipBytes = if (container.archive.localZip.exists()) container.archive.localZip.length() else 0L,
                    status = if (s.archive.trackCount > 0) "Indexed & cached (${s.archive.trackCount} songs)" else s.archive.status
                )
            )
        }
    }

    fun reindex() = viewModelScope.launch {
        val file = container.archive.ensureBundledArchive { progress ->
            _state.update { it.copy(indexMessage = "Copying bundle.zip… ${(progress * 100).toInt()}%") }
        }
        if (file == null) {
            snack("bundle.zip not found in assets/")
            return@launch
        }
        runIndex(file, "bundle.zip")
    }

    fun pickedZip(uri: Uri) = viewModelScope.launch {
        val file = withContext(Dispatchers.IO) { container.archive.usePickedZip(uri) }
        if (file == null) {
            snack("Could not read the selected ZIP")
            return@launch
        }
        runIndex(file, uri.toString().substringAfterLast('/'))
    }

    private suspend fun runIndex(file: File, name: String) {
        _state.update { it.copy(isIndexing = true, indexProgress = 0f, indexMessage = "Preparing archive…") }
        val result = container.archive.index(file) { progress, entry ->
            _state.update { it.copy(indexProgress = progress, indexMessage = "Indexing $entry") }
        }
        container.library.replaceAll(result.tracks)
        refreshArchiveStats()
        _state.update {
            it.copy(
                isIndexing = false,
                indexMessage = "Indexed ${result.tracks.size} tracks",
                archive = it.archive.copy(
                    name = name,
                    totalBytes = file.length(),
                    indexedAt = System.currentTimeMillis(),
                    trackCount = result.tracks.size,
                    codecCounts = result.tracks.groupingBy { it.codec }.eachCount(),
                    skippedCount = result.skipped,
                    status = "Indexed & cached (${result.tracks.size} songs)"
                ),
                snackbar = "Indexed ${result.tracks.size} tracks · ${result.skipped} skipped"
            )
        }
        refreshHealth()
    }

    // ---------- Settings ----------

    fun updateSettings(block: (AppSettings) -> AppSettings) = container.settings.update(block)

    fun setCacheLimit(mb: Int) {
        updateSettings { it.copy(cacheLimitMb = mb) }
        refreshArchiveStats(mb * 1024L * 1024L)
    }

    // ---------- Health / placement ----------

    suspend fun refreshHealth() {
        val report = container.health.report()
        _state.update { it.copy(health = report) }
    }

    fun placementYes() {
        container.settings.markPlacementConfirmed()
        _state.update { it.copy(showPlacementDialog = false) }
    }

    fun placementCheck() = viewModelScope.launch {
        refreshHealth()
        snack(_state.value.health?.summary ?: "Health check complete")
    }

    fun placementSkip() = _state.update { it.copy(showPlacementDialog = false) }

    // ---------- Updates ----------

    fun checkUpdate() = viewModelScope.launch {
        _state.update { it.copy(update = UpdateInfo(), snackbar = "Checking for updates…") }
        val info = container.update.check()
        val snoozed = container.settings.settings.value.snoozedVersion
        val shown = if (info.available && snoozed == info.tagName) info.copy(available = false) else info
        _state.update { it.copy(update = shown) }
    }

    fun snoozeUpdate() {
        val tag = _state.value.update.tagName
        updateSettings { it.copy(snoozedVersion = tag) }
        snack("Update snoozed until $tag")
    }

    fun downloadUpdate() = viewModelScope.launch {
        val info = _state.value.update
        if (info.apkUrl.isBlank()) {
            snack("This release has no APK asset")
            return@launch
        }
        _state.update { it.copy(updateDownloading = true, updateProgress = 0f) }
        val fileName = "mr-music-${info.tagName.replace(Regex("[^A-Za-z0-9._-]"), "_")}.apk"
        val file = container.update.download(info.apkUrl, fileName) { progress ->
            _state.update { it.copy(updateProgress = progress) }
        }
        _state.update { it.copy(updateDownloading = false) }
        if (file == null) {
            snack("APK download failed (offline or rate-limited)")
            return@launch
        }
        if (!container.update.verify(file, info.checksum)) {
            snack("SHA-256 mismatch — install aborted")
            return@launch
        }
        container.update.install(file)
    }

    fun consumeSnackbar() = _state.update { it.copy(snackbar = null) }

    private fun snack(message: String) = _state.update { it.copy(snackbar = message) }

    fun versionName(): String = container.versionName
}
