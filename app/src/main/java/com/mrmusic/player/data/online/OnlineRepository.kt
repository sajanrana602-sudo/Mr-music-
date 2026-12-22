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
    private val streamCache = mutableMapOf<String, Pair<Long, StreamSource>>()
    private val cacheTtlMs = 30 * 60 * 1000L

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
        if (!loadMore) jioPage = 0
        val nextJioPage = jioPage + 1
        // Prefer JioSaavn for fast, song-quality results; supplement with YouTube.
        val jio = if (source == "BOTH" || source == "JIOSAAVN") async {
            // Mix queries by page for variety and less repetition.
            val q = when {
                nextJioPage <= 1 -> "new bollywood songs"
                nextJioPage % 3 == 0 -> "trending hindi songs"
                nextJioPage % 3 == 1 -> "latest hindi hits"
                else -> "new punjabi songs"
            }
            jioSaavn.search(q, nextJioPage)
        } else null
        val yt = if (source == "BOTH" || source == "YOUTUBE") async { youTube.latest(loadMore) } else null
        val jioResults = jio?.await()
        val ytResults = yt?.await()
        if (jioResults != null && jioResults.tracks.isNotEmpty()) jioPage = nextJioPage
        merge(jioResults, ytResults, ::dedupeKey)
    }

    suspend fun resolve(track: OnlineTrack): StreamSource? {
        val now = System.currentTimeMillis()
        streamCache[track.id]?.let { (ts, src) -> if (now - ts < cacheTtlMs) return src }
        val resolved = when (track.source) {
            "JIOSAAVN" -> jioSaavn.resolve(track)
            "YOUTUBE" -> youTube.resolve(track)
            else -> null
        }
        if (resolved != null) streamCache[track.id] = now to resolved
        return resolved
    }

    private fun dedupeKey(track: OnlineTrack) = track.title.lowercase() + "|" + track.artist.lowercase()

    private fun merge(jio: OnlinePage?, yt: OnlinePage?, key: (OnlineTrack) -> String): OnlinePage {
        val jioResults = filterQuality(jio?.tracks.orEmpty())
        val ytResults = filterQuality(yt?.tracks.orEmpty())
        val merged = mutableListOf<OnlineTrack>()
        val max = maxOf(jioResults.size, ytResults.size)
        for (i in 0 until max) {
            // JioSaavn first (usually faster/better metadata for songs)
            jioResults.getOrNull(i)?.let(merged::add)
            ytResults.getOrNull(i)?.let(merged::add)
        }
        val deduped = merged.distinctBy(key).distinctBy { it.id }
        return OnlinePage(
            tracks = deduped,
            hasMore = (jio?.hasMore ?: false) || (yt?.hasMore ?: false)
        )
    }

    private fun filterQuality(tracks: List<OnlineTrack>): List<OnlineTrack> {
        val blocked = listOf(
            "mashup", "megamix", "mega mix", "nonstop", "non stop", "non-stop",
            "jukebox", "8d ", "8d-", "slowed", "reverb", "lofi remix", "remix mashup",
            "tiktok", "tik tok", "reels", "shorts", "status video", "whatsapp status",
            "ringtone", "full movie", "movie songs jukebox", "back to back",
            "1 hour", "2 hour", "3 hour", "hour songs", "sped up", "nightcore",
            "bass boosted", "dj remix", "remix song 202", "ring back tone"
        )
        return tracks.filter { t ->
            val hay = (t.title + " " + t.artist).lowercase()
            blocked.none { hay.contains(it) }
        }
    }
}
