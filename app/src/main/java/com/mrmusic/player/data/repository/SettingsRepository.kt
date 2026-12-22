package com.mrmusic.player.data.repository

import android.content.Context
import com.mrmusic.player.core.model.AppSettings
import com.mrmusic.player.core.model.DEFAULT_GITHUB_OWNER
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences("mrmusic_settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load() = AppSettings(
        profileName = prefs.getString("profileName", "Rahul") ?: "Rahul",
        autoIndex = prefs.getBoolean("autoIndex", true),
        cacheLimitMb = prefs.getInt("cacheLimitMb", 10).coerceIn(1, 100),
        preferredCodec = prefs.getString("preferredCodec", "MP3") ?: "MP3",
        backgroundPlayback = prefs.getBoolean("backgroundPlayback", true),
        media3Session = prefs.getBoolean("media3Session", true),
        equalizer = prefs.getBoolean("equalizer", false),
        theme = prefs.getString("theme", "Prismatic Cosmic Aurora") ?: "Prismatic Cosmic Aurora",
        visualizer = prefs.getBoolean("visualizer", true),
        lyricsEnabled = prefs.getBoolean("lyricsEnabled", true),
        githubOwner = sanitizeOwner(prefs.getString("githubOwner", DEFAULT_GITHUB_OWNER)),
        snoozedVersion = prefs.getString("snoozedVersion", "") ?: "",
        lastFmApiKey = prefs.getString("lastFmApiKey", "") ?: ""
    )

    fun update(block: (AppSettings) -> AppSettings) {        val next = block(_settings.value)
        prefs.edit().apply {
            putString("profileName", next.profileName)
            putBoolean("autoIndex", next.autoIndex)
            putInt("cacheLimitMb", next.cacheLimitMb)
            putString("preferredCodec", next.preferredCodec)
            putBoolean("backgroundPlayback", next.backgroundPlayback)
            putBoolean("media3Session", next.media3Session)
            putBoolean("equalizer", next.equalizer)
            putString("theme", next.theme)
            putBoolean("visualizer", next.visualizer)
            putBoolean("lyricsEnabled", next.lyricsEnabled)
            putString("githubOwner", next.githubOwner)
            putString("snoozedVersion", next.snoozedVersion)
            putString("lastFmApiKey", next.lastFmApiKey)
            apply()
        }
        _settings.value = next
    }

    fun markPlacementConfirmed() = prefs.edit().putBoolean("placementConfirmed", true).apply()
    fun placementConfirmed(): Boolean = prefs.getBoolean("placementConfirmed", false)

    private fun sanitizeOwner(raw: String?): String {
        val cleaned = (raw ?: "").trim().removePrefix("@").removeSuffix("/").substringBefore(" ")
        return if (cleaned.matches(Regex("[A-Za-z0-9-]+"))) cleaned else DEFAULT_GITHUB_OWNER
    }

    /** Play counts power the "Top Played" shortcut; stored as id=count pairs. */
    fun playCounts(): Map<String, Int> = (prefs.getString("playCounts", "") ?: "")
        .split(',')
        .mapNotNull { part ->
            val pieces = part.split('=', limit = 2)
            if (pieces.size == 2) pieces[0] to (pieces[1].toIntOrNull() ?: 0) else null
        }
        .toMap()

    fun incrementPlay(id: String) {
        val counts = playCounts().toMutableMap()
        counts[id] = (counts[id] ?: 0) + 1
        prefs.edit().putString("playCounts", counts.entries.joinToString(",") { "${it.key}=${it.value}" }).apply()
    }

    fun saveWatchLater(json: String) = prefs.edit().putString("watchLater", json).apply()
    fun loadWatchLater(): String = prefs.getString("watchLater", "[]") ?: "[]"

    fun savePlaylists(json: String) = prefs.edit().putString("playlists", json).apply()
    fun loadPlaylists(): String = prefs.getString("playlists", "[]") ?: "[]"
}
