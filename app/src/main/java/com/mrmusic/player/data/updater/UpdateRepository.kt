package com.mrmusic.player.data.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.mrmusic.player.core.model.UpdateInfo
import com.mrmusic.player.core.util.Fmt
import com.mrmusic.player.core.util.isNewerVersion
import com.mrmusic.player.data.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class UpdateRepository(
    private val context: Context,
    private val settings: SettingsRepository,
    private val installedVersion: String
) {
    // GitHub repository name. Change here if the repo is renamed; owner is configurable in Settings.
    private val repoName = "Mr-music-"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun check(): UpdateInfo = withContext(Dispatchers.IO) {
        val owner = settings.settings.value.githubOwner.trim()
            .removePrefix("@").removeSuffix("/").substringBefore(" ")
            .takeIf { it.matches(Regex("[A-Za-z0-9-]+")) }
            ?: com.mrmusic.player.core.model.DEFAULT_GITHUB_OWNER
        if (owner.isBlank()) {
            return@withContext UpdateInfo(error = "Set the GitHub owner in Settings → App Updates first.")
        }
        val url = "https://api.github.com/repos/$owner/$repoName/releases/latest"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Mr-Music-OTA")
            .build()
        try {
            val body = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext UpdateInfo(error = "GitHub returned HTTP ${response.code}")
                }
                response.body?.string().orEmpty()
            }
            val release = JSONObject(body)
            val tag = release.optString("tag_name").ifBlank { release.optString("name") }
            val newer = tag.isNotBlank() && isNewerVersion(tag, installedVersion)
            val assets = release.optJSONArray("assets")
            var apkUrl = ""
            var apkName = ""
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url")
                        apkName = name
                        break
                    }
                }
            }
            val notes = release.optString("body")
            val checksum = Regex("""\b[a-fA-F0-9]{64}\b""").find(notes)?.value ?: ""
            UpdateInfo(
                available = newer,
                tagName = tag,
                title = release.optString("name").ifBlank { tag },
                body = notes,
                apkUrl = apkUrl,
                checksum = checksum,
                error = if (newer && apkUrl.isBlank()) "Release has no APK asset." else ""
            )
        } catch (e: Exception) {
            UpdateInfo(error = "Update check failed (offline or rate-limited): ${e.message ?: "unknown error"}")
        }
    }

    suspend fun download(url: String, fileName: String, onProgress: (Float) -> Unit): File? =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder().url(url).header("User-Agent", "Mr-Music-OTA").build()
                val dest = File(context.cacheDir, fileName)
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body ?: return@withContext null
                    val total = body.contentLength()
                    var downloaded = 0L
                    FileOutputStream(dest).use { out ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(32 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                out.write(buffer, 0, read)
                                downloaded += read
                                if (total > 0) onProgress(downloaded.toFloat() / total)
                            }
                        }
                    }
                }
                onProgress(1f)
                dest
            } catch (_: Exception) {
                null
            }
        }

    fun verify(file: File, expected: String): Boolean =
        expected.isBlank() || Fmt.sha256(file)?.equals(expected, ignoreCase = true) == true

    fun install(file: File) {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
