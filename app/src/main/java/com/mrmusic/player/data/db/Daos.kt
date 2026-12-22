package com.mrmusic.player.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {
    @Query("SELECT * FROM tracks ORDER BY indexInZip ASC")
    fun allFlow(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE title LIKE '%' || :q || '%' OR artist LIKE '%' || :q || '%' OR album LIKE '%' || :q || '%' OR codec LIKE '%' || :q || '%' OR tags LIKE '%' || :q || '%' OR fileName LIKE '%' || :q || '%' ORDER BY indexInZip ASC")
    suspend fun search(q: String): List<TrackEntity>

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun count(): Int

    @Upsert
    suspend fun upsertAll(tracks: List<TrackEntity>)

    @Query("DELETE FROM tracks WHERE source = 'LOCAL'")
    suspend fun clearLocal()

    @Query("DELETE FROM tracks WHERE source = 'ZIP'")
    suspend fun clearZip()

    @Query("DELETE FROM tracks")
    suspend fun clear()

    @Query("DELETE FROM tracks WHERE id = :id")
    suspend fun deleteById(id: String)
}
