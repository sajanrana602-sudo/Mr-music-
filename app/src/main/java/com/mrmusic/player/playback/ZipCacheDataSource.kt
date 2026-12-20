package com.mrmusic.player.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.FileDataSource
import androidx.media3.datasource.TransferListener
import com.mrmusic.player.data.repository.ExtractionManager
import com.mrmusic.player.data.repository.SettingsRepository
import com.mrmusic.player.data.scanner.ArchiveManager
import kotlinx.coroutines.runBlocking
import java.io.File
import java.net.URLDecoder

/**
 * ExoPlayer DataSource that materialises a ZIP entry into the bounded LRU audio cache the first time it is
 * opened, then serves the extracted file. MediaItems carry `id` and `entry` query parameters so playback can
 * start instantly for any track without extracting the whole archive up front.
 *
 * Anything that is not a `mrmusic://` URI (online streams, MediaStore content, downloaded files) is delegated
 * to a [DefaultDataSource], which handles http(s), content and file schemes.
 */
@UnstableApi
class ZipCacheDataSourceFactory(
    private val context: Context,
    private val archive: ArchiveManager,
    private val extraction: ExtractionManager,
    private val settings: SettingsRepository
) : DataSource.Factory {
    override fun createDataSource(): DataSource =
        ZipCacheDataSource(context, archive, extraction, settings)
}

@UnstableApi
private class ZipCacheDataSource(
    context: Context,
    private val archive: ArchiveManager,
    private val extraction: ExtractionManager,
    private val settings: SettingsRepository
) : DataSource {
    private val fileSource = FileDataSource()
    private val fallback: DataSource = DefaultDataSource.Factory(context).createDataSource()

    /** Whichever source was opened last; read/close/getUri must follow it, not always the file source. */
    private var active: DataSource = fileSource

    override fun open(dataSpec: DataSpec): Long {
        val uri = dataSpec.uri
        if (uri.scheme != "mrmusic") {
            active = fallback
            return fallback.open(dataSpec)
        }
        val entry = uri.getQueryParameter("entry")?.let { URLDecoder.decode(it, "UTF-8") }
        val id = uri.getQueryParameter("id") ?: "unknown"
        if (entry.isNullOrBlank()) error("Missing ZIP entry for $uri")
        val ext = entry.substringAfterLast('.', "mp3")
        val file = File(extraction.directory, "$id.$ext")
        if (!file.exists() || file.length() <= 0L) {
            val temp = File(extraction.directory, "$id.part")
            runBlocking { archive.extract(entry, temp) }
            if (!temp.renameTo(file)) {
                temp.copyTo(file, overwrite = true)
                temp.delete()
            }
        }
        file.setLastModified(System.currentTimeMillis())
        extraction.trimAfterOpen(settings.settings.value.cacheLimitMb * 1024 * 1024L, id)
        val rewritten = dataSpec.buildUpon().setUri(Uri.fromFile(file)).build()
        active = fileSource
        return fileSource.open(rewritten)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = active.read(buffer, offset, length)

    override fun getUri(): Uri? = active.uri ?: Uri.EMPTY

    override fun close() = active.close()

    override fun addTransferListener(transferListener: TransferListener) {
        fileSource.addTransferListener(transferListener)
        fallback.addTransferListener(transferListener)
    }
}
