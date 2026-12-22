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
import com.mrmusic.player.core.model.Playlist
import com.mrmusic.player.data.ai.GeminiService
import com.mrmusic.player.core.model.OnlineTrack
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
    private var connecting = false
    private var connectAttempts = 0
    private var pendingPlay: (() -> Unit)? = null

    init {
        loadPersistedCollections()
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
        loadLatestOnline()
        viewModelScope.launch { refreshHealth() }
        viewModelScope.launch { searchOnline("") }
        if (!container.settings.placementConfirmed()) _state.update { it.copy(showPlacementDialog = true) }
        viewModelScope.launch {
            while (isActive) {
                delay(250L)
                _position.value = controller?.currentPosition ?: 0L
            }
        }
        // No bundled archive. User can import from device or ZIP manually.
    }

    private fun connectController() {
        if (connecting || controller != null) return
        connecting = true
        connectAttempts++
        val context = getApplication<Application>()
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            connecting = false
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

                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    pendingPlay = null
                    // Skip the broken entry instead of stalling the whole queue.
                    val ctl = controller
                    val canSkip = ctl != null && ctl.hasNextMediaItem()
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            snackbar = if (canSkip)
                                "Skipped unplayable track (${error.errorCodeName})"
                            else
                                "Playback error (${error.errorCodeName}): ${error.message ?: "unknown"}"
                        )
                    }
                    if (canSkip) {
                        ctl?.seekToNextMediaItem()
                        ctl?.play()
                    }
                }
            })
            if (controller != null) {
                syncPlayerState()
                pendingPlay?.invoke()
                pendingPlay = null
            } else if (connectAttempts < 5) {
                viewModelScope.launch {
                    delay(800L)
                    connectController()
                }
            }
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
            loadArtistInfo(track.displayArtist)
            fetchLyrics(track)
        }
    }

    // ---------- Navigation / filters ----------

    fun setScreen(screen: Screen) = _state.update { it.copy(screen = screen) }
    fun setQuery(query: String) = _state.update { it.copy(query = query) }

    /** Applies a quick filter chip (Trending, 90s & Classics, Bollywood Mix, …) without typing a search. */
    fun applyQuickFilter(query: String) {
        setQuery(query)
        searchOnline(query, immediate = true)
    }

    /** Opens a browse tag: loads matching songs and shows them on Search screen. */
    fun openTag(query: String, label: String) {
        val q = query.trim()
        _state.update { it.copy(query = q) }
        searchOnline(q, immediate = true)
        if (q.isNotBlank()) {
            _state.update { it.copy(screen = Screen.SEARCH) }
        } else {
            _state.update { it.copy(screen = Screen.HOME) }
        }
    }
    fun setHomeFilter(filter: HomeFilter) = _state.update { it.copy(homeFilter = filter) }
    fun setSortMode(mode: com.mrmusic.player.core.model.SortMode) = _state.update { it.copy(sortMode = mode) }

    fun toggleLike(id: String) {
        val liked = if (_state.value.likedIds.contains(id)) _state.value.likedIds - id else _state.value.likedIds + id
        _state.update { it.copy(likedIds = liked) }
    }

    fun createPlaylist(name: String, trackIds: List<String>) {
        val playlist = Playlist("pl_${System.currentTimeMillis()}", name, trackIds)
        _state.update { it.copy(playlists = it.playlists + playlist) }
    }

    fun removeFromPlaylist(pid: String, trackId: String) {
        _state.update { it.copy(playlists = it.playlists.map { pl -> if (pl.id == pid) pl.copy(trackIds = pl.trackIds - trackId) else pl }) }
        persistPlaylists()
    }

    fun deletePlaylist(pid: String) {
        _state.update { it.copy(playlists = it.playlists.filter { it.id != pid }, playlistDetailId = if (it.playlistDetailId == pid) null else it.playlistDetailId) }
        persistPlaylists()
    }

    fun openPlaylistDetail(id: String) = _state.update { it.copy(playlistDetailId = id) }
    fun closePlaylistDetail() = _state.update { it.copy(playlistDetailId = null) }
    fun openArtistDetail(name: String) = _state.update { it.copy(detailArtist = name, detailAlbum = null, screen = Screen.SEARCH, query = name) }
    fun openAlbumDetail(name: String) = _state.update { it.copy(detailAlbum = name, detailArtist = null, screen = Screen.SEARCH, query = name) }
    fun clearDetail() = _state.update { it.copy(detailArtist = null, detailAlbum = null) }
    fun shareTrack(track: Track) {
        val text = "${track.displayTitle} - ${track.displayArtist}"
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_TEXT, text)
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { getApplication<Application>().startActivity(android.content.Intent.createChooser(intent, "Share song").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun openPlaylistPicker(track: Track) = _state.update { it.copy(playlistPickerTrack = track) }
    fun closePlaylistPicker() = _state.update { it.copy(playlistPickerTrack = null) }

    fun deleteDownload(track: Track) = viewModelScope.launch {
        if (track.source != "DOWNLOAD") { snack("Only downloaded songs can be deleted here"); return@launch }
        runCatching {
            track.localUri?.let { path -> val f = File(path.removePrefix("file://")); if (f.exists()) f.delete() }
            track.thumbnailPath?.let { p -> File(p).takeIf { it.exists() }?.delete() }
            container.library.deleteById(track.id)
        }.onSuccess { snack("Deleted download") }
            .onFailure { snack("Could not delete download") }
    }

    fun addTrackToPlaylist(playlistId: String, trackId: String) {
        _state.update {
            it.copy(playlists = it.playlists.map { p ->
                if (p.id == playlistId && trackId !in p.trackIds) p.copy(trackIds = p.trackIds + trackId) else p
            })
        }
        persistPlaylists()
        snack("Added to playlist")
    }

    fun playPlaylist(id: String) {
        val pl = _state.value.playlists.firstOrNull { it.id == id } ?: return
        val tracks = pl.trackIds.mapNotNull { tid -> _state.value.tracks.firstOrNull { it.id == tid } }
        if (tracks.isEmpty()) { snack("Playlist is empty"); return }
        play(tracks.first(), tracks)
    }

    fun renamePlaylist(id: String, name: String) {
        val n = name.trim().ifBlank { return }
        _state.update { it.copy(playlists = it.playlists.map { p -> if (p.id == id) p.copy(name = n) else p }) }
        persistPlaylists()
    }

    fun removeTrackFromPlaylist(pid: String, trackId: String) = removeFromPlaylist(pid, trackId)

    fun toggleWatchLater(track: OnlineTrack) {
        val current = _state.value.watchLaterIds
        val exists = current.contains(track.id)
        _state.update {
            it.copy(
                watchLaterIds = if (exists) current - track.id else current + track.id,
                watchLaterTracks = if (exists) it.watchLaterTracks.filterNot { t -> t.id == track.id } else (it.watchLaterTracks + track).distinctBy { t -> t.id }
            )
        }
        onlineById[track.id] = track
        persistWatchLater()
        snack(if (exists) "Removed from Watch later" else "Saved to Watch later")
    }

    fun toggleWatchLater(id: String) {
        val track = _state.value.onlineResults.firstOrNull { it.id == id }
            ?: _state.value.watchLaterTracks.firstOrNull { it.id == id }
            ?: onlineById[id]
        if (track != null) toggleWatchLater(track) else {
            val current = _state.value.watchLaterIds
            _state.update { it.copy(watchLaterIds = if (current.contains(id)) current - id else current + id, watchLaterTracks = it.watchLaterTracks.filterNot { t -> t.id == id }) }
            persistWatchLater()
        }
    }

    fun removeWatchLater(id: String) {
        _state.update { it.copy(watchLaterIds = it.watchLaterIds - id, watchLaterTracks = it.watchLaterTracks.filterNot { t -> t.id == id }) }
        persistWatchLater()
    }

    private fun loadPersistedCollections() {
        runCatching {
            val wlArr = org.json.JSONArray(container.settings.loadWatchLater())
            val wl = mutableListOf<com.mrmusic.player.core.model.OnlineTrack>()
            for (i in 0 until wlArr.length()) {
                val o = wlArr.optJSONObject(i) ?: continue
                wl += com.mrmusic.player.core.model.OnlineTrack(
                    id = o.optString("id"),
                    source = o.optString("source"),
                    title = o.optString("title"),
                    artist = o.optString("artist"),
                    album = o.optString("album"),
                    durationMs = o.optLong("durationMs"),
                    artworkUrl = o.optString("artworkUrl").ifBlank { null },
                    extraUrl = o.optString("extraUrl").ifBlank { null }
                )
            }
            val plArr = org.json.JSONArray(container.settings.loadPlaylists())
            val pls = mutableListOf<com.mrmusic.player.core.model.Playlist>()
            for (i in 0 until plArr.length()) {
                val o = plArr.optJSONObject(i) ?: continue
                val idsArr = o.optJSONArray("trackIds") ?: org.json.JSONArray()
                val ids = mutableListOf<String>()
                for (j in 0 until idsArr.length()) ids += idsArr.optString(j)
                pls += com.mrmusic.player.core.model.Playlist(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    trackIds = ids
                )
            }
            _state.update { it.copy(watchLaterTracks = wl, watchLaterIds = wl.map { t -> t.id }, playlists = pls) }
            wl.forEach { onlineById[it.id] = it }
        }
    }

    private fun persistWatchLater() {
        runCatching {
            val arr = org.json.JSONArray()
            _state.value.watchLaterTracks.forEach { t ->
                val o = org.json.JSONObject()
                o.put("id", t.id); o.put("title", t.title); o.put("artist", t.artist)
                o.put("durationMs", t.durationMs); o.put("artworkUrl", t.artworkUrl ?: "")
                o.put("source", t.source); o.put("extraUrl", t.extraUrl ?: ""); o.put("album", t.album)
                arr.put(o)
            }
            container.settings.saveWatchLater(arr.toString())
        }
    }

    private fun persistPlaylists() {
        runCatching {
            val arr = org.json.JSONArray()
            _state.value.playlists.forEach { p ->
                val o = org.json.JSONObject()
                o.put("id", p.id); o.put("name", p.name)
                val ids = org.json.JSONArray(); p.trackIds.forEach { ids.put(it) }; o.put("trackIds", ids)
                arr.put(o)
            }
            container.settings.savePlaylists(arr.toString())
        }
    }

    fun exportLibrary() {
        val array = org.json.JSONArray()
        _state.value.tracks.forEach { t ->
            val obj = org.json.JSONObject()
            obj.put("id", t.id)
            obj.put("title", t.title)
            obj.put("artist", t.artist)
            obj.put("album", t.album)
            obj.put("codec", t.codec)
            obj.put("durationMs", t.durationMs)
            obj.put("fileName", t.fileName)
            array.put(obj)
        }
        return try {
            val f = File(getApplication<Application>().filesDir, "mr_music_library.json")
            f.writeText(array.toString())
            snack("Library exported to mr_music_library.json")
        } catch (t: Throwable) {
            snack("Export failed: $t")
        }
    }

    fun importLibrary() {
        val f = File(getApplication<Application>().filesDir, "mr_music_library.json")
        if (!f.exists()) {
            snack("No export file found")
            return
        }
        val text = try { f.readText() } catch (t: Throwable) { snack("Read failed: $t"); return }
        val arr = try { org.json.JSONArray(text) } catch (t: Throwable) { snack("Invalid JSON"); return }
        val existing = _state.value.tracks.map { it.id }.toSet()
        val newTracks = (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let { obj ->
                val id = obj.optString("id", "")
                if (id.isBlank() || existing.contains(id)) null else {
                    Track(
                        id = id,
                        entryName = obj.optString("fileName", id),
                        fileName = obj.optString("fileName", id),
                        title = obj.optString("title", id),
                        artist = obj.optString("artist", "Unknown Artist"),
                        album = obj.optString("album", "—"),
                        year = "—",
                        codec = obj.optString("codec", "MP3"),
                        durationMs = obj.optInt("durationMs", 0).toLong(),
                        sizeBytes = 0L,
                        bitrateKbps = 0,
                        sampleRateHz = 0,
                        thumbnailPath = null,
                        lyrics = null,
                        indexInZip = _state.value.tracks.size,
                        tags = obj.optString("title", id) + " " + obj.optString("artist", ""),
                        source = "ONLINE",
                        localUri = "",
                        artworkUrl = null
                    )
                }
            }
        }
        if (newTracks.isNotEmpty()) {
            _state.update { it.copy(tracks = it.tracks + newTracks) }
        }
        snack("Imported ${newTracks.size} tracks")
    }

    // ---------- AI (Gemini) ----------

    fun aiNaturalSearch(natural: String) = viewModelScope.launch {
        val q = natural.trim()
        if (q.isBlank()) return@launch
        _state.update { it.copy(aiBusy = true, aiMessage = "AI is understanding your search…") }
        val prompt = "Convert this music search request into a short search query (just the keywords, no quotes, no explanation). Request: $q"
        val keywords = GeminiService.text(prompt)?.lineSequence()?.firstOrNull()?.trim()?.trim('"')
            ?.takeIf { !it.isNullOrBlank() } ?: q
        _state.update { it.copy(query = keywords, onlineQuery = keywords, aiBusy = false, aiMessage = "AI search: $keywords") }
        searchOnline(keywords)
    }

    fun aiDjMix() = viewModelScope.launch {
        _state.update { it.copy(aiBusy = true, aiMessage = "AI DJ is building your mix…") }
        val recent = _state.value.recentIds.take(5).mapNotNull { id -> _state.value.tracks.firstOrNull { it.id == id } }
        val seed = if (recent.isNotEmpty()) recent.joinToString(", ") { "${it.title} by ${it.artist}" }
            else _state.value.tracks.take(5).joinToString(", ") { "${it.title} by ${it.artist}" }
        val prompt = "Based on these songs: $seed. Suggest ONE short music search query (genre/mood/artist keywords only, no explanation) for a similar mix."
        val keywords = GeminiService.text(prompt)?.lineSequence()?.firstOrNull()?.trim()?.trim('"')
            ?.takeIf { !it.isNullOrBlank() } ?: "trending bollywood mix"
        _state.update { it.copy(query = keywords, onlineQuery = keywords, aiBusy = false, aiMessage = "AI DJ mix: $keywords") }
        searchOnline(keywords)
        // also play a local match if any
        val local = _state.value.tracks.filter { t ->
            keywords.split(" ").any { k -> k.length > 2 && (t.title.contains(k, true) || t.artist.contains(k, true) || t.tags.contains(k, true)) }
        }
        if (local.isNotEmpty()) play(local.random(), local.shuffled())
    }

    fun aiGeneratePlaylist(promptText: String) = viewModelScope.launch {
        val idea = promptText.trim().ifBlank { "my favorite mix" }
        _state.update { it.copy(aiBusy = true, aiMessage = "AI is creating playlist…") }
        val prompt = "Create a playlist name (first line) and 5 search keywords (second line, comma separated) for this request: $idea. Reply with only those two lines."
        val reply = GeminiService.text(prompt)
        val lines = reply?.lines()?.map { it.trim().trim('"') }?.filter { it.isNotBlank() }.orEmpty()
        val name = lines.getOrNull(0)?.take(40) ?: "AI Playlist"
        val keywords = lines.getOrNull(1) ?: idea
        val matched = _state.value.tracks.filter { t ->
            keywords.split(",", " ").any { k -> k.trim().length > 2 && (t.title.contains(k.trim(), true) || t.artist.contains(k.trim(), true) || t.album.contains(k.trim(), true) || t.tags.contains(k.trim(), true)) }
        }.take(30)
        val ids = matched.map { it.id }.ifEmpty { _state.value.tracks.shuffled().take(10).map { it.id } }
        createPlaylist(name, ids)
        _state.update { it.copy(aiBusy = false, aiMessage = "AI playlist \"$name\" created (${ids.size} tracks)") }
    }

    fun aiSuggestQuery() = viewModelScope.launch {
        _state.update { it.copy(aiBusy = true, aiMessage = "AI is thinking…") }
        val recent = _state.value.recentIds.take(3).mapNotNull { id -> _state.value.tracks.firstOrNull { it.id == id }?.title }
        val prompt = "Suggest one short music search query (3-5 words max, no quotes) ${if (recent.isNotEmpty()) "based on liking ${recent.joinToString(", ")}" else "for a popular trending song"}. Reply with only the query."
        val suggestion = GeminiService.text(prompt)?.lineSequence()?.firstOrNull()?.trim()?.trim('"')
            ?.takeIf { !it.isNullOrBlank() } ?: listOf("trending hits", "lofi chill", "90s bollywood", "acoustic love").random()
        _state.update { it.copy(query = suggestion, aiBusy = false, aiMessage = "AI suggests: $suggestion") }
        searchOnline(suggestion)
    }

    fun clearAiMessage() = _state.update { it.copy(aiMessage = null) }

    fun fetchLyricsForCurrent() {
        val track = _state.value.currentTrack ?: return
        fetchLyrics(track)
    }

    private fun fetchLyrics(track: Track) {
        if (!track.lyrics.isNullOrBlank()) return
        if (_state.value.fetchedLyrics.containsKey(track.id)) return
        viewModelScope.launch {
            val text = container.lyrics.fetch(track.displayTitle, track.displayArtist, (track.durationMs / 1000).toInt())
            if (!text.isNullOrBlank()) {
                _state.update { it.copy(fetchedLyrics = it.fetchedLyrics + (track.id to text)) }
            }
        }
    }

    // ---------- Playback extras ----------

    fun cyclePlaybackSpeed() {
        val next = when (_state.value.playbackSpeed) {
            0.75f -> 1.0f
            1.0f -> 1.25f
            1.25f -> 1.5f
            1.5f -> 2.0f
            else -> 0.75f
        }
        controller?.setPlaybackSpeed(next)
        _state.update { it.copy(playbackSpeed = next) }
        snack("Speed ${next}x")
    }

    fun cycleSleepTimer() {
        val next = when (_state.value.sleepTimerMinutesLeft) {
            null -> 15
            15 -> 30
            30 -> 60
            else -> null
        }
        sleepTimerJob?.cancel()
        if (next == null) {
            _state.update { it.copy(sleepTimerMinutesLeft = null) }
            snack("Sleep timer off")
            return
        }
        _state.update { it.copy(sleepTimerMinutesLeft = next) }
        snack("Sleep timer: ${next} min")
        sleepTimerJob = viewModelScope.launch {
            var left = next
            while (left > 0) {
                delay(60_000)
                left -= 1
                _state.update { it.copy(sleepTimerMinutesLeft = left.takeIf { v -> v > 0 }) }
            }
            controller?.pause()
            _state.update { it.copy(sleepTimerMinutesLeft = null, isPlaying = false) }
            snack("Sleep timer ended")
        }
    }

    fun shareCurrentTrack() {
        val track = _state.value.currentTrack ?: run { snack("No track playing"); return }
        val text = "Listening to ${track.displayTitle} — ${track.displayArtist} on Mr Music"
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_TEXT, text)
        }
        val chooser = android.content.Intent.createChooser(intent, "Share track").apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { getApplication<Application>().startActivity(chooser) }
            .onFailure { snack("Could not share") }
    }

    fun toggleLikeCurrent() {
        val id = _state.value.currentTrack?.id ?: return
        toggleLike(id)
        val liked = _state.value.likedIds.contains(id)
        snack(if (liked) "Liked" else "Unliked")
    }

    fun recordRecentQuery(q: String) {
        val queries = (listOf(q.trim()) + _state.value.recentQueries).distinct().take(10)
        _state.update { it.copy(recentQueries = queries) }
    }
    fun setSearchFilter(filter: SearchFilter) = _state.update { it.copy(searchFilter = filter) }

    // ---------- Playback ----------

    private fun mediaItems(queue: List<Track>): List<MediaItem> = queue.map { mediaItemFor(it) }

    private fun mediaItemFor(track: Track, mime: String? = null): MediaItem {
        val uri = if (!track.localUri.isNullOrBlank()) {
            val raw = track.localUri
            when {
                raw.startsWith("content://") || raw.startsWith("file://") || raw.startsWith("http") -> Uri.parse(raw)
                raw.startsWith("/") -> Uri.fromFile(File(raw))
                else -> Uri.parse(raw)
            }
        } else {
            val encoded = URLEncoder.encode(track.entryName, "UTF-8")
            "mrmusic://track/${track.id}".toUri()
                .buildUpon().appendQueryParameter("entry", encoded).appendQueryParameter("id", track.id).build()
        }
        return MediaItem.Builder()
            .setUri(uri)
            .setMediaId(track.id)
            .apply { if (mime != null) setMimeType(mime) }
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.displayTitle)
                    .setArtist(track.displayArtist)
                    .setAlbumTitle(track.displayAlbum)
                    .apply { track.artworkUrl?.let { setArtworkUri(Uri.parse(it)) } }
                    .build()
            )
            .build()
    }

    fun openTrackMenu(track: Track) = _state.update { it.copy(trackMenu = track) }
    fun closeTrackMenu() = _state.update { it.copy(trackMenu = null) }

    fun clearRecent() {
        _state.update { it.copy(recentIds = emptyList()) }
    }

    /** Keeps the recently played list (most recent first, capped at 20). */
    fun recordPlay(id: String) {
        val current = _state.value.recentIds
        _state.update { it.copy(recentIds = (current + id).distinct().take(20)) }
    }

    fun openOnlineTrackMenu(track: OnlineTrack) = _state.update { it.copy(onlineTrackMenu = track) }
    fun closeOnlineTrackMenu() = _state.update { it.copy(onlineTrackMenu = null) }

    /** Play the online track after the one matching [track]. */
    fun playOnlineNext(track: OnlineTrack) {
        val results = _state.value.onlineResults
        val idx = results.indexOfFirst { it.id == track.id }
        if (idx >= 0 && idx + 1 < results.size) playOnline(results[idx + 1])
    }

    /** Add an online track to the online queue (used by the online track menu). */
    fun addOnlineToQueue(track: OnlineTrack) {
        val queue = if (onlineQueue.any { it.id == track.id }) onlineQueue else onlineQueue + track
        onlineQueue = queue
        snack("Added to online queue: ${track.displayTitle}")
    }

    fun playNext(track: Track) {
        val ctl = controller ?: return
        val index = (ctl.currentMediaItemIndex + 1).coerceIn(0, ctl.mediaItemCount)
        ctl.addMediaItem(index, mediaItemFor(track))
        snack("Playing next: ${track.displayTitle}")
    }

    fun addToQueue(track: Track) {
        val ctl = controller ?: return
        ctl.addMediaItem(mediaItemFor(track))
        _state.update { it.copy(queue = it.queue + track) }
        snack("Added to queue: ${track.displayTitle}")
    }

    fun playRandom() {
        val shuffled = _state.value.tracks.shuffled()
        shuffled.firstOrNull()?.let { play(it, shuffled) }
    }

    fun playRecentlyCached() {
        val newest = container.extraction.directory.listFiles()?.filter { it.isFile }?.maxByOrNull { it.lastModified() }
        val id = newest?.name?.substringBefore('.')
        val track = _state.value.tracks.firstOrNull { it.id == id }
        if (track != null) play(track) else snack("Nothing cached yet")
    }

    fun playTopPlayed() {
        val counts = container.settings.playCounts()
        val best = _state.value.tracks.maxByOrNull { counts[it.id] ?: 0 }
        if (best != null) play(best) else snack("No tracks yet")
    }

    fun cycleTheme(current: String): String {
        val names = com.mrmusic.player.ui.theme.AppThemes.map { it.name }
        val next = names[(names.indexOf(current).coerceAtLeast(0) + 1) % names.size]
        updateSettings { it.copy(theme = next) }
        snack("Theme: $next")
        return next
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
        container.settings.incrementPlay(track.id)
        recordPlay(track.id)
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

    // ---------- Online catalog (JioSaavn + YouTube) ----------

    private var onlineSearchJob: kotlinx.coroutines.Job? = null

    private var sleepTimerJob: kotlinx.coroutines.Job? = null
    private var onlineQueue: List<com.mrmusic.player.core.model.OnlineTrack> = emptyList()
    private var onlineIndex: Int = -1
    private val onlineById = mutableMapOf<String, com.mrmusic.player.core.model.OnlineTrack>()

    fun searchOnline(query: String, loadMore: Boolean = false, immediate: Boolean = false) {
        if (loadMore) {
            loadMoreOnline()
            return
        }
        _state.update { it.copy(onlineQuery = query) }
        onlineSearchJob?.cancel()
        if (query.isBlank()) {
            _state.update { it.copy(onlineResults = emptyList(), isOnlineSearching = false, onlineError = null, onlineHasMore = true) }
            loadLatestOnline()
            return
        }
        onlineSearchJob = viewModelScope.launch {
            if (!immediate) delay(450)
            if (!query.isBlank()) recordRecentQuery(query)
            _state.update { it.copy(isOnlineSearching = true, onlineError = null, onlineHasMore = true) }
            val page = container.online.search(query, _state.value.onlineSource, loadMore = false)
            _state.update {
                it.copy(
                    onlineResults = page.tracks,
                    onlineHasMore = page.hasMore,
                    isOnlineSearching = false,
                    onlineError = if (page.tracks.isEmpty()) "No online results — check connection or source." else null
                )
            }
        }
    }

    /** Preloads the newest songs so the home/search feed is never empty before a search. */
    fun loadLatestOnline() {
        if (_state.value.isOnlineSearching || _state.value.isLoadingMore) return
        viewModelScope.launch {
            _state.update { it.copy(isOnlineSearching = it.onlineResults.isEmpty(), onlineError = null) }
            val page = container.online.latest(_state.value.onlineSource, loadMore = false)
            _state.update {
                it.copy(
                    onlineResults = page.tracks,
                    onlineHasMore = page.hasMore,
                    isOnlineSearching = false,
                    onlineError = if (page.tracks.isEmpty()) "Offline or provider unavailable." else null
                )
            }
        }
    }

    /** Appends the next page; called by the endless scroll at the end of any list. */
    fun loadMoreOnline() {
        if (_state.value.isLoadingMore || !_state.value.onlineHasMore) return
        viewModelScope.launch {
            _state.update { it.copy(isLoadingMore = true) }
            val query = _state.value.onlineQuery
            val page = if (query.isBlank()) {
                container.online.latest(_state.value.onlineSource, loadMore = true)
            } else {
                container.online.search(query, _state.value.onlineSource, loadMore = true)
            }
            _state.update {
                val known = it.onlineResults.mapTo(HashSet()) { track -> track.id }
                it.copy(
                    onlineResults = it.onlineResults + page.tracks.filterNot { track -> track.id in known },
                    onlineHasMore = page.hasMore,
                    isLoadingMore = false
                )
            }
        }
    }

    fun setOnlineSource(source: String) {
        _state.update { it.copy(onlineSource = source) }
        searchOnline(_state.value.onlineQuery)
    }

    fun setOnlineMode(enabled: Boolean) = _state.update { it.copy(screen = Screen.SEARCH) }

    fun playOnline(track: com.mrmusic.player.core.model.OnlineTrack) = viewModelScope.launch {
        val ctl = controller
        if (ctl == null) {
            snack("Player is still connecting…")
            return@launch
        }
        _state.update { it.copy(isResolving = true) }
        val stream = container.online.resolve(track)
        _state.update { it.copy(isResolving = false) }
        if (stream == null) {
            snack("Could not resolve stream for ${track.displayTitle}")
            return@launch
        }
        val playable = track.toPlayable(stream.url, stream.mime)
        onlineQueue = _state.value.onlineResults
        onlineIndex = onlineQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        onlineById[track.id] = track
        ctl.setMediaItems(listOf(mediaItemFor(playable, stream.mime)), 0, 0L)
        ctl.prepare()
        ctl.play()
        recordPlay(playable.id)
        _state.update {
            it.copy(
                currentTrack = playable, queue = listOf(playable), isPlaying = true,
                accentTrackId = playable.id
            )
        }
        loadArtistInfo(playable.displayArtist)
        fetchLyrics(playable)
    }

    /** Saves an online track to the offline library (LRU-exempt filesDir/online). */
    fun downloadOnline(track: com.mrmusic.player.core.model.OnlineTrack, addToPlaylist: Boolean = false) = viewModelScope.launch {
        val existing = _state.value.tracks.firstOrNull { it.id == track.id && (it.source == "DOWNLOAD" || !it.localUri.isNullOrBlank()) }
        if (existing != null) {
            snack("Already saved: ${existing.displayTitle}")
            if (addToPlaylist) openPlaylistPicker(existing)
            return@launch
        }
        snack("Downloading ${track.displayTitle}…")
        val stream = container.online.resolve(track)
        if (stream == null) {
            snack("Could not resolve download for ${track.displayTitle}")
            return@launch
        }
        val saved = downloadToLibrary(track, stream)
        if (saved == null) {
            snack("Download failed")
        } else {
            container.library.insert(saved)
            snack("Saved offline: ${saved.displayTitle}")
            if (addToPlaylist) openPlaylistPicker(saved)
        }
    }

    /** Saves the currently playing online track to the offline library. */
    fun downloadCurrent() {
        val current = _state.value.currentTrack ?: return
        val online = onlineById[current.id]
        if (online == null) {
            snack("This track is already offline")
            return
        }
        downloadOnline(online)
    }

    private suspend fun downloadToLibrary(
        track: com.mrmusic.player.core.model.OnlineTrack,
        stream: com.mrmusic.player.core.model.StreamSource
    ): Track? = withContext(Dispatchers.IO) {
        try {
            val app = getApplication<Application>()
            val dir = File(app.filesDir, "online").apply { mkdirs() }
            val ext = when {
                stream.mime.contains("mp4") -> "m4a"
                stream.mime.contains("mpeg") -> "mp3"
                stream.mime.contains("opus") -> "opus"
                else -> "m4a"
            }
            val file = File(dir, "${track.id}.$ext")
            container.http.newCall(
                okhttp3.Request.Builder().url(stream.url).header("User-Agent", "Mozilla/5.0").build()
            ).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body ?: return@withContext null
                file.outputStream().use { out -> body.byteStream().copyTo(out) }
            }
            val artPath = track.artworkUrl?.let { url ->
                runCatching {
                    val art = File(app.filesDir, "thumbs/${track.id}.jpg").apply { parentFile?.mkdirs() }
                    container.http.newCall(okhttp3.Request.Builder().url(url).build()).execute().use { r ->
                        r.body?.byteStream()?.use { input -> art.outputStream().use { input.copyTo(it) } }
                    }
                    art.absolutePath
                }.getOrNull()
            }
            track.toPlayable(stream.url, stream.mime).copy(
                source = "DOWNLOAD",
                thumbnailPath = artPath,
                localUri = Uri.fromFile(file).toString()
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun loadArtistInfo(artist: String) {
        viewModelScope.launch {
            _state.update { it.copy(artistInfo = null) }
            val info = container.lastFm.artistInfo(artist)
            _state.update { it.copy(artistInfo = info) }
        }
    }

    private fun com.mrmusic.player.core.model.OnlineTrack.toPlayable(url: String, mime: String): Track = Track(
        id = id,
        entryName = displayTitle,
        fileName = displayTitle,
        title = displayTitle,
        artist = displayArtist,
        album = album,
        year = "—",
        codec = when {
            mime.contains("mp4") -> "M4A"
            mime.contains("mpeg") -> "MP3"
            mime.contains("opus") -> "OPUS"
            else -> "AAC"
        },
        durationMs = durationMs,
        sizeBytes = 0L,
        bitrateKbps = 0,
        sampleRateHz = 0,
        thumbnailPath = null,
        lyrics = null,
        indexInZip = 0,
        tags = "$displayTitle $displayArtist $album",
        source = "ONLINE",
        localUri = url,
        artworkUrl = artworkUrl
    )

    fun togglePlay() {        val ctl = controller ?: return
        if (ctl.isPlaying) ctl.pause() else ctl.play()
    }

    fun next() {
        val current = _state.value.currentTrack
        if (current?.source == "ONLINE" && onlineQueue.isNotEmpty()) {
            val next = (onlineIndex + 1).coerceAtMost(onlineQueue.lastIndex)
            if (next != onlineIndex) playOnline(onlineQueue[next]) else snack("End of online results")
        } else {
            controller?.seekToNextMediaItem()
        }
    }

    fun previous() {
        val current = _state.value.currentTrack
        if (current?.source == "ONLINE" && onlineQueue.isNotEmpty()) {
            val prev = (onlineIndex - 1).coerceAtLeast(0)
            if (prev != onlineIndex) playOnline(onlineQueue[prev]) else snack("Start of online results")
        } else {
            controller?.seekToPreviousMediaItem()
        }
    }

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

    fun saveQueueAsPlaylist() {
        val q = _state.value.queue
        if (q.isEmpty()) { snack("Queue is empty"); return }
        createPlaylist("Queue ${_state.value.playlists.size + 1}", q.map { it.id })
        snack("Queue saved as playlist")
    }

    fun clearQueue() {
        val current = _state.value.currentTrack
        val keep = if (current != null) listOf(current) else emptyList()
        val ctl = controller
        if (ctl != null && current != null) {
            val idx = ctl.currentMediaItemIndex.coerceAtLeast(0)
            ctl.setMediaItems(mediaItems(keep), 0, ctl.currentPosition)
        } else {
            ctl?.clearMediaItems()
        }
        _state.update { it.copy(queue = keep) }
        snack("Queue cleared")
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

    fun reindex() {
        snack("No bundled ZIP. Use Import ZIP or scan device songs.")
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
