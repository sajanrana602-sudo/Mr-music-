package com.mrmusic.player

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.mrmusic.player.data.db.MusicDatabase
import com.mrmusic.player.data.health.HealthChecker
import com.mrmusic.player.data.online.JioSaavnProvider
import com.mrmusic.player.data.online.LastFmClient
import com.mrmusic.player.data.online.OnlineRepository
import com.mrmusic.player.data.online.YouTubeProvider
import com.mrmusic.player.data.repository.ExtractionManager
import com.mrmusic.player.data.repository.LibraryRepository
import com.mrmusic.player.data.repository.SettingsRepository
import com.mrmusic.player.data.scanner.ArchiveManager
import com.mrmusic.player.data.scanner.DeviceMusicScanner
import com.mrmusic.player.data.updater.UpdateRepository
import com.mrmusic.player.playback.ZipCacheDataSourceFactory
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class MrMusicApp : Application() {
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationContext)
    }
}

class AppContainer(context: Context) {
    val archive = ArchiveManager(context)
    val deviceScanner = DeviceMusicScanner(context)
    val settings = SettingsRepository(context)
    private val database = Room.databaseBuilder(context, MusicDatabase::class.java, "mrmusic-library.db")
        .addMigrations(MusicDatabase.MIGRATION_1_2)
        .build()
    val library = LibraryRepository(database.libraryDao())
    val extraction = ExtractionManager(context, archive)
    val dataSourceFactory = ZipCacheDataSourceFactory(context, archive, extraction, settings)
    val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .build()
    val online = OnlineRepository(JioSaavnProvider(http), YouTubeProvider(http))
    val lastFm = LastFmClient(http, settings)
    val lyrics = com.mrmusic.player.data.online.LyricsProvider()
    val health = HealthChecker(context, archive, library)
    val update = UpdateRepository(context, settings, installedVersion(context))
    private val packageInfo = try {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0)
    } catch (_: Exception) {
        null
    }
    val versionName: String = packageInfo?.versionName ?: "1.0"

    private companion object {
        fun installedVersion(context: Context): String = try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }
}
