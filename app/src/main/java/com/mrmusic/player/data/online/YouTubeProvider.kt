package com.mrmusic.player.data.online

import com.mrmusic.player.core.model.OnlinePage
import com.mrmusic.player.core.model.OnlineTrack
import com.mrmusic.player.core.model.StreamSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as NpRequest
import org.schabi.newpipe.extractor.downloader.Response as NpResponse
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.kiosk.KioskExtractor
import org.schabi.newpipe.extractor.search.SearchExtractor
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException

/**
 * YouTube / YouTube Music through NewPipeExtractor (GPL-3.0, same as this app).
 * Extractor work is slow and brittle by nature, so every failure degrades to an empty page.
 * Paging keeps one extractor per query so "load more" never repeats page one.
 */
class YouTubeProvider(private val client: OkHttpClient) {

    @Volatile
    private var initialized = false

    private var searchExtractor: SearchExtractor? = null
    private var searchQuery: String? = null
    private var searchNext: Page? = null

    private var trendingExtractor: KioskExtractor<StreamInfoItem>? = null
    private var trendingNext: Page? = null

    private fun ensureInit() {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                NewPipe.init(OkHttpDownloader(client))
                initialized = true
            }
        }
    }

    suspend fun search(query: String, loadMore: Boolean): OnlinePage = withContext(Dispatchers.IO) {
        try {
            ensureInit()
            if (query != searchQuery) {
                searchQuery = query
                searchExtractor = ServiceList.YouTube.getSearchExtractor(query)
                searchExtractor?.fetchPage()
                searchNext = null
            }
            val extractor = searchExtractor ?: return@withContext OnlinePage()
            val page = if (loadMore && searchNext != null) extractor.getPage(searchNext) else extractor.initialPage
            searchNext = page.nextPage
            val tracks = page.items.filterIsInstance<StreamInfoItem>()
                .filter { it.duration in 30..900 } // prefer actual songs (30s-15m), skip very long mixes
                .map(::toOnlineTrack)
            OnlinePage(tracks, searchNext != null)
        } catch (_: Exception) {
            OnlinePage()
        }
    }

    /** Trending music kiosk: the newest/popular songs shown before the user searches anything.
     * Falls back to a trending search if the kiosk URL is unreachable, so the online feed
     * never ends up empty just because charts.youtube.com is blocked. */
    suspend fun latest(loadMore: Boolean): OnlinePage = withContext(Dispatchers.IO) {
        try {
            ensureInit()
            val extractor = getTrendingExtractor()
            if (extractor == null) return@withContext search("latest hindi songs official", loadMore)
            val page = if (loadMore && trendingNext != null) extractor.getPage(trendingNext) else extractor.initialPage
            trendingNext = page.nextPage
            val tracks = page.items.filterIsInstance<StreamInfoItem>()
                .filter { it.duration > 0 && it.duration < 3600 }
                .map(::toOnlineTrack)
            if (tracks.isEmpty()) return@withContext search("latest hindi songs official", loadMore)
            OnlinePage(tracks, trendingNext != null)
        } catch (_: Exception) {
            try {
                return@withContext search("latest hindi songs official", loadMore)
            } catch (_: Exception) {
                OnlinePage()
            }
        }
    }

    private fun getTrendingExtractor(): KioskExtractor<StreamInfoItem>? {
        @Suppress("UNCHECKED_CAST")
        val kioskList = ServiceList.YouTube.kioskList
        for (id in listOf("trending_music", "trending", "music")) {
            runCatching {
                return kioskList.getExtractorById(id, null) as KioskExtractor<StreamInfoItem>
            }
        }
        runCatching { return kioskList.getExtractorById(kioskList.getDefaultKioskId(), null) as? KioskExtractor<StreamInfoItem> }
        return null
    }

    suspend fun resolve(track: OnlineTrack): StreamSource? = withContext(Dispatchers.IO) {
        try {
            ensureInit()
            val url = track.extraUrl ?: return@withContext null
            val info = StreamInfo.getInfo(ServiceList.YouTube, url)
            val audio = info.audioStreams
                .filter { it.content.isNotBlank() }
                .filter { it.deliveryMethod == org.schabi.newpipe.extractor.stream.DeliveryMethod.PROGRESSIVE_HTTP }
                .filter { it.format?.mimeType?.startsWith("audio/") == true }
                .maxByOrNull { it.averageBitrate }
                ?: info.audioStreams.filter { it.content.isNotBlank() }.maxByOrNull { it.averageBitrate }
                ?: return@withContext null
            StreamSource(audio.content, audio.format?.mimeType ?: "audio/mp4")
        } catch (_: Exception) {
            null
        }
    }

    private fun toOnlineTrack(item: StreamInfoItem): OnlineTrack = OnlineTrack(
        id = "YT_${item.url.substringAfter("v=").substringBefore("&")}",
        source = "YOUTUBE",
        title = item.name,
        artist = item.uploaderName.ifBlank { "Unknown Artist" },
        album = "YouTube Music",
        durationMs = item.duration * 1000L,
        artworkUrl = item.thumbnails.maxByOrNull { it.width }?.url,
        extraUrl = item.url
    )
}

private class OkHttpDownloader(private val client: OkHttpClient) : Downloader() {
    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: NpRequest): NpResponse {
        val method = request.httpMethod()
        val body = request.dataToSend()?.toRequestBody("application/json".toMediaType())
        val builder = Request.Builder()
            .url(request.url())
            .method(method, if (method == "GET" || method == "HEAD") null else body ?: ByteArray(0).toRequestBody())
        var hasUserAgent = false
        request.headers().forEach { (name, values) ->
            if (name.equals("User-Agent", ignoreCase = true)) hasUserAgent = true
            values.forEach { builder.addHeader(name, it) }
        }
        if (!hasUserAgent) builder.header("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
        client.newCall(builder.build()).execute().use { response ->
            return NpResponse(
                response.code,
                response.message,
                response.headers.toMultimap(),
                response.body?.string().orEmpty(),
                response.request.url.toString()
            )
        }
    }
}
