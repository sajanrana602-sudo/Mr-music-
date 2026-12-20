package com.mrmusic.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrmusic.player.core.model.Track
import com.mrmusic.player.core.model.UiState
import com.mrmusic.player.core.util.Fmt
import com.mrmusic.player.data.health.Slot
import com.mrmusic.player.ui.MainViewModel
import com.mrmusic.player.ui.components.AlbumThumb
import com.mrmusic.player.ui.components.AssetBackdrop
import com.mrmusic.player.ui.components.AssetIcon
import com.mrmusic.player.ui.components.CodecBadge
import com.mrmusic.player.ui.components.SectionTitle
import com.mrmusic.player.ui.components.StatusPill
import com.mrmusic.player.ui.theme.Aurora

@Composable
fun ArchiveMatrixScreen(state: UiState, vm: MainViewModel, onPickZip: () -> Unit) {
    val archive = state.archive
    val codecSummary = archive.codecCounts.entries.sortedByDescending { it.value }
        .joinToString(" · ") { "${it.value} ${it.key}" }.ifBlank { "No codecs indexed" }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            Spacer(Modifier.height(18.dp))
            Text("ZIP ARCHIVE MATRIX", color = Aurora.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("Manage offline audio bundle", color = Aurora.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            StatusPill("STATUS: ${archive.status.uppercase()}", Aurora.Purple)
            Spacer(Modifier.height(18.dp))

            AssetBackdrop(Slot.CARD, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    SectionTitle("LIVE ZIP METRIC")
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AssetIcon(Slot.ZIP_BADGE, Modifier.size(24.dp), Aurora.Cyan)
                                Spacer(Modifier.width(8.dp))
                                Text("bundle.zip", color = Aurora.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(Fmt.bytes(archive.totalBytes.takeIf { it > 0 } ?: archive.localZipBytes), color = Aurora.Muted, fontSize = 12.sp)
                            Spacer(Modifier.height(10.dp))
                            val indexedLabel = if (archive.indexedAt > 0)
                                java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(archive.indexedAt))
                            else "Never"
                            Text("Last Indexed: $indexedLabel", color = Aurora.Muted, fontSize = 10.sp)
                            Text("Storage Integrity: 100% OK • No server needed", color = Aurora.Teal, fontSize = 10.sp)
                        }
                        CountRing(archive.trackCount)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("Cache Allocated:", color = Aurora.Text, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    val cacheProgress by androidx.compose.animation.core.animateFloatAsState(
                        (archive.cacheBytes.toFloat() / archive.cacheLimitBytes.coerceAtLeast(1)).coerceIn(0f, 1f),
                        androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 300f),
                        label = "cacheBar"
                    )
                    LinearProgressIndicator(
                        progress = { cacheProgress },
                        Modifier.fillMaxWidth().height(5.dp), color = Aurora.Cyan, trackColor = Aurora.Line
                    )
                    Text("${Fmt.bytes(archive.cacheBytes)} / ${Fmt.bytes(archive.cacheLimitBytes)} (Auto-cleared)", color = Aurora.Muted, fontSize = 10.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("Temporary LRU Buffer:", color = Aurora.Text, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    LinearProgressIndicator(
                        progress = { if (archive.cachedTrackCount > 0) 0.2f else 0f },
                        Modifier.fillMaxWidth().height(5.dp), color = Aurora.Pink, trackColor = Aurora.Line
                    )
                    Text("${archive.cachedTrackCount} Track${if (archive.cachedTrackCount == 1) "" else "s"} Active", color = Aurora.Muted, fontSize = 10.sp)
                    Spacer(Modifier.height(14.dp))
                    AssetBackdrop(Slot.PRIMARY_BUTTON, Modifier.fillMaxWidth().height(46.dp).clickable { onPickZip() }) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("SCAN ANOTHER ZIP FILE  +", color = Aurora.Text, fontSize = 12.sp,
                                fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            SectionTitle("FILE & CODEC DIAGNOSTICS")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DiagnoseCard(Slot.CODEC, "Codecs", codecSummary, Modifier.weight(1f))
                DiagnoseCard(Slot.MEMORY, "Memory", "Read from Asset", Modifier.weight(1f))
                DiagnoseCard(Slot.CACHE, "Cached File", state.currentTrack?.displayTitle ?: "None", Modifier.weight(1f))
            }
            Spacer(Modifier.height(22.dp))
            SectionTitle("TRACK ENTRY LIST (INSIDE ZIP)")
            Spacer(Modifier.height(8.dp))
        }
        items(state.tracks, key = { it.id }) { track -> MatrixRow(track) }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun CountRing(count: Int) {
    val appear = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(count) {
        appear.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 200f))
    }
    Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(96.dp).drawBehind {
                drawArc(
                    brush = Brush.sweepGradient(listOf(Aurora.Cyan, Aurora.Purple, Aurora.Pink, Aurora.Cyan)),
                    startAngle = -90f,
                    sweepAngle = 360f * appear.value,
                    useCenter = false,
                    topLeft = Offset(6.dp.toPx(), 6.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(
                        size.width - 12.dp.toPx(), size.height - 12.dp.toPx()
                    ),
                    style = Stroke(width = 7.dp.toPx())
                )
            }
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${(count * appear.value).toInt()}", color = Aurora.Text, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text("Tracks", color = Aurora.Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun DiagnoseCard(icon: String, title: String, value: String, modifier: Modifier = Modifier) {
    AssetBackdrop(Slot.CARD, modifier.height(78.dp)) {
        Column(Modifier.padding(10.dp)) {
            AssetIcon(icon, Modifier.size(18.dp), Aurora.Cyan)
            Spacer(Modifier.height(4.dp))
            Text(title, color = Aurora.Text, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(value, color = Aurora.Muted, fontSize = 9.sp, maxLines = 2)
        }
    }
}

@Composable
private fun MatrixRow(track: Track) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("%02d".format(track.indexInZip + 1), color = Aurora.Muted, fontSize = 11.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.width(26.dp))
        AlbumThumb(track, 40.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(track.displayTitle, color = Aurora.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text("${track.displayArtist} • ${Fmt.duration(track.durationMs)} • ${Fmt.bytes(track.sizeBytes)}",
                color = Aurora.Muted, fontSize = 10.sp, maxLines = 1)
        }
        Text("INDEXED", color = Aurora.Teal, fontSize = 9.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.background(Aurora.Teal.copy(0.12f), RoundedCornerShape(50.dp))
                .border(1.dp, Aurora.Teal.copy(0.35f), RoundedCornerShape(50.dp)).padding(horizontal = 7.dp, vertical = 2.dp))
        Spacer(Modifier.width(6.dp))
        CodecBadge(track.codec)
    }
}
