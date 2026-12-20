package com.mrmusic.player.data.scanner

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.mrmusic.player.core.model.Track
import com.mrmusic.player.core.util.entryId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

data class IndexResult(val tracks: List<Track>, val skipped: Int, val audioEntries: Int)

class ArchiveManager(private val context: Context) {
    val localZip: File get() = File(context.filesDir, "archive/bundle.zip")
    private val thumbsDir: File get() = File(context.filesDir, "thumbs")

    init {
        localZip.parentFile?.mkdirs()
        thumbsDir.mkdirs()
    }

    fun assetBundleExists(): Boolean = try {
        context.assets.open("bundle.zip").close()
        true
    } catch (_: Exception) {
        false
    }

    suspend fun ensureBundledArchive(onProgress: (Float) -> Unit): File? = withContext(Dispatchers.IO) {
        if (localZip.exists() && localZip.length() > 0L) return@withContext localZip
        try {
            context.assets.open("bundle.zip").use { input ->
                FileOutputStream(localZip).use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        total += read
                    }
                    onProgress(1f)
                    localZip.length().takeIf { it > 0 } ?: total
                }
            }
            localZip
        } catch (_: Exception) {
            if (localZip.exists()) localZip.delete()
            null
        }
    }

    suspend fun usePickedZip(uri: Uri): File? = withContext(Dispatchers.IO) {
        try {
            val tmp = File(context.filesDir, "archive/picked-${System.currentTimeMillis()}.zip")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmp).use { out -> input.copyTo(out, 64 * 1024) }
            } ?: return@withContext null
            if (localZip.exists()) localZip.delete()
            tmp.renameTo(localZip)
            localZip
        } catch (_: Exception) {
            null
        }
    }

    suspend fun index(file: File, onProgress: (Float, String) -> Unit): IndexResult = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        var skipped = 0
        try {
            ZipFile(file).use { zip ->
                val entries = zip.entries().toList().filter { !it.isDirectory }
                val audio = entries.filter { isAudio(it.name) }
                val lrcByBase = entries.filter { it.name.endsWith(".lrc", ignoreCase = true) }
                    .associate { baseName(it.name) to readText(zip, it) }
                if (audio.isEmpty()) return@withContext IndexResult(emptyList(), 0, 0)

                audio.forEachIndexed { index, entry ->
                    val progress = (index + 1f) / audio.size
                    onProgress(progress, entry.name.substringAfterLast('/'))
                    try {
                        tracks += parseEntry(zip, entry, index, lrcByBase[baseName(entry.name)])
                    } catch (_: Exception) {
                        skipped++
                    }
                }
            }
        } catch (_: Exception) {
            return@withContext IndexResult(emptyList(), skipped, 0)
        }
        IndexResult(tracks.sortedBy { it.indexInZip }, skipped, tracks.size + skipped)
    }

    private fun parseEntry(zip: ZipFile, entry: ZipEntry, index: Int, lyrics: String?): Track {
        val id = entryId(entry.name)
        val name = entry.name.substringAfterLast('/')
        val fileName = name.substringBeforeLast('.', name)
        val codec = codecOf(name)
        var title = ""
        var artist = ""
        var album = ""
        var year = ""
        var cover: ByteArray? = null
        var duration = 0L
        var bitrate = 0
        var rate = 0

        if (codec == "MP3") {
            val head = readHead(zip, entry, 512 * 1024)
            val tail = readTail(zip, entry, 128)
            val parsed = Mp3TagReader.parse(head, tail, entry.size)
            title = parsed.title
            artist = parsed.artist
            album = parsed.album
            year = parsed.year
            cover = parsed.cover
            duration = parsed.durationMs
            bitrate = parsed.bitrateKbps
            rate = parsed.sampleRateHz
        } else {
            val temp = File(context.cacheDir, "probe-$id.${extension(name)}")
            try {
                extractTo(entry, zip, temp)
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(temp.absolutePath)
                    title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty()
                    artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty()
                    album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty()
                    year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR).orEmpty()
                    duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    cover = retriever.embeddedPicture
                    bitrate = 128
                    rate = 44_100
                } finally {
                    retriever.release()
                }
            } finally {
                temp.delete()
            }
        }

        val thumbPath = cover?.let { bytes ->
            val thumb = File(thumbsDir, "$id.jpg")
            FileOutputStream(thumb).use { it.write(bytes) }
            thumb.absolutePath
        }

        return Track(
            id = id,
            entryName = entry.name,
            fileName = fileName,
            title = title.ifBlank { fileName },
            artist = artist.ifBlank { "Unknown Artist" },
            album = album.ifBlank { "—" },
            year = year.ifBlank { "—" },
            codec = codec,
            durationMs = duration,
            sizeBytes = entry.size,
            bitrateKbps = bitrate,
            sampleRateHz = rate,
            thumbnailPath = thumbPath,
            lyrics = lyrics,
            indexInZip = index,
            tags = listOf(title, artist, album, year, codec, fileName).joinToString(" ")
        )
    }

    suspend fun extract(entryName: String, dest: File) = withContext(Dispatchers.IO) {
        ZipFile(localZip).use { zip ->
            val entry = zip.getEntry(entryName) ?: error("Entry missing: $entryName")
            extractTo(entry, zip, dest)
        }
    }

    private fun extractTo(entry: ZipEntry, zip: ZipFile, dest: File) {
        dest.parentFile?.mkdirs()
        zip.getInputStream(entry).use { input ->
            FileOutputStream(dest).use { out -> input.copyTo(out, 64 * 1024) }
        }
    }

    private fun readHead(zip: ZipFile, entry: ZipEntry, limit: Int): ByteArray {
        zip.getInputStream(entry).use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var remaining = limit
            while (remaining > 0) {
                val read = input.read(buffer, 0, minOf(buffer.size, remaining))
                if (read <= 0) break
                out.write(buffer, 0, read)
                remaining -= read
            }
            return out.toByteArray()
        }
    }

    private fun readTail(zip: ZipFile, entry: ZipEntry, count: Int): ByteArray? {
        if (entry.size <= count) return null
        zip.getInputStream(entry).use { input ->
            val skipped = input.skip(entry.size - count)
            if (skipped < entry.size - count) return null
            return input.readBytes()
        }
    }

    private fun readText(zip: ZipFile, entry: ZipEntry): String? = try {
        zip.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) }
    } catch (_: Exception) {
        null
    }

    fun isAudio(name: String): Boolean = extension(name).lowercase() in
        setOf("mp3", "opus", "ogg", "m4a", "aac", "flac", "wav")

    private fun extension(name: String): String = name.substringAfterLast('.', "")

    private fun baseName(name: String): String = name.substringAfterLast('/').substringBeforeLast('.', name)

    fun codecOf(name: String): String = when (extension(name).lowercase()) {
        "mp3" -> "MP3"
        "opus", "ogg" -> "OPUS"
        "m4a", "aac" -> "M4A"
        "flac" -> "FLAC"
        "wav" -> "WAV"
        else -> "OTHER"
    }
}
