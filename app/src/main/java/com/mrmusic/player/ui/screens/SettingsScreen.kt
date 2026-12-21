package com.mrmusic.player.ui.screens

import android.content.Intent
import android.media.audiofx.AudioEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrmusic.player.core.model.UiState
import com.mrmusic.player.core.util.Fmt
import com.mrmusic.player.data.health.Slot
import com.mrmusic.player.ui.MainViewModel
import com.mrmusic.player.ui.components.AssetBackdrop
import com.mrmusic.player.ui.components.AssetIcon
import com.mrmusic.player.ui.components.GlassSwitch
import com.mrmusic.player.ui.components.SectionTitle
import com.mrmusic.player.ui.components.SettingRow
import com.mrmusic.player.ui.components.StatusPill
import com.mrmusic.player.ui.components.ThinSlider
import com.mrmusic.player.ui.theme.Aurora

@Composable
fun SettingsScreen(state: UiState, vm: MainViewModel, onPickZip: () -> Unit, onScanDevice: () -> Unit) {
    val settings = state.settings
    val context = LocalContext.current
    var showHealth by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            Spacer(Modifier.height(18.dp))
            Text("SYSTEM SETTINGS", color = Aurora.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("Mr Music Engine • Version ${vm.versionName()} (Offline)", color = Aurora.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(18.dp))
            AssetBackdrop(Slot.CARD, Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    AssetBackdrop(Slot.AVATAR, Modifier.size(44.dp)) {}
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(settings.profileName, color = Aurora.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("Local Session • Offline Mode Active", color = Aurora.Muted, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            SectionTitle("OFFLINE ARCHIVE & STORAGE")
            Spacer(Modifier.height(10.dp))
            AssetBackdrop(Slot.CARD, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    SettingRow(
                        title = "Source ZIP File",
                        subtitle = "assets/bundle.zip • ${Fmt.bytes(state.archive.totalBytes.takeIf { it > 0 } ?: state.archive.localZipBytes)}",
                        trailing = { AssetIcon(Slot.CHEVRON, Modifier.size(20.dp), Aurora.Muted) },
                        onClick = onPickZip
                    )
                    Divider()
                    SettingRow(
                        "Device Music Library",
                        "Import songs from this phone (MediaStore)",
                        trailing = {
                            Box(
                                Modifier.background(Aurora.Teal.copy(0.2f), RoundedCornerShape(50.dp))
                                    .clickable { onScanDevice() }.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) { Text("SCAN", color = Aurora.Text, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                        },
                        onClick = onScanDevice
                    )
                    Divider()
                    SettingRow("Export Library (JSON)", "Write all tracks to mr_music_library.json", trailing = {
                        Box(
                            Modifier.background(Aurora.Teal.copy(0.2f), RoundedCornerShape(50.dp))
                                .clickable { vm.exportLibrary() }.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text("EXPORT", color = Aurora.Text, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    })
                    Divider()
                    SettingRow("Import Library (JSON)", "Load mr_music_library.json into the library", trailing = {
                        Box(
                            Modifier.background(Aurora.Teal.copy(0.2f), RoundedCornerShape(50.dp))
                                .clickable { vm.importLibrary() }.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text("IMPORT", color = Aurora.Text, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    })
                    Divider()
                    SettingRow("Auto-Index on Launch", "Scan ZIP on start", trailing = {
                        GlassSwitch(settings.autoIndex) { vm.updateSettings { s -> s.copy(autoIndex = it) } }
                    })
                    Divider()
                    Column(Modifier.padding(vertical = 8.dp)) {
                        Text("LRU Temp Cache Limit", color = Aurora.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("${settings.cacheLimitMb} MB • ${state.archive.cachedTrackCount} track max cached", color = Aurora.Muted, fontSize = 11.sp)
                        ThinSlider(
                            value = settings.cacheLimitMb.toFloat(),
                            onValueChange = { vm.setCacheLimit(it.toInt().coerceIn(1, 50)) },
                            range = 1f..50f
                        )
                        Text("${Fmt.bytes(state.archive.cacheBytes)} used", color = Aurora.Muted, fontSize = 10.sp)
                    }
                    Divider()
                    SettingRow("Clear Temporary Audio Cache", "Release ${Fmt.bytes(state.archive.cacheBytes)} stored files", trailing = {
                        Box(
                            Modifier.background(Aurora.Purple.copy(0.2f), RoundedCornerShape(50.dp))
                                .clickable { vm.clearCache() }.padding(horizontal = 14.dp, vertical = 6.dp)
                        ) { Text("CLEAR", color = Aurora.Text, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    })
                    Divider()
                    SettingRow("Asset & Bundle Health Check", "Verify 44 drawables + bundle.zip", trailing = {
                        AssetIcon(Slot.CACHE, Modifier.clickable {
                            showHealth = !showHealth
                            vm.placementCheck()
                        }.size(22.dp), Aurora.Teal)
                    }, onClick = { showHealth = !showHealth; vm.placementCheck() })
                    if (showHealth) {
                        state.health?.let { report ->
                            Text(report.summary, color = Aurora.Muted, fontSize = 10.sp,
                                modifier = Modifier.padding(vertical = 6.dp))
                            if (report.missingSlots.isNotEmpty()) {
                                Text("Missing: ${report.missingSlots.take(6).joinToString(", ")}",
                                    color = Aurora.Amber, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            SectionTitle("AUDIO ENGINE & PLAYBACK")
            Spacer(Modifier.height(10.dp))
            AssetBackdrop(Slot.CARD, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    SettingRow("Preferred Audio Codec", "MP3 (Default) • Opus / M4A / FLAC Fallback",
                        trailing = { AssetIcon(Slot.CHEVRON, Modifier.size(20.dp), Aurora.Muted) },
                        onClick = {
                            val options = listOf("MP3", "OPUS", "M4A", "FLAC")
                            val current = options.indexOf(settings.preferredCodec).coerceAtLeast(0)
                            vm.updateSettings { it.copy(preferredCodec = options[(current + 1) % options.size]) }
                        })
                    Divider()
                    SettingRow("Background Playback", "Keep playing when app is closed", trailing = {
                        GlassSwitch(settings.backgroundPlayback) { vm.updateSettings { s -> s.copy(backgroundPlayback = it) } }
                    })
                    Divider()
                    SettingRow("Media3 Session Controls", "Enable lock screen & notification controls", trailing = {
                        GlassSwitch(settings.media3Session) { vm.updateSettings { s -> s.copy(media3Session = it) } }
                    })
                    Divider()
                    SettingRow("Equalizer & Spatial Audio", "Open system audio effects for this device", trailing = {
                        Box(Modifier.background(Aurora.Purple.copy(0.2f), RoundedCornerShape(50.dp))
                            .clickable {
                                val opened = runCatching {
                                    context.startActivity(
                                        Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
                                            .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
                                            .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }.isSuccess
                                if (opened) vm.updateSettings { s -> s.copy(equalizer = true) }
                                else vm.updateSettings { s -> s.copy(equalizer = !s.equalizer) }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(if (settings.equalizer) "ON" else "CONFIGURE", color = Aurora.Text, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    })
                }
            }
            Spacer(Modifier.height(22.dp))
            SectionTitle("INTERFACE & VISUALS")
            Spacer(Modifier.height(10.dp))
            AssetBackdrop(Slot.CARD, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    SettingRow("Theme Aesthetic", settings.theme, trailing = {
                        AssetIcon(Slot.CHEVRON, Modifier.size(20.dp), Aurora.Muted)
                    }, onClick = { vm.cycleTheme(settings.theme) })
                    Divider()
                    SettingRow("Live Audio Visualizer", "Particle & wave animations", trailing = {
                        GlassSwitch(settings.visualizer) { vm.updateSettings { s -> s.copy(visualizer = it) } }
                    })
                    Divider()
                    SettingRow("Synchronized Lyrics", "Auto-scroll lyrics from tags", trailing = {
                        GlassSwitch(settings.lyricsEnabled) { vm.updateSettings { s -> s.copy(lyricsEnabled = it) } }
                    })
                }
            }
            Spacer(Modifier.height(22.dp))
            SectionTitle("ONLINE & METADATA")
            Spacer(Modifier.height(10.dp))
            AssetBackdrop(Slot.CARD, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = settings.lastFmApiKey,
                        onValueChange = { vm.updateSettings { s -> s.copy(lastFmApiKey = it) } },
                        label = { Text("Last.fm API key (optional)", fontSize = 11.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Aurora.Text, unfocusedTextColor = Aurora.Text,
                            focusedBorderColor = Aurora.Purple, unfocusedBorderColor = Aurora.Line,
                            focusedLabelColor = Aurora.Muted, unfocusedLabelColor = Aurora.Muted,
                            cursorColor = Aurora.Cyan
                        ),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Online sources: JioSaavn + YouTube Music. Create a free key at last.fm/api to show artist bios.",
                        color = Aurora.Muted, fontSize = 10.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("Licensed GPL-3.0 · NewPipeExtractor © TeamNewPipe", color = Aurora.Muted, fontSize = 10.sp)
                }
            }
            Spacer(Modifier.height(22.dp))
            SectionTitle("APP UPDATES")
            Spacer(Modifier.height(10.dp))
            AssetBackdrop(Slot.CARD, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = settings.githubOwner,
                        onValueChange = { vm.updateSettings { s -> s.copy(githubOwner = it, snoozedVersion = "") } },
                        label = { Text("GitHub owner (repo: Mr-music-)", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Aurora.Text, unfocusedTextColor = Aurora.Text,
                            focusedBorderColor = Aurora.Purple, unfocusedBorderColor = Aurora.Line,
                            focusedLabelColor = Aurora.Muted, unfocusedLabelColor = Aurora.Muted,
                            cursorColor = Aurora.Cyan
                        ),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    StatusPill(
                        if (state.update.error.isNotBlank()) state.update.error
                        else if (state.update.available) "UPDATE AVAILABLE: ${state.update.tagName}"
                        else "Tap check to query GitHub Releases",
                        if (state.update.available) Aurora.Teal else Aurora.Muted
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier.fillMaxWidth().background(Aurora.Purple.copy(0.22f), RoundedCornerShape(14.dp))
                            .clickable { vm.checkUpdate() }.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) { Text("CHECK FOR UPDATES", color = Aurora.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
            Spacer(Modifier.height(22.dp))
            SectionTitle("ABOUT & LEGAL")
            Text("Mr Music Player v${vm.versionName()} (Build 1)", color = Aurora.Muted, fontSize = 11.sp)
            Text("Native Kotlin • Jetpack Compose • Media3 ExoPlayer", color = Aurora.Muted, fontSize = 11.sp)
            Text("Privacy & Local Data — no account, no telemetry", color = Aurora.Muted, fontSize = 11.sp)
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(Aurora.Line.copy(0.5f)))
