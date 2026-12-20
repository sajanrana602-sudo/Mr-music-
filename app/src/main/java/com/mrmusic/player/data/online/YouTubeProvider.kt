package com.mrmusic.player.data.online

import com.mrmusic.player.core.model.OnlineTrack
import com.mrmusic.player.core.model.StreamSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as NpRequest
import org.schabi.newpipe.extractor.downloader.Response as NpResponse
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException

/**
 * YouTube / YouTube Music through NewPipeExtractor (GPL-3.0, same as this app).
 * Extractor work is slow and brittle by nature, so every failure degrades to an empty result.
 */
class YouTubeProvider(private val client: OkHttpClient) {

    @Volatile
    private var initialized = false

    private fun ensureInit() {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                NewPipe.init(OkHttpDownloader(client))
                initialized = true
            }
        }
    }

    suspend fun search(query: String): List<OnlineTrack> = withContext(Dispatchers.IO) {
        try {
            ensureInit()
            val extractor = ServiceList.YouTube.getSearchExtractor(query)
            extractor.fetchPage()
            extractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .filter { it.duration > 0 }
                .map { item ->
                    OnlineTrack(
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
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun resolve(track: OnlineTrack): StreamSource? = withContext(Dispatchers.IO) {
        try {
            ensureInit()
            val url = track.extraUrl ?: return@withContext null
            val info = StreamInfo.getInfo(ServiceList.YouTube, url)
            val audio = info.audioStreams
                .filter { it.content.isNotBlank() }
                .maxByOrNull { it.averageBitrate }
                ?: return@withContext null
            StreamSource(audio.content, audio.format?.mimeType ?: "audio/mp4")
        } catch (_: Exception) {
            null
        }
    }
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
