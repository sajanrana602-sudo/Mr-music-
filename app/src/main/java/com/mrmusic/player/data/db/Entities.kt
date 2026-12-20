package com.mrmusic.player.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "tracks", indices = [Index(value = ["title"]), Index(value = ["artist"])])
data class TrackEntity(
    @PrimaryKey val id: String,
    val entryName: String,
    val fileName: String,
    val title: String,
    val artist: String,
    val album: String,
    val year: String,
    val codec: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val thumbnailPath: String?,
    val lyrics: String?,
    val indexInZip: Int,
    val tags: String,
    @ColumnInfo(defaultValue = "ZIP") val source: String = "ZIP",
    val localUri: String? = null
)
