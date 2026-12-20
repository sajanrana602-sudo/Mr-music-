package com.mrmusic.player.data.repository

import android.content.Context
import com.mrmusic.player.core.model.AppSettings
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
        githubOwner = prefs.getString("githubOwner", "") ?: "",
        snoozedVersion = prefs.getString("snoozedVersion", "") ?: "",
        lastFmApiKey = prefs.getString("lastFmApiKey", "") ?: ""
    )

    fun update(block: (AppSettings) -> AppSettings) {
        val next = block(_settings.value)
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
}
