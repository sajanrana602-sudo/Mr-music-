package com.mrmusic.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrmusic.player.core.model.HomeFilter
import com.mrmusic.player.core.model.Track
import com.mrmusic.player.core.model.UiState
import com.mrmusic.player.core.util.Fmt
import com.mrmusic.player.data.health.Slot
import com.mrmusic.player.ui.MainViewModel
import com.mrmusic.player.ui.components.AssetBackdrop
import com.mrmusic.player.ui.components.AssetIcon
import com.mrmusic.player.ui.components.EndlessScroll
import com.mrmusic.player.ui.components.AlbumThumb
import com.mrmusic.player.ui.components.SectionTitle
import com.mrmusic.player.ui.components.StatusPill
import com.mrmusic.player.ui.components.TrackRow
import com.mrmusic.player.ui.components.enterFromBottom
import com.mrmusic.player.ui.components.pressClick
import com.mrmusic.player.ui.theme.Aurora

@Composable
fun SearchField(query: String, placeholder: String, onQuery: (String) -> Unit, onSearch: () -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        placeholder = { Text(placeholder, color = Aurora.Muted, fontSize = 13.sp) },
        singleLine = true,
        leadingIcon = { AssetIcon(Slot.MUSIC, Modifier.size(18.dp), Aurora.Muted) },
        trailingIcon = {
            if (query.isNotEmpty()) AssetIcon(Slot.CLEAR, Modifier.clickable { onQuery("") }.size(20.dp), Aurora.Muted)
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Aurora.Text, unfocusedTextColor = Aurora.Text,
            focusedBorderColor = Aurora.Purple, unfocusedBorderColor = Aurora.Line,
            cursorColor = Aurora.Cyan, focusedContainerColor = Aurora.Surface.copy(0.5f),
            unfocusedContainerColor = Aurora.Surface.copy(0.5f)
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(54.dp)
    )
}

@Composable
fun FilterChip(text: String, active: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        if (active) Aurora.Purple.copy(0.28f) else Color.White.copy(0.05f), label = "chipBg"
    )
    val borderColor by animateColorAsState(
        if (active) Aurora.Purple.copy(0.7f) else Aurora.Line, label = "chipBorder"
    )
    val textColor by animateColorAsState(if (active) Aurora.Text else Aurora.Muted, label = "chipText")
    Row(
        Modifier
            .background(background, RoundedCornerShape(50.dp))
            .border(1.dp, borderColor, RoundedCornerShape(50.dp))
            .pressClick(scaleDown = 0.94f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(text, color = textColor, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun TagTab(text: String, active: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        if (active) Aurora.Purple.copy(0.35f) else Color.White.copy(0.06f), label = "tagBg"
    )
    val borderColor by animateColorAsState(
        if (active) Aurora.Cyan.copy(0.8f) else Aurora.Line, label = "tagBorder"
    )
    val textColor by animateColorAsState(if (active) Aurora.Text else Aurora.Muted, label = "tagText")
    Box(
        Modifier
            .size(width = 78.dp, height = 56.dp)
            .background(background, RoundedCornerShape(14.dp))
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .pressClick(scaleDown = 0.95f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = textColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, lineHeight = 14.sp)
    }
}

@Composable
fun BigFilterChip(text: String, active: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        if (active) Aurora.Purple.copy(0.28f) else Color.White.copy(0.05f), label = "chipBg"
    )
    val borderColor by animateColorAsState(
        if (active) Aurora.Purple.copy(0.7f) else Aurora.Line, label = "chipBorder"
    )
    val textColor by animateColorAsState(if (active) Aurora.Text else Aurora.Muted, label = "chipText")
    Row(
        Modifier
            .background(background, RoundedCornerShape(50.dp))
            .border(1.dp, borderColor, RoundedCornerShape(50.dp))
            .pressClick(scaleDown = 0.94f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(text, color = textColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun HomeScreen(state: UiState, vm: MainViewModel) {
    val tracks = state.tracks
    // Quick filters (Trend, 90s, BolloMix, …) set a query; the offline list follows it too.
    val base = if (state.query.isBlank()) tracks else tracks.filter { trackMatchesQuery(it, state.query.trim()) }
    val filtered = when (state.homeFilter) {
        HomeFilter.ALL -> base
        HomeFilter.ARTISTS -> base.distinctBy { it.artist }
        HomeFilter.ALBUMS -> base.distinctBy { it.album }
        HomeFilter.GENRE -> base.filter { it.codec == "MP3" }
        HomeFilter.LIKED -> base.filter { it.id in state.likedIds }
        HomeFilter.DOWNLOADED -> base.filter { it.source == "DOWNLOAD" || it.source == "LOCAL" || !it.localUri.isNullOrBlank() && it.source != "ONLINE" }
    }
    val size = state.archive.totalBytes.takeIf { it > 0 } ?: 51L * 1024 * 1024
    val listState = rememberLazyListState()

    // Recently played (history)
    val recentTracks = state.tracks.filter { state.recentIds.contains(it.id) }.take(12)
    // Because you played X: same artist or album as the current track
    val becauseMatches = if (state.currentTrack != null) {
        val cur = state.currentTrack
        state.tracks.filter { it.artist == cur.artist || it.album == cur.album }.take(8)
    } else emptyList()
    // With you: top tracks of the most recently played track's artist
    val withYouTracks = if (state.recentIds.isNotEmpty()) {
        val topTrack = state.tracks.firstOrNull { it.id == state.recentIds.first() }
        if (topTrack != null) state.tracks.filter { it.artist == topTrack.artist }.take(8) else emptyList()
    } else emptyList()
    val downloadedTracks = state.tracks.filter { it.source == "DOWNLOAD" || (it.source != "ONLINE" && !it.localUri.isNullOrBlank()) }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        state = listState,
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            SectionTitle("BROWSE BY TAGS")
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val tags = listOf(
                    "All Songs" to "",
                    "Trending" to "trending hindi songs",
                    "Latest" to "latest hindi songs",
                    "Top Hits" to "top hits hindi",
                    "Romantic" to "romantic songs",
                    "Party" to "party songs",
                    "Lo-Fi" to "lofi songs",
                    "90s Hits" to "90s bollywood songs",
                    "Bhakti" to "bhakti songs",
                    "Punjabi" to "punjabi hits",
                    "Hip Hop" to "hip hop hindi",
                    "Sad" to "sad songs",
                    "Workout" to "workout songs",
                    "Arijit Singh" to "arijit singh songs",
                    "Old Songs" to "old hindi songs",
                    "New Songs" to "new hindi songs 2026",
                    "English" to "english hits songs",
                    "Pop" to "pop songs",
                    "Chill" to "chill songs",
                    "Devotional" to "devotional songs"
                )
                tags.forEach { (label, q) ->
                    val active = if (q.isBlank()) state.query.isBlank() else state.query.equals(q, ignoreCase = true)
                    TagTab(label, active) { vm.openTag(q, label) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("MR MUSIC // OFFLINE MUSIC", color = Aurora.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            StatusPill("LOCAL ZIP ACTIVE · ${Fmt.bytes(size)}")
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Welcome back,", color = Aurora.Muted, fontSize = 14.sp)
                    Text(state.settings.profileName, color = Aurora.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                AssetBackdrop(Slot.AVATAR, Modifier.size(46.dp)) {}
            }
            Spacer(Modifier.height(18.dp))
            SearchField(
                query = "",
                placeholder = "Search ${tracks.size} tracks inside bundle.zip…",
                onQuery = { if (it.isNotBlank()) { vm.setQuery(it); vm.setScreen(com.mrmusic.player.core.model.Screen.SEARCH) } },
                onSearch = {}
            )
            Spacer(Modifier.height(6.dp))

            AssetBackdrop(Slot.CARD, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("OFFLINE ZIP ARCHIVE", color = Aurora.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AssetBackdrop(Slot.ZIP_BADGE, Modifier.size(44.dp)) {}
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("bundle.zip • ${Fmt.bytes(size)}", color = Aurora.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("${tracks.size} Tracks Indexed · Ready Offline", color = Aurora.Muted, fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Audio format: MP3 (96%) · LRU Cache: ${Fmt.bytes(state.archive.cacheBytes)} · Memory stream active",
                        color = Aurora.Muted, fontSize = 10.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { if (state.isIndexing) state.indexProgress else 1f },
                        Modifier.fillMaxWidth().height(5.dp),
                        color = Aurora.Cyan, trackColor = Aurora.Line
                    )
                    Spacer(Modifier.height(12.dp))
                    AssetBackdrop(Slot.PRIMARY_BUTTON, Modifier.fillMaxWidth().height(46.dp).clickable { vm.reindex() }) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                if (state.isIndexing) state.indexMessage.uppercase() else "SCAN ZIP AGAIN // RE-INDEX",
                                color = Aurora.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            SectionTitle("QUICK ACCESS")
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                QuickCard("Your Daily Mix", "${tracks.size} Offline Tracks", tracks.firstOrNull()) { vm.playRandom() }
                Spacer(Modifier.width(10.dp))
                QuickCard("Recently Cached", "${state.archive.cachedTrackCount} Cached", tracks.getOrNull(1)) { vm.playRecentlyCached() }
                Spacer(Modifier.width(10.dp))
                QuickCard("Top Played", "Most played", null) { vm.playTopPlayed() }
                Spacer(Modifier.width(10.dp))
                QuickCard("AI DJ Mix", if (state.aiBusy) "Thinking…" else "Gemini powered", null) { vm.aiDjMix() }
            }
            state.aiMessage?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = Aurora.Cyan, fontSize = 10.sp)
            }
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip("All Tracks", state.homeFilter == HomeFilter.ALL) { vm.setHomeFilter(HomeFilter.ALL) }
                FilterChip("Artists", state.homeFilter == HomeFilter.ARTISTS) { vm.setHomeFilter(HomeFilter.ARTISTS) }
                FilterChip("Albums", state.homeFilter == HomeFilter.ALBUMS) { vm.setHomeFilter(HomeFilter.ALBUMS) }
                FilterChip("MP3", state.homeFilter == HomeFilter.GENRE) { vm.setHomeFilter(HomeFilter.GENRE) }
                FilterChip("Liked", state.homeFilter == HomeFilter.LIKED) { vm.setHomeFilter(HomeFilter.LIKED) }
                FilterChip("Downloads", state.homeFilter == HomeFilter.DOWNLOADED) { vm.setHomeFilter(HomeFilter.DOWNLOADED) }
            }
            Spacer(Modifier.height(20.dp))
            SectionTitle("OFFLINE TRACK MATRIX")
            Spacer(Modifier.height(6.dp))
        }
        itemsIndexed(filtered, key = { _, track -> track.id }) { index, track ->
            TrackRow(track, modifier = Modifier.enterFromBottom(index).animateItem(), isCurrent = state.currentTrack?.id == track.id, onPlay = { vm.play(track) }, onMore = { vm.openTrackMenu(track) })
        }
        if (state.playlists.isNotEmpty()) {
            item {
                Spacer(Modifier.height(16.dp))
                SectionTitle("PLAYLISTS (${state.playlists.size})")
                Spacer(Modifier.height(6.dp))
            }
            itemsIndexed(state.playlists, key = { _, pl -> pl.id }) { index, pl ->
                Row(Modifier.fillMaxWidth().clickable { vm.openPlaylistDetail(pl.id) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(pl.name, color = Aurora.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.weight(1f))
                    Text("${pl.trackIds.size} tracks", color = Aurora.Muted, fontSize = 11.sp)
                }
            }
        }
        item {
            Spacer(Modifier.height(16.dp))
            AssetBackdrop(Slot.PRIMARY_BUTTON, Modifier.fillMaxWidth().height(40.dp).clickable {
                val ids = filtered.map { it.id }
                vm.createPlaylist("Playlist ${state.playlists.size + 1}", ids)
            }) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("NEW PLAYLIST", color = Aurora.Text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (downloadedTracks.isNotEmpty()) {
            item {
                Spacer(Modifier.height(16.dp))
                SectionTitle("DOWNLOADED / SAVED OFFLINE")
                Spacer(Modifier.height(6.dp))
            }
            itemsIndexed(downloadedTracks.take(20), key = { _, track -> "dl_" + track.id }) { index, track ->
                TrackRow(track, modifier = Modifier.enterFromBottom(index).animateItem(), isCurrent = state.currentTrack?.id == track.id, onPlay = { vm.play(track) }, onMore = { vm.openTrackMenu(track) })
            }
        }
        if (state.watchLaterTracks.isNotEmpty()) {
            item {
                Spacer(Modifier.height(16.dp))
                SectionTitle("WATCH LATER")
                Spacer(Modifier.height(6.dp))
            }
            itemsIndexed(state.watchLaterTracks, key = { _, track -> "watch_" + track.id }) { index, track ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).clickable { vm.playOnline(track) }) {
                        Text(track.displayTitle, color = Aurora.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(track.displayArtist, color = Aurora.Muted, fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                    Text("Play", color = Aurora.Cyan, fontSize = 11.sp, modifier = Modifier.clickable { vm.playOnline(track) }.padding(horizontal = 8.dp, vertical = 6.dp))
                    Text("Remove", color = Aurora.Amber, fontSize = 11.sp, modifier = Modifier.clickable { vm.removeWatchLater(track.id) }.padding(horizontal = 8.dp, vertical = 6.dp))
                }
            }
        }
        if (state.recentIds.isNotEmpty()) {
            item {
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("RECENTLY PLAYED")
                    Spacer(Modifier.weight(1f))
                    Text("CLEAR", color = Aurora.Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { vm.clearRecent() })
                }
                Spacer(Modifier.height(6.dp))
            }
            itemsIndexed(recentTracks, key = { _, track -> "recent_" + track.id }) { index, track ->
                TrackRow(track, modifier = Modifier.enterFromBottom(index).animateItem(), isCurrent = state.currentTrack?.id == track.id, onPlay = { vm.play(track) }, onMore = { vm.openTrackMenu(track) })
            }
        }
        if (becauseMatches.isNotEmpty()) {
            item {
                Spacer(Modifier.height(16.dp))
                SectionTitle("BECAUSE YOU PLAYED ${state.currentTrack?.displayTitle ?: ""}")
                Spacer(Modifier.height(6.dp))
            }
            itemsIndexed(becauseMatches, key = { _, track -> "because_" + track.id }) { index, track ->
                TrackRow(track, modifier = Modifier.enterFromBottom(index).animateItem(), isCurrent = state.currentTrack?.id == track.id, onPlay = { vm.play(track) }, onMore = { vm.openTrackMenu(track) })
            }
        }
        if (withYouTracks.isNotEmpty()) {
            item {
                Spacer(Modifier.height(16.dp))
                SectionTitle("WITH YOU")
                Spacer(Modifier.height(6.dp))
            }
            itemsIndexed(withYouTracks, key = { _, track -> "withyou_" + track.id }) { index, track ->
                TrackRow(track, modifier = Modifier.enterFromBottom(index).animateItem(), isCurrent = state.currentTrack?.id == track.id, onPlay = { vm.play(track) }, onMore = { vm.openTrackMenu(track) })
            }
        }
        item {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("LATEST ONLINE")
                if (state.isOnlineSearching) {
                    Spacer(Modifier.width(8.dp))
                    Text("loading…", color = Aurora.Muted, fontSize = 10.sp)
                }
                Spacer(Modifier.weight(1f))
                Text("REFRESH", color = Aurora.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { vm.loadLatestOnline() })
            }
            if (state.onlineError != null && state.onlineResults.isEmpty()) {
                Text(state.onlineError, color = Aurora.Amber, fontSize = 11.sp)
                Spacer(Modifier.height(4.dp))
                Text("Tap REFRESH to retry", color = Aurora.Muted, fontSize = 10.sp)
            }
            Spacer(Modifier.height(4.dp))
        }
        itemsIndexed(state.onlineResults, key = { _, track -> "home_online_" + track.id }) { index, track ->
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
                Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    Text(if (state.isLoadingMore) "Loading more…" else "Scroll for more", color = Aurora.Muted, fontSize = 11.sp)
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
    EndlessScroll(
        listState = listState,
        enabled = state.onlineHasMore && !state.isLoadingMore,
        onLoadMore = { vm.loadMoreOnline() }
    )
}

@Composable
private fun QuickCard(title: String, subtitle: String, track: Track?, onClick: () -> Unit = {}) {
    AssetBackdrop(Slot.CARD, Modifier.size(width = 168.dp, height = 104.dp).clickable { onClick() }) {
        Column(Modifier.padding(12.dp)) {
            if (track != null) AlbumThumb(track, 34.dp) else AssetIcon(Slot.MUSIC, Modifier.size(30.dp), Aurora.Purple)
            Spacer(Modifier.weight(1f))
            Text(title, color = Aurora.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Aurora.Muted, fontSize = 10.sp)
        }
    }
}

private fun trackMatchesQuery(track: Track, query: String): Boolean {
    return listOf(track.title, track.artist, track.album, track.codec, track.tags, track.fileName)
        .any { it.contains(query, ignoreCase = true) }
}
