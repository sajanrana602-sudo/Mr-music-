package com.mrmusic.player.data.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Mp3TagReaderTest {

    @Test
    fun readsId3v2FramesAndMpegDuration() {
        val frames = listOf(
            frame("TIT2", byteArrayOf(3, 'S'.code.toByte(), 'o'.code.toByte(), 'n'.code.toByte(), 'g'.code.toByte())),
            frame("TPE1", byteArrayOf(3, 'A'.code.toByte(), 'r'.code.toByte(), 't'.code.toByte())),
            frame("TALB", byteArrayOf(3, 'A'.code.toByte(), 'l'.code.toByte(), 'b'.code.toByte())),
            frame("TYER", byteArrayOf(3, '2'.code.toByte(), '0'.code.toByte(), '2'.code.toByte(), '4'.code.toByte()))
        )
        val tagSize = frames.sumOf { it.size }
        val header = byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0,
            syncSafeByte(tagSize, 0), syncSafeByte(tagSize, 1), syncSafeByte(tagSize, 2), syncSafeByte(tagSize, 3))
        val audio = byteArrayOf(0xff.toByte(), 0xfb.toByte(), 0x90.toByte(), 0x00.toByte()) + ByteArray(200)
        val file = header + frames.fold(ByteArray(0)) { acc, f -> acc + f } + audio

        val result = Mp3TagReader.parse(file, null, 1_000_000L)
        assertEquals("Song", result.title)
        assertEquals("Art", result.artist)
        assertEquals("Alb", result.album)
        assertEquals("2024", result.year)
        assertEquals(128, result.bitrateKbps)
        assertEquals(44_100, result.sampleRateHz)
        assertTrue(result.durationMs > 0L)
    }

    private fun frame(id: String, data: ByteArray): ByteArray {
        val bytes = id.toByteArray(Charsets.ISO_8859_1)
        val size = data.size
        return bytes + byteArrayOf(
            0, 0,
            ((size shr 24) and 0xff).toByte(), ((size shr 16) and 0xff).toByte(),
            ((size shr 8) and 0xff).toByte(), (size and 0xff).toByte()
        ) + data
    }

    private fun syncSafeByte(value: Int, index: Int): Byte = when (index) {
        0 -> ((value shr 21) and 0x7f).toByte()
        1 -> ((value shr 14) and 0x7f).toByte()
        2 -> ((value shr 7) and 0x7f).toByte()
        else -> (value and 0x7f).toByte()
    }
}
