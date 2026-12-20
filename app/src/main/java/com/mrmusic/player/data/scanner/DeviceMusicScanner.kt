package com.mrmusic.player.data.scanner

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.mrmusic.player.core.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** Imports songs already on the phone (or SD card) via MediaStore — the same source Mochy uses locally. */
class DeviceMusicScanner(private val context: Context) {

    fun hasPermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun scan(known: Set<String> = emptySet()): List<Track> = withContext(Dispatchers.IO) {
        val result = mutableListOf<Track>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 15000"
        val thumbs = File(context.filesDir, "thumbs").apply { mkdirs() }

        try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection, selection, null, "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val id = "LOCAL_$mediaId"
                    if (known.contains(id)) continue
                    val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId)
                    val title = cursor.getString(titleCol).orEmpty().ifBlank { "Track $mediaId" }
                    val mime = cursor.getString(mimeCol).orEmpty()
                    // Only keep formats Media3 can actually decode; exotic recorder/WhatsApp containers
                    // (AMR, 3GP, MIDI...) used to fail at play time with a container error.
                    if (!isPlayableMime(mime)) continue
                    result += Track(
                        id = id,
                        entryName = title,
                        fileName = title,
                        title = title,
                        artist = cursor.getString(artistCol).takeUnless { it.isNullOrBlank() || it == "<unknown>" } ?: "Unknown Artist",
                        album = cursor.getString(albumCol).takeUnless { it.isNullOrBlank() || it == "<unknown>" } ?: "—",
                        year = "—",
                        codec = codecOfMime(mime),
                        durationMs = cursor.getLong(durationCol),
                        sizeBytes = cursor.getLong(sizeCol),
                        bitrateKbps = 0,
                        sampleRateHz = 0,
                        thumbnailPath = loadThumbnail(uri, File(thumbs, "$id.jpg")),
                        lyrics = null,
                        indexInZip = result.size,
                        tags = listOf(title, mime).joinToString(" "),
                        source = "LOCAL",
                        localUri = uri.toString()
                    )
                }
            }
        } catch (_: Exception) {
            // Permission revoked or MediaStore unavailable: keep whatever was collected.
        }
        result
    }

    private fun loadThumbnail(uri: Uri, dest: File): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val bitmap: Bitmap = context.contentResolver.loadThumbnail(uri, android.util.Size(160, 160), null)
            FileOutputStream(dest).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            dest.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    private fun isPlayableMime(mime: String): Boolean {
        val m = mime.lowercase()
        if (m.isBlank()) return true // unknown mime: let ExoPlayer sniff it
        return listOf("mpeg", "mp3", "mp4", "m4a", "aac", "flac", "ogg", "opus", "wav", "webm")
            .any { m.contains(it) }
    }

    private fun codecOfMime(mime: String): String = when {
        mime.contains("mpeg", true) || mime.contains("mp3", true) -> "MP3"
        mime.contains("opus", true) -> "OPUS"
        mime.contains("mp4", true) || mime.contains("m4a", true) -> "M4A"
        mime.contains("flac", true) -> "FLAC"
        mime.contains("wav", true) -> "WAV"
        else -> "OTHER"
    }
}
