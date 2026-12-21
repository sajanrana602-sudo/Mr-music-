package com.mrmusic.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mrmusic.player.core.model.OnlineTrack
import com.mrmusic.player.core.model.UiState
import com.mrmusic.player.core.util.Fmt
import com.mrmusic.player.data.health.Slot
import com.mrmusic.player.ui.MainViewModel
import com.mrmusic.player.ui.components.AssetIcon
import com.mrmusic.player.ui.components.SectionTitle
import com.mrmusic.player.ui.components.enterFromBottom
import com.mrmusic.player.ui.theme.Aurora

@Composable
fun ModeChips(online: Boolean, onZip: () -> Unit, onOnline: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip("IN ZIP", !online, onZip)
        FilterChip("ONLINE", online, onOnline)
    }
}

@Composable
fun OnlineSearchScreen(state: UiState, vm: MainViewModel) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            Spacer(Modifier.height(18.dp))
            Text("SEARCH ONLINE", color = Aurora.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("JioSaavn + YouTube Music · stream or save offline", color = Aurora.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            ModeChips(true, { vm.setOnlineMode(false) }, {})
            Spacer(Modifier.height(12.dp))
            SearchField(state.onlineQuery, "Search any song, artist or album…", { vm.searchOnline(it) }, {})
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip("All sources", state.onlineSource == "BOTH") { vm.setOnlineSource("BOTH") }
                FilterChip("JioSaavn", state.onlineSource == "JIOSAAVN") { vm.setOnlineSource("JIOSAAVN") }
                FilterChip("YouTube", state.onlineSource == "YOUTUBE") { vm.setOnlineSource("YOUTUBE") }
            }
            Spacer(Modifier.height(12.dp))
            if (state.isOnlineSearching) {
                LinearProgressIndicator(
                    Modifier.fillMaxWidth().height(3.dp),
                    color = Aurora.Cyan, trackColor = Aurora.Line
                )
                Spacer(Modifier.height(6.dp))
                Text("Searching providers…", color = Aurora.Muted, fontSize = 11.sp)
            }
            if (state.isResolving) {
                Text("Resolving stream…", color = Aurora.Cyan, fontSize = 11.sp)
            }
            state.onlineError?.let { Text(it, color = Aurora.Amber, fontSize = 11.sp) }
            Spacer(Modifier.height(16.dp))
            SectionTitle("RESULTS (${state.onlineResults.size})")
            Spacer(Modifier.height(4.dp))
        }
        itemsIndexed(state.onlineResults, key = { _, track -> track.id }) { index, track ->
            OnlineRow(
                track = track,
                modifier = Modifier.enterFromBottom(index).animateItem(),
                onPlay = { vm.playOnline(track) },
                onDownload = { vm.downloadOnline(track) },
                onMore = { vm.openOnlineTrackMenu(track) }
            )
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun OnlineRow(track: OnlineTrack, modifier: Modifier = Modifier, onPlay: () -> Unit, onDownload: () -> Unit, onMore: () -> Unit = {}) {
    val accent = when (track.source) {
        "YOUTUBE" -> Aurora.Pink
        "JIOSAAVN" -> Aurora.Teal
        else -> Aurora.Cyan
    }
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(9.dp)).background(Aurora.Surface)) {
            if (!track.artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = track.artworkUrl, contentDescription = null,
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                )
            } else {
                AssetIcon(Slot.MUSIC, Modifier.size(22.dp).align(Alignment.Center), Aurora.Muted)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.displayTitle, color = Aurora.Text, fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                "${track.displayArtist} • ${track.album}", color = Aurora.Muted, fontSize = 11.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    track.source, color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(accent.copy(0.12f), RoundedCornerShape(50.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(Fmt.duration(track.durationMs), color = Aurora.Muted, fontSize = 10.sp)
            }
        }
        AssetIcon(Slot.MORE, Modifier.size(22.dp).clickable { onMore() }, Aurora.Muted)
        AssetIcon(Slot.ADD, Modifier.size(22.dp).clickable { onDownload() }, Aurora.Muted)
        Spacer(Modifier.width(12.dp))
        AssetIcon(Slot.PLAY, Modifier.size(26.dp).clickable { onPlay() }, Aurora.Cyan)
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Aurora.Line.copy(0.35f)))
}
