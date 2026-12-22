package com.mrmusic.player.data.repository

import com.mrmusic.player.core.model.Track
import com.mrmusic.player.data.db.LibraryDao
import com.mrmusic.player.data.db.TrackEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LibraryRepository(private val dao: LibraryDao) {
    val tracksFlow: Flow<List<Track>> = dao.allFlow().map { list -> list.map(::toTrack) }

    suspend fun search(query: String): List<Track> = dao.search(query).map(::toTrack)

    suspend fun count(): Int = dao.count()

    suspend fun replaceAll(tracks: List<Track>) {
        dao.clearZip()
        if (tracks.isNotEmpty()) dao.upsertAll(tracks.map(::toEntity))
    }

    /** Adds a single track (downloaded online song, device import) without touching the ZIP library. */
    suspend fun insert(track: Track) = dao.upsertAll(listOf(toEntity(track)))

    suspend fun replaceLocal(tracks: List<Track>) {
        dao.clearLocal()
        if (tracks.isNotEmpty()) dao.upsertAll(tracks.map(::toEntity))
    }

    suspend fun deleteById(id: String) = dao.deleteById(id)

    private fun toTrack(e: TrackEntity) = Track(
        id = e.id,
        entryName = e.entryName,
        fileName = e.fileName,
        title = e.title,
        artist = e.artist,
        album = e.album,
        year = e.year,
        codec = e.codec,
        durationMs = e.durationMs,
        sizeBytes = e.sizeBytes,
        bitrateKbps = e.bitrateKbps,
        sampleRateHz = e.sampleRateHz,
        thumbnailPath = e.thumbnailPath,
        lyrics = e.lyrics,
        indexInZip = e.indexInZip,
        tags = e.tags,
        source = e.source,
        localUri = e.localUri
    )

    private fun toEntity(t: Track) = TrackEntity(
        id = t.id,
        entryName = t.entryName,
        fileName = t.fileName,
        title = t.title,
        artist = t.artist,
        album = t.album,
        year = t.year,
        codec = t.codec,
        durationMs = t.durationMs,
        sizeBytes = t.sizeBytes,
        bitrateKbps = t.bitrateKbps,
        sampleRateHz = t.sampleRateHz,
        thumbnailPath = t.thumbnailPath,
        lyrics = t.lyrics,
        indexInZip = t.indexInZip,
        tags = t.tags,
        source = t.source,
        localUri = t.localUri
    )
}
