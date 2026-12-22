package com.mrmusic.player.diag

import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import com.mrmusic.player.MrMusicApp
import com.mrmusic.player.core.model.Track
import com.mrmusic.player.data.online.JioSaavnProvider
import com.mrmusic.player.data.online.YouTubeProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Debug-only self test: `am broadcast -a com.mrmusic.player.DIAG -n com.mrmusic.player/.diag.DiagReceiver`
 * writes mrmusic-diag.txt to Downloads with real results for indexing, extraction, local playback and
 * online resolution, so failures can be diagnosed without tapping the screen.
 */
class DiagReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            val report = StringBuilder()
            try {
                run(context, report)
            } catch (t: Throwable) {
                report.appendLine("fatal=$t")
            }
            write(context, report.toString())
            pending.finish()
        }
    }

    private suspend fun run(context: Context, out: StringBuilder) {
        val container = (context.applicationContext as MrMusicApp).container
        out.appendLine("time=${java.util.Date()}")
        val local = container.archive.localZip
        out.appendLine("localZip=${if (local.exists()) local.length() else 0L}")
        if (!local.exists()) { out.appendLine("no local zip; skipping zip index test"); 
            val online = container.online.latest("BOTH", loadMore = false)
            out.appendLine("onlineLatest=${online.tracks.size}")
            return
        }
        val result = container.archive.index(local) { _, _ -> }
        out.appendLine("indexed=${result.tracks.size} skipped=${result.skipped}")
        val track = result.tracks.firstOrNull()
        if (track != null) {
            out.appendLine("first=${track.entryName}")
            out.appendLine("tags title=${track.title} artist=${track.artist} dur=${track.durationMs}")
            val dest = File(container.extraction.directory, "diag.${track.entryName.substringAfterLast('.')}")
            try {
                container.archive.extract(track.entryName, dest)
                out.appendLine("extractBytes=${dest.length()}")
            } catch (t: Throwable) {
                out.appendLine("extractFail=$t")
            }
            out.appendLine("exoLocal=${testPlayer(context, container.dataSourceFactory, zipUri(track))}")
        }

        out.appendLine("devPerm=${container.deviceScanner.hasPermission()}")
        val devTracks = runCatching { container.deviceScanner.scan() }.getOrDefault(emptyList())
        out.appendLine("devCount=${devTracks.size}")
        devTracks.firstOrNull { !it.localUri.isNullOrBlank() }?.let { dev ->
            out.appendLine("devFirst=${dev.codec} ${dev.displayTitle}")
            out.appendLine("devExo=${testPlayer(context, container.dataSourceFactory, android.net.Uri.parse(dev.localUri))}")
        }

        val http = OkHttpClient.Builder().callTimeout(40, TimeUnit.SECONDS).build()
        val yt = YouTubeProvider(http)
        val ytPage = yt.search("arijit singh", false)
        out.appendLine("ytSearch=${ytPage.tracks.size} hasMore=${ytPage.hasMore}")
        ytPage.tracks.firstOrNull()?.let { t ->
            val stream = yt.resolve(t)
            out.appendLine("ytResolve=${stream?.url?.take(90)}")
            if (stream != null) {
                out.appendLine("ytHead=${head(http, stream.url)}")
                out.appendLine("ytExo=${testPlayer(context, container.dataSourceFactory, android.net.Uri.parse(stream.url), stream.mime)}")
            }
        }
        val latestPage = container.online.latest("BOTH", false)
        out.appendLine("latestCount=${latestPage.tracks.size} hasMore=${latestPage.hasMore}")
        latestPage.tracks.take(5).forEach { t ->
            val src = container.online.resolve(t)
            out.appendLine("latestTrack=${t.displayTitle.take(50)} src=${t.source} resolve=${if (src != null) src.url.take(60) else "null"}")
        }
        val js = JioSaavnProvider(http)
        val jsPage = js.search("kesariya", 1)
        out.appendLine("jsSearch=${jsPage.tracks.size}")
        jsPage.tracks.firstOrNull()?.let { t ->
            val stream = js.resolve(t)
            out.appendLine("jsResolve=${stream?.url?.take(90)}")
            if (stream != null) {
                out.appendLine("jsHead=${head(http, stream.url)}")
                out.appendLine("jsExo=${testPlayer(context, container.dataSourceFactory, android.net.Uri.parse(stream.url), stream.mime)}")
            }
        }
    }

    private fun zipUri(track: Track): android.net.Uri = "mrmusic://track/${track.id}".toUri().buildUpon()
        .appendQueryParameter("entry", URLEncoder.encode(track.entryName, "UTF-8"))
        .appendQueryParameter("id", track.id)
        .build()

    private fun head(client: OkHttpClient, url: String): String = try {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
            .header("Range", "bytes=0-1024")
            .build()
        client.newCall(request).execute().use { r ->
            "code=${r.code} type=${r.header("Content-Type")} len=${r.header("Content-Length")}"
        }
    } catch (t: Throwable) {
        "fail=$t"
    }

    private suspend fun testPlayer(
        context: Context,
        factory: DataSource.Factory,
        uri: android.net.Uri,
        mime: String? = null
    ): String {
        val done = CompletableDeferred<String>()
        withContext(Dispatchers.Main) {
            val player = ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(factory, DefaultExtractorsFactory()))
                .build()
            player.setMediaItem(MediaItem.Builder().setUri(uri).apply { if (mime != null) setMimeType(mime) }.build())
            player.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY) {
                        done.complete("READY duration=${player.duration}")
                        player.release()
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    done.complete("ERROR ${error.errorCodeName}: ${error.message}")
                    player.release()
                }
            })
            player.prepare()
            player.play()
        }
        return withTimeoutOrNull(20_000) { done.await() } ?: "TIMEOUT"
    }

    private fun write(context: Context, text: String) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "mrmusic-diag.txt")
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                resolver.delete(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    "${MediaStore.MediaColumns.DISPLAY_NAME}=?",
                    arrayOf("mrmusic-diag.txt")
                )
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
                resolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
            } else {
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                File(dir, "mrmusic-diag.txt").writeText(text)
            }
        } catch (_: Throwable) {
        }
    }
}
