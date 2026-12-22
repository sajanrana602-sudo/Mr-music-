package com.mrmusic.player.core.model

import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController

/** One indexed audio entry inside the ZIP archive. */
data class Track(
    val id: String,
    val entryName: String,
    val fileName: String,
    val title: String,
    val artist: String,
    val album: String,
    val year: String,
    val codec: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val thumbnailPath: String?,
    val lyrics: String?,
    val indexInZip: Int,
    val tags: String = "",
    val source: String = "ZIP",
    val localUri: String? = null,
    /** Remote artwork for online results; local tracks use [thumbnailPath]. */
    val artworkUrl: String? = null
) {
    val displayTitle: String get() = title.ifBlank { fileName }
    val displayArtist: String get() = artist.ifBlank { "Unknown Artist" }
    val displayAlbum: String get() = album.ifBlank { "—" }
    val displayYear: String get() = year.ifBlank { "—" }
}

data class LyricLine(val timeMs: Long, val text: String)

enum class Screen { HOME, SEARCH, NOW_PLAYING, QUEUE, MATRIX, SETTINGS, DOWNLOADS, PLAYLISTS }
enum class HomeFilter { ALL, ARTISTS, ALBUMS, GENRE, LIKED, DOWNLOADED }
enum class SortMode { DEFAULT, TITLE, ARTIST, DURATION }
enum class SearchFilter { ALL, TRACKS, ARTISTS, ALBUMS, FORMAT }

/** Owner of the GitHub repo that publishes APK releases; used by the in-app updater. */
const val DEFAULT_GITHUB_OWNER = "sajanrana602-sudo"

data class AppSettings(
    val profileName: String = "Rahul",
    val autoIndex: Boolean = true,
    val cacheLimitMb: Int = 10,
    val preferredCodec: String = "MP3",
    val backgroundPlayback: Boolean = true,
    val media3Session: Boolean = true,
    val equalizer: Boolean = false,
    val theme: String = "Prismatic Cosmic Aurora",
    val visualizer: Boolean = true,
    val lyricsEnabled: Boolean = true,
    val githubOwner: String = DEFAULT_GITHUB_OWNER,
    val snoozedVersion: String = "",
    val lastFmApiKey: String = ""
)

data class ArchiveInfo(
    val name: String = "Local Library",
    val totalBytes: Long = 0L,
    val indexedAt: Long = 0L,
    val trackCount: Int = 0,
    val codecCounts: Map<String, Int> = emptyMap(),
    val skippedCount: Int = 0,
    val cacheBytes: Long = 0L,
    val cacheLimitBytes: Long = 10L * 1024 * 1024,
    val cachedTrackCount: Int = 0,
    val localZipBytes: Long = 0L,
    val status: String = "Not indexed"
)

data class HealthReport(
    val drawableTotal: Int,
    val drawableFound: Int,
    val missingSlots: List<String>,
    val assetZipPresent: Boolean,
    val assetZipBytes: Long,
    val localZipPresent: Boolean,
    val localZipBytes: Long,
    val roomTrackCount: Int,
    val summary: String
) {
    val healthy: Boolean get() = assetZipPresent && missingSlots.isEmpty()
}

data class UpdateInfo(
    val available: Boolean = false,
    val tagName: String = "",
    val title: String = "",
    val body: String = "",
    val apkUrl: String = "",
    val checksum: String = "",
    val error: String = ""
)

data class Playlist(val id: String, val name: String, val trackIds: List<String>)

data class UiState(
    val screen: Screen = Screen.HOME,
    val tracks: List<Track> = emptyList(),
    val query: String = "",
    val homeFilter: HomeFilter = HomeFilter.ALL,
    val sortMode: SortMode = SortMode.DEFAULT,
    val searchFilter: SearchFilter = SearchFilter.ALL,
    val isIndexing: Boolean = false,
    val indexProgress: Float = 0f,
    val indexMessage: String = "",
    val archive: ArchiveInfo = ArchiveInfo(),
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val accentColor: Int? = null,
    val accentTrackId: String? = null,
    val shuffle: Boolean = false,
    val repeatMode: Int = 0,
    val settings: AppSettings = AppSettings(),
    val health: HealthReport? = null,
    val showPlacementDialog: Boolean = false,
    val update: UpdateInfo = UpdateInfo(),
    val updateDownloading: Boolean = false,
    val updateProgress: Float = 0f,
    val snackbar: String? = null,
    val controller: MediaController? = null,
    val mediaItems: List<MediaItem> = emptyList(),
    // ---- online catalog ----
    val onlineQuery: String = "",
    val onlineSource: String = "BOTH",
    val onlineResults: List<OnlineTrack> = emptyList(),
    val isOnlineSearching: Boolean = false,
    val isLoadingMore: Boolean = false,
    val onlineError: String? = null,
    val onlineHasMore: Boolean = true,
    val isResolving: Boolean = false,
    val artistInfo: ArtistInfo? = null,
    val trackMenu: Track? = null,
    val onlineTrackMenu: OnlineTrack? = null,
    val codecFilter: String? = null,
    // recently played track ids (most recent first, capped)
    val recentIds: List<String> = emptyList(),
    // liked track/online ids
    val likedIds: List<String> = emptyList(),
    // playlists
    val playlists: List<Playlist> = emptyList(),
    // recent search queries
    val recentQueries: List<String> = emptyList(),
    // watch later online tracks
    val watchLaterIds: List<String> = emptyList(),
    val watchLaterTracks: List<OnlineTrack> = emptyList(),
    val playlistDetailId: String? = null,
    val playlistPickerTrack: Track? = null,
    val detailArtist: String? = null,
    val detailAlbum: String? = null,
    val fetchedLyrics: Map<String, String> = emptyMap(),
    // AI (Gemini)
    val aiBusy: Boolean = false,
    val aiMessage: String? = null,
    // playback extras
    val sleepTimerMinutesLeft: Int? = null,
    val playbackSpeed: Float = 1.0f
)
