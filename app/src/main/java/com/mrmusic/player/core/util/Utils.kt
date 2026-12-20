package com.mrmusic.player.core.util

import com.mrmusic.player.core.model.LyricLine
import java.io.File
import java.security.MessageDigest

object Fmt {
    fun duration(ms: Long): String {
        if (ms <= 0) return "00:00"
        val total = ms / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    fun bytes(value: Long): String = when {
        value >= 1024L * 1024 * 1024 -> "%.1f GB".format(value / (1024.0 * 1024 * 1024))
        value >= 1024L * 1024 -> "%.1f MB".format(value / (1024.0 * 1024))
        value >= 1024L -> "%.1f KB".format(value / 1024.0)
        else -> "$value B"
    }

    fun sha256(file: File): String? = try {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    } catch (_: Exception) {
        null
    }
}

private val LRC_LINE = Regex("""^\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\](.*)$""")

/** Parses LRC timestamps; when there are none, returns a single plain-text line at 0. */
fun parseLyrics(raw: String?): List<LyricLine> {
    if (raw.isNullOrBlank()) return emptyList()
    val lines = raw.lineSequence().mapNotNull { line ->
        LRC_LINE.matchEntire(line.trim())?.let { m ->
            val minutes = m.groupValues[1].toLongOrNull() ?: 0L
            val seconds = m.groupValues[2].toLongOrNull() ?: 0L
            val fraction = m.groupValues[3]
            val millis = if (fraction.isBlank()) 0L else {
                val v = fraction.toLongOrNull() ?: 0L
                if (fraction.length == 2) v * 10L else if (fraction.length == 1) v * 100L else v
            }
            val text = m.groupValues[4].trim()
            if (text.isBlank()) null else LyricLine(minutes * 60_000L + seconds * 1000L + millis, text)
        }
    }.sortedBy { it.timeMs }.toList()
    return if (lines.isNotEmpty()) lines else listOf(LyricLine(0L, raw.trim()))
}

fun activeLyricIndex(lines: List<LyricLine>, positionMs: Long): Int {
    if (lines.isEmpty()) return -1
    var idx = 0
    for (i in lines.indices) {
        if (lines[i].timeMs <= positionMs) idx = i else break
    }
    return idx
}

/** Filesystem-safe id from an archive entry name. */
fun entryId(entryName: String): String {
    val bytes = entryName.toByteArray(Charsets.UTF_8)
    val digest = MessageDigest.getInstance("MD5").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }.take(16)
}

fun cleanTag(value: String?): String = value
    ?.replace("\u0000", "")
    ?.trim()
    ?.take(200)
    ?: ""

fun semanticVersionParts(tag: String): List<Int> =
    Regex("""\d+""").findAll(tag).map { it.value.toIntOrNull() ?: 0 }.toList()

fun isNewerVersion(candidate: String, installed: String): Boolean {
    val a = semanticVersionParts(candidate)
    val b = semanticVersionParts(installed)
    val size = maxOf(a.size, b.size)
    for (i in 0 until size) {
        val av = a.getOrElse(i) { 0 }
        val bv = b.getOrElse(i) { 0 }
        if (av != bv) return av > bv
    }
    return false
}
