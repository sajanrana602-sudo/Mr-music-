package com.mrmusic.player.data.online

import android.util.Base64
import androidx.core.text.HtmlCompat
import com.mrmusic.player.core.model.OnlinePage
import com.mrmusic.player.core.model.OnlineTrack
import com.mrmusic.player.core.model.StreamSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/** JioSaavn via its public web API. Stream URLs are DES-encrypted with the well-known web key. */
class JioSaavnProvider(private val client: OkHttpClient) {

    suspend fun search(query: String, page: Int = 1): OnlinePage = withContext(Dispatchers.IO) {
        try {
            val url = "https://www.jiosaavn.com/api.php?__call=search.getResults" +
                "&q=${URLEncoder.encode(query, "UTF-8")}" +
                "&_format=json&_marker=0&api_version=4&ctx=web6dot0&n=30&p=$page"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                .build()
            val body = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext OnlinePage()
                response.body?.string().orEmpty()
            }
            val results = JSONObject(body).optJSONArray("results") ?: return@withContext OnlinePage()
            val tracks = (0 until results.length()).mapNotNull { index ->
                val item = results.optJSONObject(index) ?: return@mapNotNull null
                val more = item.optJSONObject("more_info")
                OnlineTrack(
                    id = "JS_${item.optString("id")}",
                    source = "JIOSAAVN",
                    title = html(item.optString("title")),
                    artist = html(item.optString("subtitle")).substringBefore(" - ").ifBlank { "Unknown Artist" },
                    album = html(more?.optString("album").orEmpty()).ifBlank { "JioSaavn" },
                    durationMs = (more?.optString("duration")?.toLongOrNull() ?: 0L) * 1000L,
                    artworkUrl = item.optString("image").replace("150x150", "500x500").ifBlank { null },
                    extraUrl = more?.optString("encrypted_media_url").orEmpty().ifBlank { null }
                )
            }
            OnlinePage(tracks, tracks.size >= 30)
        } catch (_: Exception) {
            OnlinePage()
        }
    }

    suspend fun resolve(track: OnlineTrack): StreamSource? = withContext(Dispatchers.IO) {
        val encrypted = track.extraUrl ?: return@withContext null
        val url = decrypt(encrypted) ?: return@withContext null
        // Try the highest quality first, then fall back to the exact URL the API gave us.
        val candidates = buildList {
            listOf("_320.mp4", "_160.mp4", "_96.mp4", "_12.mp4").forEach { suffix ->
                if (url.contains(suffix)) add(url.substringBefore(suffix) + "_320.mp4")
            }
            add(url)
        }.distinct()
        val working = candidates.firstOrNull { candidate -> headOk(candidate) } ?: url
        StreamSource(working, "audio/mp4")
    }

    private fun headOk(url: String): Boolean = try {
        val request = Request.Builder().url(url).head()
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
            .build()
        client.newCall(request).execute().use { it.isSuccessful }
    } catch (_: Exception) {
        false
    }

    private fun html(raw: String): String =
        HtmlCompat.fromHtml(raw, HtmlCompat.FROM_HTML_MODE_LEGACY).toString().trim()

    companion object {
        private const val WEB_KEY = "38346591"

        /** DES/ECB decryption used by the JioSaavn web player. */
        fun decrypt(encrypted: String): String? = try {
            val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(WEB_KEY.toByteArray(), "DES"))
            String(cipher.doFinal(Base64.decode(encrypted, Base64.DEFAULT)), Charsets.UTF_8).trim()
        } catch (_: Exception) {
            null
        }
    }
}
