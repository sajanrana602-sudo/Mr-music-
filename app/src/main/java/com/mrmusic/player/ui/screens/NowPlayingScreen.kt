package com.mrmusic.player.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrmusic.player.core.model.LyricLine
import com.mrmusic.player.core.model.Screen
import com.mrmusic.player.core.model.UiState
import com.mrmusic.player.core.util.Fmt
import com.mrmusic.player.core.util.activeLyricIndex
import com.mrmusic.player.core.util.parseLyrics
import com.mrmusic.player.data.health.Slot
import com.mrmusic.player.ui.MainViewModel
import com.mrmusic.player.ui.components.AssetBackdrop
import com.mrmusic.player.ui.components.AssetIcon
import com.mrmusic.player.ui.components.LiveWaveform
import com.mrmusic.player.ui.components.OrbitalDisc
import com.mrmusic.player.ui.components.StatusPill
import com.mrmusic.player.ui.components.TopBar
import com.mrmusic.player.ui.components.TransportPod
import com.mrmusic.player.ui.components.WaveSeekBar
import com.mrmusic.player.ui.theme.Aurora

@Composable
fun NowPlayingScreen(state: UiState, vm: MainViewModel) {
    val track = state.currentTrack ?: state.tracks.firstOrNull()
    val lyrics = remember(track?.lyrics) { parseLyrics(track?.lyrics) }
    val active = activeLyricIndex(lyrics, state.positionMs)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        TopBar("NOW PLAYING", onBack = { vm.setScreen(Screen.HOME) }, actions = {
            AssetIcon(Slot.MORE, Modifier.size(24.dp), Aurora.Muted)
        })
        if (track == null) {
            Spacer(Modifier.height(120.dp))
            Text("Index the ZIP to start playback", color = Aurora.Muted, fontSize = 14.sp)
            return@Column
        }
        StatusPill("STREAMING FROM BUNDLE.ZIP · MP3 AUDIO (${track.sampleRateHz / 1000}kHz)")
        Spacer(Modifier.height(18.dp))
        OrbitalDisc(track, state.isPlaying, state.settings.visualizer, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(18.dp))
        Text(track.displayTitle, color = Aurora.Text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.align(Alignment.CenterHorizontally))
        Text("${track.displayArtist} • ${track.album}", color = Aurora.Muted, fontSize = 13.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(10.dp))
        StatusPill("MP3 AUDIO · ${track.bitrateKbps} KBPS · ${track.sampleRateHz / 1000} kHz · OFFLINE ZIP STREAM",
            Aurora.Purple, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(22.dp))
        WaveSeekBar(state.positionMs, track.durationMs) { vm.seek(it) }
        Row(Modifier.fillMaxWidth()) {
            Text(Fmt.duration(state.positionMs), color = Aurora.Muted, fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            Text(Fmt.duration(track.durationMs), color = Aurora.Muted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(18.dp))
        TransportPod(
            isPlaying = state.isPlaying, shuffle = state.shuffle, repeatMode = state.repeatMode,
            onToggle = { vm.togglePlay() }, onPrev = { vm.previous() }, onNext = { vm.next() },
            onShuffle = { vm.toggleShuffle() }, onRepeat = { vm.cycleRepeat() }
        )
        Spacer(Modifier.height(18.dp))
        AssetBackdrop(Slot.LYRICS, Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("SYNCHRONIZED LYRICS (LIVE)", color = Aurora.Muted, fontSize = 11.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                    LiveWaveform(state.isPlaying, Aurora.Cyan, Modifier.width(48.dp))
                }
                Spacer(Modifier.height(12.dp))
                if (lyrics.isEmpty()) {
                    Text("No embedded lyrics for this track.", color = Aurora.Muted, fontSize = 13.sp)
                } else {
                    val from = (active - 1).coerceAtLeast(0)
                    val to = (active + 2).coerceAtMost(lyrics.lastIndex)
                    for (i in from..to) {
                        Text(
                            lyrics[i].text,
                            color = if (i == active) Aurora.Text else Aurora.Muted.copy(0.65f),
                            fontSize = if (i == active) 15.sp else 13.sp,
                            fontWeight = if (i == active) FontWeight.Bold else FontWeight.Normal
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AssetIcon(Slot.CAST, Modifier.clickable { vm.setScreen(Screen.MATRIX) }.size(24.dp), Aurora.Muted)
            Spacer(Modifier.weight(1f))
            AssetIcon(Slot.QUEUE, Modifier.clickable { vm.setScreen(Screen.QUEUE) }.size(24.dp), Aurora.Muted)
        }
        Spacer(Modifier.height(20.dp))
    }
}
