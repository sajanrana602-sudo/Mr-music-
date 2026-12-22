package com.mrmusic.player.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrmusic.player.core.model.UiState
import com.mrmusic.player.core.util.Fmt
import com.mrmusic.player.data.health.Slot
import com.mrmusic.player.ui.MainViewModel
import com.mrmusic.player.ui.theme.Aurora

@Composable
fun PlacementDialog(state: UiState, vm: MainViewModel) {
    val health = state.health
    AlertDialog(
        onDismissRequest = { },
        title = { Text("Verify assets before UI", color = Aurora.Text) },
        text = {
            Column {
                Text(
                    "Confirm your app assets are set up correctly.",
                    color = Aurora.Muted, fontSize = 13.sp
                )
                Spacer(Modifier.height(12.dp))
                Text(health?.summary ?: "Checking assets…", color = Aurora.Cyan, fontSize = 12.sp)
                if (health?.missingSlots?.isNotEmpty() == true) {
                    Spacer(Modifier.height(8.dp))
                    Text("Unresolved slots: ${health.missingSlots.joinToString(", ")}", color = Aurora.Amber, fontSize = 11.sp)
                }
                Spacer(Modifier.height(8.dp))
                Text("Missing files never crash the app — Compose fallbacks are used.", color = Aurora.Muted, fontSize = 11.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.placementYes() }) { Text("Yes, Both Placed (Continue)") }
        },
        dismissButton = {
            Column {
                TextButton(onClick = { vm.placementCheck() }) { Text("Check Paths / Missing Files") }
                TextButton(onClick = { vm.placementSkip() }) { Text("Skip for Now (Use Fallbacks)") }
            }
        },
        containerColor = Aurora.Surface
    )
}

@Composable
fun UpdateDialog(state: UiState, vm: MainViewModel) {
    val update = state.update
    if (!update.available) return
    AlertDialog(
        onDismissRequest = { vm.snoozeUpdate() },
        title = { Text("Update available: ${update.tagName}", color = Aurora.Text) },
        text = {
            Column {
                Text(update.title.ifBlank { "New Mr Music release" }, color = Aurora.Text, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Text(update.body.take(600).ifBlank { "No release notes published." }, color = Aurora.Muted, fontSize = 12.sp)
                if (update.checksum.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text("SHA-256: ${update.checksum.take(16)}…", color = Aurora.Teal, fontSize = 10.sp)
                }
                Spacer(Modifier.height(8.dp))
                Text("The APK must be signed with the same keystore as the installed app.", color = Aurora.Amber, fontSize = 10.sp)
                if (state.updateDownloading) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { state.updateProgress },
                        modifier = Modifier.fillMaxWidth().height(5.dp),
                        color = Aurora.Cyan, trackColor = Aurora.Line
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.downloadUpdate() }, enabled = !state.updateDownloading) {
                Text(if (state.updateDownloading) "Downloading…" else "Update Now")
            }
        },
        dismissButton = { TextButton(onClick = { vm.snoozeUpdate() }) { Text("Update Later") } },
        containerColor = Aurora.Surface
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackMenuSheet(state: UiState, vm: MainViewModel) {
    val track = state.trackMenu ?: return
    ModalBottomSheet(
        onDismissRequest = { vm.closeTrackMenu() },
        containerColor = Aurora.Surface,
        contentColor = Aurora.Text
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AlbumThumb(track, 54.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        track.displayTitle, color = Aurora.Text, fontSize = 15.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${track.displayArtist} • ${track.displayAlbum}", color = Aurora.Muted,
                        fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            MenuAction(Slot.PLAY, "Play now") { vm.play(track); vm.closeTrackMenu() }
            MenuAction(Slot.NEXT, "Play next") { vm.playNext(track); vm.closeTrackMenu() }
            MenuAction(Slot.QUEUE, "Add to queue") { vm.addToQueue(track); vm.closeTrackMenu() }
            MenuAction(Slot.QUEUE, "Add to playlist") { vm.openPlaylistPicker(track); vm.closeTrackMenu() }
            MenuAction(Slot.LIKE, "Like / Unlike") { vm.toggleLike(track.id); vm.closeTrackMenu() }
            MenuAction(Slot.MORE, "Share song") { vm.shareTrack(track); vm.closeTrackMenu() }
            MenuAction(Slot.MUSIC, "More from artist") { vm.openArtistDetail(track.displayArtist); vm.closeTrackMenu() }
            if (track.source == "DOWNLOAD") {
                MenuAction(Slot.CLEAR, "Delete download") { vm.deleteDownload(track); vm.closeTrackMenu() }
            }
            Spacer(Modifier.height(12.dp))
            Text("DETAILS", color = Aurora.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(
                "${track.codec} · ${Fmt.duration(track.durationMs)} · ${Fmt.bytes(track.sizeBytes)} · ${track.displayYear}",
                color = Aurora.Muted, fontSize = 11.sp
            )
            Text(track.entryName, color = Aurora.Muted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnlineTrackMenuSheet(state: UiState, vm: MainViewModel) {
    val track = state.onlineTrackMenu ?: return
    ModalBottomSheet(
        onDismissRequest = { vm.closeOnlineTrackMenu() },
        containerColor = Aurora.Surface,
        contentColor = Aurora.Text
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
            Text(
                track.displayTitle, color = Aurora.Text, fontSize = 15.sp,
                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                "${track.source} • ${track.artist} • ${Fmt.duration(track.durationMs)}",
                color = Aurora.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(14.dp))
            MenuAction(Slot.PLAY, "Play now") { vm.playOnline(track); vm.closeOnlineTrackMenu() }
            MenuAction(Slot.NEXT, "Play next") { vm.playOnlineNext(track); vm.closeOnlineTrackMenu() }
            MenuAction(Slot.QUEUE, "Add to queue") { vm.addOnlineToQueue(track); vm.closeOnlineTrackMenu() }
            MenuAction(Slot.ADD, "Save / download") { vm.downloadOnline(track); vm.closeOnlineTrackMenu() }
            MenuAction(Slot.QUEUE, "Save & add to playlist") { vm.downloadOnline(track, addToPlaylist = true); vm.closeOnlineTrackMenu() }
            MenuAction(Slot.LIKE, "Like / Unlike") { vm.toggleLike(track.id); vm.closeOnlineTrackMenu() }
            MenuAction(Slot.CLEAR, "Watch later / Remove") { vm.toggleWatchLater(track.id); vm.closeOnlineTrackMenu() }
        }
    }
}

@Composable
fun PlaylistPickerDialog(state: UiState, vm: MainViewModel) {
    val track = state.playlistPickerTrack ?: return
    AlertDialog(
        onDismissRequest = { vm.closePlaylistPicker() },
        title = { Text("Add to playlist", color = Aurora.Text) },
        text = {
            Column {
                if (state.playlists.isEmpty()) {
                    Text("No playlists yet. Create one from Home.", color = Aurora.Muted, fontSize = 12.sp)
                } else {
                    state.playlists.forEach { pl ->
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.addTrackToPlaylist(pl.id, track.id); vm.closePlaylistPicker() }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(pl.name, color = Aurora.Text, fontSize = 14.sp)
                            Spacer(Modifier.weight(1f))
                            Text("${pl.trackIds.size}", color = Aurora.Muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.closePlaylistPicker() }) { Text("Close") } },
        containerColor = Aurora.Surface
    )
}

@Composable
fun PlaylistDetailDialog(state: UiState, vm: MainViewModel) {
    val pl = state.playlists.firstOrNull { it.id == state.playlistDetailId } ?: return
    val tracks = pl.trackIds.mapNotNull { id -> state.tracks.firstOrNull { it.id == id } }
    var name by remember(pl.id) { mutableStateOf(pl.name) }
    AlertDialog(
        onDismissRequest = { vm.closePlaylistDetail() },
        title = { Text(pl.name, color = Aurora.Text) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Playlist name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Aurora.Text, unfocusedTextColor = Aurora.Text,
                        focusedBorderColor = Aurora.Purple, unfocusedBorderColor = Aurora.Line,
                        cursorColor = Aurora.Cyan
                    )
                )
                Spacer(Modifier.height(8.dp))
                Text("${tracks.size} tracks", color = Aurora.Muted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                tracks.take(20).forEach { t ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(t.displayTitle, color = Aurora.Text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("Remove", color = Aurora.Amber, fontSize = 10.sp, modifier = Modifier.clickable { vm.removeTrackFromPlaylist(pl.id, t.id) }.padding(start = 8.dp))
                    }
                }
                if (tracks.isEmpty()) Text("No tracks in this playlist", color = Aurora.Muted, fontSize = 12.sp)
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { vm.renamePlaylist(pl.id, name) }) { Text("Rename") }
                TextButton(onClick = { vm.playPlaylist(pl.id); vm.closePlaylistDetail() }) { Text("Play all") }
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { vm.deletePlaylist(pl.id) }) { Text("Delete") }
                TextButton(onClick = { vm.closePlaylistDetail() }) { Text("Close") }
            }
        },
        containerColor = Aurora.Surface
    )
}

@Composable
private fun MenuAction(icon: String, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AssetIcon(icon, Modifier.size(22.dp), Aurora.Cyan)
        Spacer(Modifier.width(14.dp))
        Text(label, color = Aurora.Text, fontSize = 14.sp)
    }
}
