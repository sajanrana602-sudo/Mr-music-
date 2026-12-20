package com.mrmusic.player.data.online

import com.mrmusic.player.core.model.ArtistInfo
import com.mrmusic.player.data.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

/** Artist biography and similar artists from Last.fm. Needs a free API key (Settings → Online). */
class LastFmClient(private val client: OkHttpClient, private val settings: SettingsRepository) {

    suspend fun artistInfo(artist: String): ArtistInfo? = withContext(Dispatchers.IO) {
        val key = settings.settings.value.lastFmApiKey.trim()
        if (key.isBlank() || artist.isBlank() || artist == "Unknown Artist") return@withContext null
        try {
            val url = "https://ws.audioscrobbler.com/2.0/?method=artist.getinfo" +
                "&artist=${URLEncoder.encode(artist, "UTF-8")}" +
                "&api_key=${URLEncoder.encode(key, "UTF-8")}&format=json"
            val body = client.newCall(Request.Builder().url(url).build()).execute().use {
                if (!it.isSuccessful) return@withContext null
                it.body?.string().orEmpty()
            }
            val artistJson = JSONObject(body).optJSONObject("artist") ?: return@withContext null
            val bio = artistJson.optJSONObject("bio")?.optString("summary")
                ?.replace(Regex("<a[^>]*>.*?</a>", RegexOption.DOT_MATCHES_ALL), "")
                ?.trim()
                .orEmpty()
            val similar = artistJson.optJSONObject("similar")?.optJSONArray("artist")
            val similarNames = buildList {
                if (similar != null) for (i in 0 until similar.length()) {
                    similar.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let(::add)
                }
            }
            ArtistInfo(
                name = artistJson.optString("name").ifBlank { artist },
                bio = bio,
                listeners = artistJson.optString("stats", "{}")
                    .let { runCatching { JSONObject(it).optString("listeners") }.getOrDefault("") },
                similar = similarNames
            )
        } catch (_: Exception) {
            null
        }
    }
}
