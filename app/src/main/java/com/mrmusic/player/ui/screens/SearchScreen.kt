package com.mrmusic.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrmusic.player.core.model.SearchFilter
import com.mrmusic.player.core.model.Track
import com.mrmusic.player.core.model.UiState
import com.mrmusic.player.core.util.Fmt
import com.mrmusic.player.data.health.Slot
import com.mrmusic.player.ui.MainViewModel
import com.mrmusic.player.ui.components.AssetBackdrop
import com.mrmusic.player.ui.components.AssetIcon
import com.mrmusic.player.ui.components.AlbumThumb
import com.mrmusic.player.ui.components.EndlessScroll
import com.mrmusic.player.ui.components.SectionTitle
import com.mrmusic.player.ui.components.StatusPill
import com.mrmusic.player.ui.components.TrackRow
import com.mrmusic.player.ui.components.enterFromBottom
import com.mrmusic.player.ui.theme.Aurora

@Composable
fun SearchScreen(state: UiState, vm: MainViewModel) {
    val query = state.query.trim()
    LaunchedEffect(query) { vm.searchOnline(query) }
    val results = remember(query, state.tracks) {
        if (query.isBlank()) state.tracks else state.tracks.filter { track ->
            listOf(track.title, track.artist, track.album, track.codec, track.tags, track.fileName)
                .any { it.contains(query, ignoreCase = true) }
        }
    }
    val shown = when (state.searchFilter) {
        SearchFilter.ALL, SearchFilter.TRACKS -> results
        SearchFilter.ARTISTS -> results.distinctBy { it.artist.lowercase() }
        SearchFilter.ALBUMS -> results.distinctBy { it.album.lowercase() }
        SearchFilter.FORMAT -> results.filter { it.codec.equals("MP3", true) }
    }
    val artistMatch = remember(query, state.tracks) {
        if (query.isBlank()) null else state.tracks
            .filter { it.artist.contains(query, ignoreCase = true) }
            .groupBy { it.artist }
            .maxByOrNull { it.value.size }
    }

    val listState = rememberLazyListState()

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), state = listState) {
        item {
            Spacer(Modifier.height(18.dp))
            Text("SEARCH EVERYTHING", color = Aurora.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("${state.tracks.size} offline tracks in bundle.zip · online catalog", color = Aurora.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(16.dp))
            SearchField(query, "Search title, artist, album, format…", { vm.setQuery(it) }, {})
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.background(Aurora.Purple.copy(0.2f), RoundedCornerShape(50.dp))
                        .clickable(enabled = !state.aiBusy) { vm.aiNaturalSearch(query) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) { Text(if (state.aiBusy) "AI…" else "Ask AI", color = Aurora.Text, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                Box(
                    Modifier.background(Aurora.Cyan.copy(0.18f), RoundedCornerShape(50.dp))
                        .clickable(enabled = !state.aiBusy) { vm.aiSuggestQuery() }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) { Text("AI Suggest", color = Aurora.Text, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                Box(
                    Modifier.background(Aurora.Pink.copy(0.18f), RoundedCornerShape(50.dp))
                        .clickable(enabled = !state.aiBusy) { vm.aiGeneratePlaylist(query.ifBlank { "my mix" }) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) { Text("AI Playlist", color = Aurora.Text, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
            state.aiMessage?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, color = Aurora.Cyan, fontSize = 10.sp)
            }
            if (state.recentQueries.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    state.recentQueries.forEach { q ->
                        FilterChip(q, query == q) { vm.setQuery(q) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip("All Results", state.searchFilter == SearchFilter.ALL) { vm.setSearchFilter(SearchFilter.ALL) }
                FilterChip("Tracks (${results.size})", state.searchFilter == SearchFilter.TRACKS) { vm.setSearchFilter(SearchFilter.TRACKS) }
                FilterChip("Artists (${state.tracks.distinctBy { it.artist }.size})", state.searchFilter == SearchFilter.ARTISTS) { vm.setSearchFilter(SearchFilter.ARTISTS) }
                FilterChip("Albums (${state.tracks.distinctBy { it.album }.size})", state.searchFilter == SearchFilter.ALBUMS) { vm.setSearchFilter(SearchFilter.ALBUMS) }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip("Format: MP3 (${state.tracks.count { it.codec == "MP3" }})", state.searchFilter == SearchFilter.FORMAT) { vm.setSearchFilter(SearchFilter.FORMAT) }
                FilterChip("Format: M4A (${state.tracks.count { it.codec == "M4A" }})", query.equals("M4A", true)) { vm.setQuery("M4A") }
            }
            Spacer(Modifier.height(20.dp))
            if (artistMatch != null) {
                SectionTitle("TOP SEARCH MATCH")
                Spacer(Modifier.height(8.dp))
                AssetBackdrop(Slot.CARD, Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        AssetBackdrop(Slot.AVATAR, Modifier.size(54.dp)) {}
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(artistMatch.key, color = Aurora.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            StatusPill("OFFLINE ARCHIVE ARTIST", Aurora.Purple)
                            Text("${artistMatch.value.size} Songs Indexed • ${Fmt.duration(artistMatch.value.sumOf { it.durationMs })} total duration",
                                color = Aurora.Muted, fontSize = 10.sp)
                        }
                        AssetIcon(Slot.PLAY, Modifier.clickable { vm.play(artistMatch.value.first(), artistMatch.value) }.size(30.dp), Aurora.Cyan)
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
            SectionTitle("SONGS FOUND IN ZIP")
            Spacer(Modifier.height(6.dp))
        }
        if (shown.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("No tracks match “$query”", color = Aurora.Muted, fontSize = 13.sp)
                }
            }
        }
        itemsIndexed(shown.take(80), key = { _, track -> track.id }) { index, track ->
            TrackRow(
                track,
                modifier = Modifier.enterFromBottom(index).animateItem(),
                showIndex = false,
                isCurrent = state.currentTrack?.id == track.id,
                onPlay = {
                    when (state.searchFilter) {
                        com.mrmusic.player.core.model.SearchFilter.ARTISTS -> vm.play(track, state.tracks.filter { it.artist.equals(track.artist, true) })
                        com.mrmusic.player.core.model.SearchFilter.ALBUMS -> vm.play(track, state.tracks.filter { it.album.equals(track.album, true) })
                        else -> vm.play(track)
                    }
                },
                onMore = { vm.openTrackMenu(track) }
            )
        }
        item {
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle(if (query.isBlank()) "LATEST ONLINE" else "ONLINE RESULTS")
                Spacer(Modifier.width(8.dp))
                if (state.isOnlineSearching) {
                    LinearProgressIndicator(
                        Modifier.width(60.dp).height(3.dp),
                        color = Aurora.Cyan, trackColor = Aurora.Line
                    )
                }
            }
            if (state.onlineError != null && state.onlineResults.isEmpty()) {
                Text(state.onlineError, color = Aurora.Amber, fontSize = 11.sp)
            }
            Spacer(Modifier.height(4.dp))
        }
        itemsIndexed(state.onlineResults, key = { _, track -> "online_" + track.id }) { index, track ->
            OnlineRow(
                track = track,
                modifier = Modifier.enterFromBottom(index % 8).animateItem(),
                onPlay = { vm.playOnline(track) },
                onDownload = { vm.downloadOnline(track) },
                onMore = { vm.openOnlineTrackMenu(track) }
            )
        }
        item {
            if (state.onlineHasMore) {
                Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                    Text(if (state.isLoadingMore) "Loading more…" else "Scroll for more", color = Aurora.Muted, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        item {
            Spacer(Modifier.height(10.dp))
            SectionTitle("BROWSE BY TAGS")
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TagCard("Acoustic Hits", "12", listOf(Aurora.Teal, Aurora.Cyan), Modifier.weight(1f)) { vm.applyQuickFilter("acoustic") }
                TagCard("90s & Classics", "08", listOf(Aurora.Pink, Aurora.Purple), Modifier.weight(1f)) { vm.applyQuickFilter("90s") }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TagCard("Bollywood Mix", "16", listOf(Aurora.Amber, Aurora.Pink), Modifier.weight(1f)) { vm.applyQuickFilter("bollywood") }
                TagCard("Chill / Lo-Fi", "12", listOf(Aurora.Cyan, Aurora.Purple), Modifier.weight(1f)) { vm.applyQuickFilter("lofi") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    EndlessScroll(
        listState = listState,
        enabled = state.onlineHasMore && !state.isLoadingMore,
        onLoadMore = { vm.loadMoreOnline() }
    )
}

@Composable
private fun TagCard(title: String, count: String, colors: List<Color>, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    Box(
        modifier.height(58.dp).background(Brush.linearGradient(colors), RoundedCornerShape(14.dp))
            .clickable { onClick() }.padding(12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color(0xFF0A0B14), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("($count)", color = Color(0xFF0A0B14), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
