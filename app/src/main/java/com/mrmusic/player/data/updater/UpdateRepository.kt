package com.mrmusic.player.data.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.mrmusic.player.core.model.DEFAULT_GITHUB_OWNER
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
            .ifBlank { DEFAULT_GITHUB_OWNER }
        val apiUrl = "https://api.github.com/repos/$owner/$repoName/releases/latest"
        try {
            val request = Request.Builder().url(apiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "MrMusic-Updater")
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val json = JSONObject(body)
                    val tag = json.optString("tag_name", "")
                    if (tag.isBlank()) return@withContext UpdateInfo(error = "Latest release has no tag")
                    if (tag == settings.settings.value.snoozedVersion) return@withContext UpdateInfo()
                    val isNewer = tag.removePrefix("v") != installedVersion.removePrefix("v") &&
                        isNewerVersion(tag, installedVersion)
                    val asset = json.optJSONArray("assets")?.let { arr ->
                        (0 until arr.length()).asSequence()
                            .map { arr.getJSONObject(it) }
                            .firstOrNull { it.optString("name").endsWith(".apk") }
                    }
                    val apkUrl = asset?.optString("browser_download_url").orEmpty()
                        .ifBlank { "https://github.com/$owner/$repoName/releases/latest/download/app-debug.apk" }
                    val notes = json.optString("body", "").take(500)
                    val title = json.optString("name", tag)
                    val checksum = extractChecksum(notes)
                    return@withContext UpdateInfo(
                        available = isNewer,
                        tagName = tag,
                        title = title,
                        body = notes,
                        apkUrl = apkUrl,
                        checksum = checksum
                    )
                }
                val fallback = runCatching { checkViaRedirect(owner) }.getOrNull()
                if (fallback != null) return@withContext fallback
                val msg = when (response.code) {
                    403 -> "GitHub rate limit. Try again later or install APK manually."
                    404 -> "No GitHub release found for $owner/$repoName yet."
                    else -> "GitHub HTTP ${response.code}"
                }
                return@withContext UpdateInfo(error = msg)
            }
        } catch (t: Throwable) {
            val fallback = runCatching { checkViaRedirect(owner) }.getOrNull()
            if (fallback != null) return@withContext fallback
            return@withContext UpdateInfo(error = t.message ?: "Update check failed")
        }
    }

    private fun checkViaRedirect(owner: String): UpdateInfo? {
        val latestUrl = "https://github.com/$owner/$repoName/releases/latest"
        val req = Request.Builder().url(latestUrl).header("User-Agent", "MrMusic-Updater").build()
        client.newCall(req).execute().use { response ->
            if (!response.isSuccessful) return null
            val tag = response.request.url.pathSegments.lastOrNull().orEmpty()
            if (tag.isBlank() || tag == "latest") return null
            if (tag == settings.settings.value.snoozedVersion) return UpdateInfo()
            val isNewer = tag.removePrefix("v") != installedVersion.removePrefix("v") && isNewerVersion(tag, installedVersion)
            val apkUrl = "https://github.com/$owner/$repoName/releases/download/$tag/app-debug.apk"
            return UpdateInfo(
                available = isNewer,
                tagName = tag,
                title = "Mr Music $tag",
                body = "New version $tag is available.",
                apkUrl = apkUrl,
                checksum = ""
            )
        }
    }

    suspend fun download(url: String, fileName: String, onProgress: (Float) -> Unit): File? =
        withContext(Dispatchers.IO) {
            val candidates = listOf(
                url,
                url.replace("https://github.com/", "https://github.com/") // no-op placeholder
            ).distinct()
            for (candidate in candidates) {
                try {
                    val request = Request.Builder().url(candidate)
                        .header("User-Agent", "MrMusic-Updater")
                        .header("Accept", "application/octet-stream")
                        .build()
                    val dest = File(context.cacheDir, fileName)
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            // try fallback below
                            return@use
                        }
                        val body = response.body ?: return@use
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
                        if (dest.exists() && dest.length() > 1024) {
                            onProgress(1f)
                            return@withContext dest
                        }
                    }
                } catch (_: Exception) {
                    // try next
                }
            }
            // Final fallback: direct latest/download URL by owner+repo
            try {
                val owner = settings.settings.value.githubOwner.trim().removePrefix("@").removeSuffix("/").substringBefore(" ").ifBlank { DEFAULT_GITHUB_OWNER }
                val fallback = "https://github.com/$owner/$repoName/releases/latest/download/app-debug.apk"
                if (url != fallback) {
                    val request = Request.Builder().url(fallback)
                        .header("User-Agent", "MrMusic-Updater")
                        .header("Accept", "application/octet-stream")
                        .build()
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
                        if (dest.exists() && dest.length() > 1024) { onProgress(1f); return@withContext dest }
                    }
                }
            } catch (_: Exception) { }
            null
        }

    fun verify(file: File, expected: String): Boolean =
        expected.isBlank() || Fmt.sha256(file)?.equals(expected, ignoreCase = true) == true

    private fun extractChecksum(notes: String): String {
        val m = Regex("(?i)sha-?256\\s*:?\\s*([a-fA-F0-9]{64})").find(notes)
        return m?.groupValues?.getOrNull(1).orEmpty()
    }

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
