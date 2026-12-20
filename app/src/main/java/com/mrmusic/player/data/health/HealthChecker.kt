package com.mrmusic.player.data.health

import android.content.Context
import com.mrmusic.player.core.model.HealthReport
import com.mrmusic.player.data.repository.LibraryRepository
import com.mrmusic.player.data.scanner.ArchiveManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class HealthChecker(
    private val context: Context,
    private val archive: ArchiveManager,
    private val library: LibraryRepository
) {
    suspend fun report(): HealthReport = withContext(Dispatchers.IO) {
        val missing = AssetRegistry.SLOTS.filter { AssetRegistry.find(context, it) == null }.map { it.key }
        val found = AssetRegistry.SLOTS.size - missing.size
        val assetOk = archive.assetBundleExists()
        val assetBytes = try {
            context.assets.openFd("bundle.zip").length
        } catch (_: Exception) {
            0L
        }
        val local = archive.localZip
        val localOk = local.exists() && local.length() > 0L
        val count = library.count()
        val summary = buildString {
            append("Drawables: $found/${AssetRegistry.SLOTS.size} slots resolved. ")
            append("assets/bundle.zip: ${if (assetOk) "present" else "MISSING"}. ")
            append("Local archive: ${if (localOk) "ready" else "not copied"}. ")
            append("Room cache: $count tracks.")
        }
        HealthReport(
            drawableTotal = AssetRegistry.SLOTS.size,
            drawableFound = found,
            missingSlots = missing,
            assetZipPresent = assetOk,
            assetZipBytes = assetBytes,
            localZipPresent = localOk,
            localZipBytes = if (localOk) local.length() else 0L,
            roomTrackCount = count,
            summary = summary
        )
    }
}
