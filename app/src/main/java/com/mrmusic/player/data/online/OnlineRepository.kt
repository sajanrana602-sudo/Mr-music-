package com.mrmusic.player.data.online

import com.mrmusic.player.core.model.OnlinePage
import com.mrmusic.player.core.model.OnlineTrack
import com.mrmusic.player.core.model.StreamSource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Merges the online providers into one endless feed. Both search and the default "latest" feed are
 * paged, so the UI can keep appending results while the user scrolls.
 */
class OnlineRepository(
    private val jioSaavn: JioSaavnProvider,
    private val youTube: YouTubeProvider
) {
    private var jioPage = 0

    suspend fun search(query: String, source: String, loadMore: Boolean): OnlinePage = coroutineScope {
        if (query.isBlank()) return@coroutineScope OnlinePage()
        if (!loadMore) jioPage = 0
        val nextJioPage = jioPage + 1
        val jio = if (source == "BOTH" || source == "JIOSAAVN") async { jioSaavn.search(query, nextJioPage) } else null
        val yt = if (source == "BOTH" || source == "YOUTUBE") async { youTube.search(query, loadMore) } else null
        val jioResults = jio?.await()
        val ytResults = yt?.await()
        if (jioResults != null && jioResults.tracks.isNotEmpty()) jioPage = nextJioPage
        merge(jioResults, ytResults, ::dedupeKey)
    }

    suspend fun latest(source: String, loadMore: Boolean): OnlinePage = coroutineScope {
        val yt = if (source == "BOTH" || source == "YOUTUBE") async { youTube.latest(loadMore) } else null
        val ytResults = yt?.await()
        merge(null, ytResults, ::dedupeKey)
    }

    suspend fun resolve(track: OnlineTrack): StreamSource? = when (track.source) {
        "JIOSAAVN" -> jioSaavn.resolve(track)
        "YOUTUBE" -> youTube.resolve(track)
        else -> null
    }

    private fun dedupeKey(track: OnlineTrack) = track.title.lowercase() + "|" + track.artist.lowercase()

    private fun merge(jio: OnlinePage?, yt: OnlinePage?, key: (OnlineTrack) -> String): OnlinePage {
        val jioResults = jio?.tracks.orEmpty()
        val ytResults = yt?.tracks.orEmpty()
        val merged = mutableListOf<OnlineTrack>()
        val max = maxOf(jioResults.size, ytResults.size)
        for (i in 0 until max) {
            jioResults.getOrNull(i)?.let(merged::add)
            ytResults.getOrNull(i)?.let(merged::add)
        }
        val deduped = merged.distinctBy(key).distinctBy { it.id }
        return OnlinePage(
            tracks = deduped,
            hasMore = (jio?.hasMore ?: false) || (yt?.hasMore ?: false)
        )
    }
}
