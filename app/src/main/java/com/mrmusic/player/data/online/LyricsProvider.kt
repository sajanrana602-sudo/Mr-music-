package com.mrmusic.player.data.online

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class LyricsProvider {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun fetch(title: String, artist: String, durationSec: Int = 0): String? = withContext(Dispatchers.IO) {
        runCatching {
            val qTitle = URLEncoder.encode(title, "UTF-8")
            val qArtist = URLEncoder.encode(artist, "UTF-8")
            val url = "https://lrclib.net/api/get?artist_name=$qArtist&track_name=$qTitle" +
                (if (durationSec > 0) "&duration=$durationSec" else "")
            val req = Request.Builder().url(url).header("User-Agent", "MrMusic/1.0").build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@withContext null
                val body = res.body?.string().orEmpty()
                val json = JSONObject(body)
                val synced = json.optString("syncedLyrics").trim()
                val plain = json.optString("plainLyrics").trim()
                when {
                    synced.isNotBlank() -> synced
                    plain.isNotBlank() -> plain
                    else -> null
                }
            }
        }.getOrNull()
    }
}
