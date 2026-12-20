package com.mrmusic.player.data.online

import com.mrmusic.player.core.model.OnlineTrack
import com.mrmusic.player.core.model.StreamSource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Provider order mirrors Mochy: the lossless/simple catalog first, YouTube as fallback. */
class OnlineRepository(
    private val jioSaavn: JioSaavnProvider,
    private val youTube: YouTubeProvider
) {
    suspend fun search(query: String, source: String): List<OnlineTrack> = coroutineScope {
        if (query.isBlank()) return@coroutineScope emptyList()
        val jio = if (source == "BOTH" || source == "JIOSAAVN") async { jioSaavn.search(query) } else null
        val yt = if (source == "BOTH" || source == "YOUTUBE") async { youTube.search(query) } else null
        val jioResults = jio?.await().orEmpty()
        val ytResults = yt?.await().orEmpty()
        // Interleave so both providers are visible without scrolling.
        val merged = mutableListOf<OnlineTrack>()
        val max = maxOf(jioResults.size, ytResults.size)
        for (i in 0 until max) {
            jioResults.getOrNull(i)?.let(merged::add)
            ytResults.getOrNull(i)?.let(merged::add)
        }
        merged.distinctBy { it.title.lowercase() + "|" + it.artist.lowercase() }.take(60)
    }

    suspend fun resolve(track: OnlineTrack): StreamSource? = when (track.source) {
        "JIOSAAVN" -> jioSaavn.resolve(track)
        "YOUTUBE" -> youTube.resolve(track)
        else -> null
    }
}
