package com.mrmusic.player.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UtilsTest {
    @Test
    fun formatsDuration() {
        assertEquals("03:14", Fmt.duration(194_000L))
        assertEquals("00:00", Fmt.duration(0L))
        assertEquals("1:02:03", Fmt.duration(3_723_000L))
    }

    @Test
    fun comparesVersionsSemantically() {
        assertTrue(isNewerVersion("v1.2.0", "1.0"))
        assertTrue(isNewerVersion("1.0.1", "1.0"))
        assertFalse(isNewerVersion("1.0", "v1.2.0"))
        assertFalse(isNewerVersion("1.0.0", "1.0.0"))
    }

    @Test
    fun parsesLrcAndFindsActiveLine() {
        val lines = parseLyrics("[00:12.50]Hello\n[00:15.00]World")
        assertEquals(2, lines.size)
        assertEquals(12_500L, lines[0].timeMs)
        assertEquals("World", lines[1].text)
        assertEquals(0, activeLyricIndex(lines, 13_000L))
        assertEquals(1, activeLyricIndex(lines, 16_000L))
    }

    @Test
    fun fallsBackToPlainLyrics() {
        val lines = parseLyrics("Just plain text")
        assertEquals(1, lines.size)
        assertEquals("Just plain text", lines[0].text)
    }
}
