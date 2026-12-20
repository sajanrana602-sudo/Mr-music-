package com.mrmusic.player.data.repository

import android.content.Context
import com.mrmusic.player.core.model.Track
import com.mrmusic.player.data.scanner.ArchiveManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class ExtractionManager(private val context: Context, private val archive: ArchiveManager) {
    val directory: File = File(context.filesDir, "audio").apply { mkdirs() }
    private val audioDir: File get() = directory

    fun pathFor(track: Track): File = File(audioDir, "${track.id}.${track.entryName.substringAfterLast('.', "mp3")}")

    suspend fun ensure(track: Track, cacheLimitBytes: Long, protectedId: String?): File = withContext(Dispatchers.IO) {
        val file = pathFor(track)
        if (!file.exists() || file.length() <= 0L) archive.extract(track.entryName, file)
        file.setLastModified(System.currentTimeMillis())
        trim(cacheLimitBytes, protectedId)
        file
    }

    fun clear() {
        audioDir.listFiles()?.forEach { if (it.isFile) it.delete() }
    }

    fun stats(): Pair<Long, Int> {
        val files = audioDir.listFiles()?.filter { it.isFile } ?: emptyList()
        return files.sumOf { it.length() } to files.size
    }

    fun trimAfterOpen(limitBytes: Long, protectedId: String?) = trim(limitBytes, protectedId)

    private fun trim(limitBytes: Long, protectedId: String?) {
        val files = audioDir.listFiles()?.filter { it.isFile }?.toMutableList() ?: return
        var total = files.sumOf { it.length() }
        if (total <= limitBytes) return
        val protectedName = protectedId?.let { id -> files.firstOrNull { it.name.startsWith(id) }?.name }
        files.sortBy { it.lastModified() }
        for (file in files) {
            if (total <= limitBytes) break
            if (file.name == protectedName) continue
            if (file.delete()) total -= file.length()
        }
    }
}
