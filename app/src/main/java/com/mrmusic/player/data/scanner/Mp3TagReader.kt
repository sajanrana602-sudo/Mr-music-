package com.mrmusic.player.data.scanner

import com.mrmusic.player.core.util.cleanTag

data class TagResult(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val year: String = "",
    val cover: ByteArray? = null,
    val durationMs: Long = 0L,
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0
)

/** Minimal, allocation-friendly ID3v2/v1 + MPEG-frame reader for MP3 entries. */
object Mp3TagReader {

    private val BITRATE_V1 = intArrayOf(0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 0)
    private val BITRATE_V2 = intArrayOf(0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, 0)
    private val RATE_V1 = intArrayOf(44100, 48000, 32000)
    private val RATE_V2 = intArrayOf(22050, 24000, 16000)
    private val RATE_V25 = intArrayOf(11025, 12000, 8000)

    fun parse(head: ByteArray, tail: ByteArray?, fileSize: Long): TagResult {
        var title = ""
        var artist = ""
        var album = ""
        var year = ""
        var cover: ByteArray? = null
        var audioStart = 0
        var id3v1Size = 0L

        if (head.size >= 10 && head[0] == 'I'.code.toByte() && head[1] == 'D'.code.toByte() && head[2] == '3'.code.toByte()) {
            val version = head[3].toInt() and 0xff
            val tagSize = syncSafe(head, 6)
            val end = minOf(10 + tagSize, head.size)
            var p = 10
            while (p + 10 <= end) {
                val id = String(head, p, 4, Charsets.ISO_8859_1)
                if (id[0] == '\u0000') break
                val size = if (version == 4) syncSafe(head, p + 6) else beInt(head, p + 6)
                if (size <= 0 || p + 10 + size > end) break
                val start = p + 10
                when (id) {
                    "TIT2" -> title = decodeText(head, start, size)
                    "TPE1" -> artist = decodeText(head, start, size)
                    "TALB" -> album = decodeText(head, start, size)
                    "TYER", "TDRC" -> year = decodeText(head, start, size).take(4)
                    "APIC" -> cover = parseCover(head, start, size)
                }
                p += 10 + size
            }
            audioStart = end
        }

        if (tail != null && tail.size >= 128 && String(tail, 0, 3, Charsets.ISO_8859_1) == "TAG") {
            if (title.isBlank()) title = cleanTag(String(tail, 3, 30, Charsets.ISO_8859_1))
            if (artist.isBlank()) artist = cleanTag(String(tail, 33, 30, Charsets.ISO_8859_1))
            if (album.isBlank()) album = cleanTag(String(tail, 63, 30, Charsets.ISO_8859_1))
            if (year.isBlank()) year = cleanTag(String(tail, 93, 4, Charsets.ISO_8859_1))
            id3v1Size = 128L
        }

        val frame = findFrame(head, audioStart)
        val bitrate = frame?.first ?: 0
        val rate = frame?.second ?: 0
        val audioBytes = (fileSize - id3v1Size - audioStart).coerceAtLeast(0)
        val duration = if (bitrate > 0) audioBytes * 8L / (bitrate * 1000L) * 1000L else 0L

        return TagResult(cleanTag(title), cleanTag(artist), cleanTag(album), cleanTag(year), cover, duration, bitrate, rate)
    }

    private fun syncSafe(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0x7f) shl 21) or
            ((b[off + 1].toInt() and 0x7f) shl 14) or
            ((b[off + 2].toInt() and 0x7f) shl 7) or
            (b[off + 3].toInt() and 0x7f)

    private fun beInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xff) shl 24) or
            ((b[off + 1].toInt() and 0xff) shl 16) or
            ((b[off + 2].toInt() and 0xff) shl 8) or
            (b[off + 3].toInt() and 0xff)

    private fun decodeText(b: ByteArray, start: Int, size: Int): String {
        if (size <= 0 || start >= b.size) return ""
        val encoding = b[start].toInt() and 0xff
        val data = b.copyOfRange(start + 1, minOf(start + size, b.size))
        return when (encoding) {
            0 -> String(data, Charsets.ISO_8859_1).trim('\u0000', ' ')
            1 -> String(data, if (data.size >= 2 && data[0] == 0xff.toByte() && data[1] == 0xfe.toByte()) Charsets.UTF_16LE else Charsets.UTF_16BE)
                .trim('\u0000', ' ')
            2 -> String(data, Charsets.UTF_16BE).trim('\u0000', ' ')
            3 -> String(data, Charsets.UTF_8).trim('\u0000', ' ')
            else -> String(data, Charsets.ISO_8859_1).trim('\u0000', ' ')
        }
    }

    private fun parseCover(b: ByteArray, start: Int, size: Int): ByteArray? {
        if (size < 4 || start >= b.size) return null
        val encoding = b[start].toInt() and 0xff
        var p = start + 1
        while (p < minOf(start + size, b.size) && b[p] != 0.toByte()) p++
        p++ // mime terminator
        if (p >= minOf(start + size, b.size)) return null
        p++ // picture type
        // description terminator (2 bytes for UTF-16)
        if (encoding == 1 || encoding == 2) {
            while (p + 1 < minOf(start + size, b.size) && !(b[p] == 0.toByte() && b[p + 1] == 0.toByte())) p += 2
            p += 2
        } else {
            while (p < minOf(start + size, b.size) && b[p] != 0.toByte()) p++
            p++
        }
        val end = minOf(start + size, b.size)
        return if (p < end) b.copyOfRange(p, end) else null
    }

    private fun findFrame(b: ByteArray, from: Int): Pair<Int, Int>? {
        var p = maxOf(0, from)
        while (p + 3 < b.size) {
            if (b[p] == 0xff.toByte() && (b[p + 1].toInt() and 0xe0) == 0xe0) {
                val version = (b[p + 1].toInt() shr 3) and 0x03
                val layer = (b[p + 1].toInt() shr 1) and 0x03
                val brIndex = (b[p + 2].toInt() shr 4) and 0x0f
                val rateIndex = (b[p + 2].toInt() shr 2) and 0x03
                if (version != 1 && layer == 1 && brIndex in 1..14 && rateIndex != 3) {
                    val bitrate = if (version == 3) BITRATE_V1[brIndex] else BITRATE_V2[brIndex]
                    val rate = when (version) {
                        3 -> RATE_V1[rateIndex]
                        2 -> RATE_V2[rateIndex]
                        0 -> RATE_V25[rateIndex]
                        else -> 0
                    }
                    if (bitrate > 0 && rate > 0) return bitrate to rate
                }
            }
            p++
        }
        return null
    }
}
