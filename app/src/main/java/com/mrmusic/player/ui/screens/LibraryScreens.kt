package com.mrmusic.player.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrmusic.player.core.model.Screen
import com.mrmusic.player.core.model.UiState
import com.mrmusic.player.ui.MainViewModel
import com.mrmusic.player.ui.components.SectionTitle
import com.mrmusic.player.ui.components.TopBar
import com.mrmusic.player.ui.components.TrackRow
import com.mrmusic.player.ui.components.enterFromBottom
import com.mrmusic.player.ui.theme.Aurora

@Composable
fun DownloadsScreen(state: UiState, vm: MainViewModel) {
    val downloads = state.tracks.filter { it.source == "DOWNLOAD" }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            TopBar("DOWNLOADS", onBack = { vm.setScreen(Screen.HOME) })
            Spacer(Modifier.height(8.dp))
            Text("${downloads.size} saved offline songs", color = Aurora.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
        }
        itemsIndexed(downloads, key = { _, t -> t.id }) { index, track ->
            TrackRow(track, modifier = Modifier.enterFromBottom(index).animateItem(), isCurrent = state.currentTrack?.id == track.id, onPlay = { vm.play(track, downloads) }, onMore = { vm.openTrackMenu(track) })
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun PlaylistsScreen(state: UiState, vm: MainViewModel) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            TopBar("PLAYLISTS", onBack = { vm.setScreen(Screen.HOME) })
            Spacer(Modifier.height(8.dp))
            Text("${state.playlists.size} playlists", color = Aurora.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
        }
        itemsIndexed(state.playlists, key = { _, p -> p.id }) { _, pl ->
            Row(
                Modifier.fillMaxWidth().clickable { vm.openPlaylistDetail(pl.id) }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(pl.name, color = Aurora.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text("${pl.trackIds.size} tracks", color = Aurora.Muted, fontSize = 11.sp)
                }
                Text("Open", color = Aurora.Cyan, fontSize = 12.sp)
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
