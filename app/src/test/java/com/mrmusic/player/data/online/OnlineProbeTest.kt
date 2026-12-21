package com.mrmusic.player.data.online

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Test

/**
 * Live probe (network) for the online providers. Run with:
 * adev ./gradlew testDebugUnitTest --tests "*OnlineProbeTest*"
 * Results are printed and also end up in app/build/test-results/testDebugUnitTest/TEST-*.xml.
 */
class OnlineProbeTest {

    @Test
    fun probeYoutube() {
        val yt = YouTubeProvider(OkHttpClient())
        val search = runBlocking { yt.search("arijit singh", false) }
        println("PROBE yt.search size=${search.tracks.size} hasMore=${search.hasMore}")
        search.tracks.take(3).forEach { println("PROBE yt.search item=${it.title} | ${it.artist} | ${it.durationMs} | ${it.extraUrl}") }

        val latest = runBlocking { yt.latest(false) }
        println("PROBE yt.latest size=${latest.tracks.size} hasMore=${latest.hasMore}")
        latest.tracks.take(5).forEach { println("PROBE yt.latest item=${it.title} | ${it.artist} | ${it.durationMs}") }

        search.tracks.firstOrNull()?.let { track ->
            val stream = runBlocking { yt.resolve(track) }
            println("PROBE yt.resolve mime=${stream?.mime} url=${stream?.url?.take(90)}")
        }

        val more = runBlocking { yt.search("arijit singh", true) }
        println("PROBE yt.more size=${more.tracks.size} hasMore=${more.hasMore} first=${more.tracks.firstOrNull()?.title}")
    }
}
