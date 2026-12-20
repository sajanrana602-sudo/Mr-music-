package com.mrmusic.player.core.model

/** A search result from an online provider (JioSaavn / YouTube Music). */
data class OnlineTrack(
    val id: String,
    val source: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String?,
    /** Provider-specific locator: YouTube watch URL or JioSaavn encrypted media URL. */
    val extraUrl: String? = null
) {
    val displayTitle: String get() = title.ifBlank { "Untitled" }
    val displayArtist: String get() = artist.ifBlank { "Unknown Artist" }
}

data class StreamSource(val url: String, val mime: String = "audio/mp4")

data class ArtistInfo(
    val name: String,
    val bio: String,
    val listeners: String,
    val similar: List<String>
)
