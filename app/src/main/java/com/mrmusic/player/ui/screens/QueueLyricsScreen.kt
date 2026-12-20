package com.mrmusic.player.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrmusic.player.core.model.Screen
import com.mrmusic.player.core.model.Track
import com.mrmusic.player.core.model.UiState
import com.mrmusic.player.core.util.Fmt
import com.mrmusic.player.core.util.activeLyricIndex
import com.mrmusic.player.core.util.parseLyrics
import com.mrmusic.player.data.health.Slot
import com.mrmusic.player.ui.MainViewModel
import com.mrmusic.player.ui.components.AlbumThumb
import com.mrmusic.player.ui.components.AssetBackdrop
import com.mrmusic.player.ui.components.AssetIcon
import com.mrmusic.player.ui.components.LiveWaveform
import com.mrmusic.player.ui.components.SectionTitle
import com.mrmusic.player.ui.components.StatusPill
import com.mrmusic.player.ui.components.TopBar
import com.mrmusic.player.ui.theme.Aurora

@Composable
fun QueueLyricsScreen(state: UiState, vm: MainViewModel) {
    val current = state.currentTrack
    val lyrics = remember(current?.lyrics) { parseLyrics(current?.lyrics) }
    val active = activeLyricIndex(lyrics, state.positionMs)
    val queue = state.queue.ifEmpty { state.tracks }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            TopBar("UP NEXT & LYRICS", onBack = { vm.setScreen(Screen.NOW_PLAYING) }, actions = {
                AssetIcon(Slot.MORE, Modifier.size(24.dp), Aurora.Muted)
            })
            StatusPill("CURRENT SESSION: ${state.tracks.size} OFFLINE TRACKS", Aurora.Cyan)
            Spacer(Modifier.height(22.dp))
            SectionTitle("CURRENTLY EXTRACTED")
            Spacer(Modifier.height(10.dp))
            if (current != null) {
                AssetBackdrop(Slot.CARD, Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        AlbumThumb(current, 52.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(current.displayTitle, color = Aurora.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("${current.displayArtist}, ${current.displayAlbum}", color = Aurora.Muted, fontSize = 11.sp)
                            Text(Fmt.duration(current.durationMs), color = Aurora.Muted, fontSize = 11.sp)
                            Spacer(Modifier.height(6.dp))
                            StatusPill("ACTIVE STREAM FROM bundle.zip · MP3 ${current.bitrateKbps}kbps", Aurora.Purple)
                        }
                        LiveWaveform(state.isPlaying, Aurora.Cyan, Modifier.width(38.dp))
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            SectionTitle("SYNCHRONIZED LYRICS (EXPANDED)")
            Spacer(Modifier.height(10.dp))
            AssetBackdrop(Slot.LYRICS, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (lyrics.isEmpty()) {
                        Text("No synchronized lyrics embedded in this ZIP entry.", color = Aurora.Muted, fontSize = 12.sp)
                    } else {
                        lyrics.forEachIndexed { index, line ->
                            val isActive = index == active
                            Text(
                                if (isActive) ">> ${line.text} <<" else line.text,
                                color = if (isActive) Aurora.Text else Aurora.Muted.copy(0.7f),
                                fontSize = if (isActive) 15.sp else 12.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(vertical = 3.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            SectionTitle("UP NEXT IN QUEUE (PRE-INDEXED)")
            Spacer(Modifier.height(8.dp))
        }
        itemsIndexed(queue, key = { _, track -> track.id }) { index, track ->
            QueueRow(
                track = track,
                isCurrent = current?.id == track.id,
                onPlay = { vm.play(track, queue) },
                onDrag = { dy -> if (dy > 12f) vm.moveQueue(index, (index + 1).coerceAtMost(queue.lastIndex)) }
            )
        }
        item {
            Spacer(Modifier.height(72.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                AssetBackdrop(Slot.CONTROL_POD, Modifier.fillMaxWidth(0.86f).height(58.dp)) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically) {
                        AssetIcon(Slot.PREV, Modifier.clickable { vm.previous() }.size(24.dp), Aurora.Text)
                        AssetIcon(if (state.isPlaying) Slot.PAUSE else Slot.PLAY,
                            Modifier.clickable { vm.togglePlay() }.size(34.dp), Aurora.Cyan)
                        AssetIcon(Slot.NEXT, Modifier.clickable { vm.next() }.size(24.dp), Aurora.Text)
                        AssetIcon(Slot.QUEUE, Modifier.clickable { vm.setScreen(Screen.QUEUE) }.size(22.dp), Aurora.Muted)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun QueueRow(track: Track, isCurrent: Boolean, onPlay: () -> Unit, onDrag: (Float) -> Unit) {
    var accumulated = 0f
    Row(
        Modifier.fillMaxWidth().clickable { onPlay() }.padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(26.dp)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        accumulated += dragAmount.y
                        if (kotlin.math.abs(accumulated) > 40f) {
                            onDrag(accumulated)
                            accumulated = 0f
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            AssetIcon(Slot.DRAG, Modifier.size(20.dp), Aurora.Muted)
        }
        Spacer(Modifier.width(8.dp))
        AlbumThumb(track, 42.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(track.displayTitle, color = if (isCurrent) Aurora.Cyan else Aurora.Text,
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text("${track.displayArtist} • ${Fmt.duration(track.durationMs)}", color = Aurora.Muted, fontSize = 10.sp, maxLines = 1)
        }
        Text(track.codec, color = Aurora.Muted, fontSize = 10.sp,
            modifier = Modifier.offset(x = 0.dp))
        Spacer(Modifier.width(8.dp))
    }
}
