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
import com.mrmusic.player.ui.components.LiveLyricsPreview
import com.mrmusic.player.ui.components.LiveSeekBar
import com.mrmusic.player.ui.theme.Aurora

@Composable
fun NowPlayingScreen(state: UiState, vm: MainViewModel) {
    val track = state.currentTrack ?: state.tracks.firstOrNull()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        TopBar("NOW PLAYING", onBack = { vm.setScreen(Screen.HOME) }, actions = {
            AssetIcon(Slot.MORE, Modifier.size(24.dp), Aurora.Muted)
        })
        if (track == null) {
            Spacer(Modifier.height(120.dp))
            Text("Index the ZIP to start playback", color = Aurora.Muted, fontSize = 14.sp)
            return@Column
        }
        val sourceLabel = when (track.source) {
            "ONLINE" -> "STREAMING ONLINE"
            "DOWNLOAD" -> "SAVED OFFLINE"
            "LOCAL" -> "LOCAL DEVICE"
            else -> "STREAMING FROM BUNDLE.ZIP"
        }
        StatusPill("$sourceLabel · ${track.codec} AUDIO")
        Spacer(Modifier.height(18.dp))
        OrbitalDisc(track, state.isPlaying, state.settings.visualizer, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(18.dp))
        Text(track.displayTitle, color = Aurora.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterHorizontally))
        Text("${track.displayArtist} • ${track.album}", color = Aurora.Muted, fontSize = 13.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally).clickable { vm.setQuery(track.displayArtist); vm.searchOnline(track.displayArtist); vm.setScreen(Screen.SEARCH) })
        Spacer(Modifier.height(10.dp))
        StatusPill("${track.codec} · ${track.bitrateKbps} KBPS · ${track.sampleRateHz / 1000} kHz · ${track.source}",
            Aurora.Purple, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(22.dp))
        LiveSeekBar(vm, track.durationMs)
        if (state.settings.visualizer) {
            val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            val isNight = hour >= 22 || hour < 6
            Spacer(Modifier.height(14.dp))
            Text("NOW PLAYING AMBIENT", color = Aurora.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(6.dp))
            LiveWaveform(active = state.isPlaying, color = if (isNight) Aurora.Muted else Aurora.Cyan, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(18.dp))
        TransportPod(
            isPlaying = state.isPlaying, shuffle = state.shuffle, repeatMode = state.repeatMode,
            onToggle = { vm.togglePlay() }, onPrev = { vm.previous() }, onNext = { vm.next() },
            onShuffle = { vm.toggleShuffle() }, onRepeat = { vm.cycleRepeat() }
        )
        Spacer(Modifier.height(18.dp))
        if (state.settings.lyricsEnabled) {
            AssetBackdrop(Slot.LYRICS, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    LiveLyricsPreview(vm, track, state.isPlaying && state.settings.visualizer)
                }
            }
            Spacer(Modifier.height(18.dp))
        }
        state.artistInfo?.let { info ->
            AssetBackdrop(Slot.CARD, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "ABOUT ${info.name.uppercase()}", color = Aurora.Muted, fontSize = 11.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    if (info.bio.isNotBlank()) Text(info.bio.take(320), color = Aurora.Text, fontSize = 12.sp)
                    if (info.similar.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Similar: ${info.similar.take(4).joinToString(", ")}", color = Aurora.Purple, fontSize = 11.sp)
                    }
                    if (info.listeners.isNotBlank()) {
                        Text("${info.listeners} listeners · Last.fm", color = Aurora.Muted, fontSize = 10.sp)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AssetIcon(Slot.LIKE, Modifier.clickable { vm.toggleLikeCurrent() }.size(24.dp),
                if (state.likedIds.contains(track.id)) Aurora.Pink else Aurora.Muted)
            Spacer(Modifier.width(18.dp))
            if (track.source == "ONLINE") {
                AssetIcon(Slot.ADD, Modifier.clickable { vm.downloadCurrent() }.size(24.dp), Aurora.Cyan)
            } else {
                Text("Saved", color = Aurora.Muted, fontSize = 11.sp)
            }
            Spacer(Modifier.weight(1f))
            Text("${state.playbackSpeed}x", color = Aurora.Cyan, fontSize = 12.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { vm.cyclePlaybackSpeed() })
            Spacer(Modifier.width(16.dp))
            Text(state.sleepTimerMinutesLeft?.let { "${it}m" } ?: "Timer", color = if (state.sleepTimerMinutesLeft != null) Aurora.Amber else Aurora.Muted,
                fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { vm.cycleSleepTimer() })
            Spacer(Modifier.width(16.dp))
            Text("Share", color = Aurora.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { vm.shareCurrentTrack() })
            Spacer(Modifier.width(16.dp))
            AssetIcon(Slot.QUEUE, Modifier.clickable { vm.setScreen(Screen.QUEUE) }.size(24.dp), Aurora.Muted)
        }
        Spacer(Modifier.height(20.dp))
    }
}
