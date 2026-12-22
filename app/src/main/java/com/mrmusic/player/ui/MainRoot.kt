package com.mrmusic.player.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.mrmusic.player.core.model.Screen
import com.mrmusic.player.ui.components.BottomNav
import com.mrmusic.player.ui.components.MiniPlayer
import com.mrmusic.player.ui.components.PlacementDialog
import com.mrmusic.player.ui.components.OnlineTrackMenuSheet
import com.mrmusic.player.ui.components.PlaylistDetailDialog
import com.mrmusic.player.ui.components.PlaylistPickerDialog
import com.mrmusic.player.ui.components.TrackMenuSheet
import com.mrmusic.player.ui.components.UpdateDialog
import com.mrmusic.player.ui.screens.ArchiveMatrixScreen
import com.mrmusic.player.ui.screens.DownloadsScreen
import com.mrmusic.player.ui.screens.HomeScreen
import com.mrmusic.player.ui.screens.NowPlayingScreen
import com.mrmusic.player.ui.screens.PlaylistsScreen
import com.mrmusic.player.ui.screens.QueueLyricsScreen
import com.mrmusic.player.ui.screens.SearchScreen
import com.mrmusic.player.ui.screens.SettingsScreen
import com.mrmusic.player.ui.theme.Aurora
import com.mrmusic.player.ui.theme.AuroraBackdrop
import com.mrmusic.player.ui.theme.LocalAccent

private val ScreenSpring = spring<Float>(dampingRatio = 0.94f, stiffness = 300f)

@Composable
fun MainRoot(vm: MainViewModel, onPickZip: () -> Unit, onScanDevice: () -> Unit) {
    val state by vm.state.collectAsState()
    val look = com.mrmusic.player.ui.theme.appTheme(state.settings.theme)
    val accent = state.accentColor?.let { Color(it) } ?: look.accent

    LaunchedEffect(state.snackbar) {
        if (state.snackbar != null) {
            delay(2_500L)
            vm.consumeSnackbar()
        }
    }

    CompositionLocalProvider(LocalAccent provides accent) {
        Box(Modifier.fillMaxSize()) {
            AuroraBackdrop(accent = look.accent, secondary = look.secondary)
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Box(Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = state.screen,
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInVertically(
                                animationSpec = spring(dampingRatio = 0.94f, stiffness = 300f)
                            ) { it / 18 })
                                .togetherWith(fadeOut(tween(140)))
                        },
                        label = "screen"
                    ) { screen ->
                        when (screen) {
                            Screen.HOME -> HomeScreen(state, vm)
                            Screen.SEARCH -> SearchScreen(state, vm)
                            Screen.NOW_PLAYING -> NowPlayingScreen(state, vm)
                            Screen.QUEUE -> QueueLyricsScreen(state, vm)
                            Screen.MATRIX -> ArchiveMatrixScreen(state, vm, onPickZip)
                            Screen.SETTINGS -> SettingsScreen(state, vm, onPickZip, onScanDevice)
                            Screen.DOWNLOADS -> DownloadsScreen(state, vm)
                            Screen.PLAYLISTS -> PlaylistsScreen(state, vm)
                        }
                    }
                }
                val track = state.currentTrack
                AnimatedVisibility(
                    visible = track != null && state.screen != Screen.NOW_PLAYING && state.screen != Screen.QUEUE,
                    enter = slideInVertically(spring(dampingRatio = 0.8f, stiffness = 420f)) { it } + fadeIn(tween(180)),
                    exit = slideOutVertically(tween(160)) { it } + fadeOut(tween(120))
                ) {
                    if (track != null) {
                        Box(Modifier.padding(horizontal = 12.dp)) {
                            MiniPlayer(
                                track = track,
                                isPlaying = state.isPlaying,
                                onToggle = { vm.togglePlay() },
                                onNext = { vm.next() },
                                onClick = { vm.setScreen(Screen.NOW_PLAYING) }
                            )
                        }
                    }
                }
                BottomNav(state.screen) { screen ->
                    vm.setScreen(if (screen == Screen.NOW_PLAYING && state.currentTrack == null) Screen.HOME else screen)
                }
            }

            if (state.showPlacementDialog) PlacementDialog(state, vm)
            if (state.update.available) UpdateDialog(state, vm)
            TrackMenuSheet(state, vm)
            OnlineTrackMenuSheet(state, vm)
            PlaylistDetailDialog(state, vm)
            PlaylistPickerDialog(state, vm)

            state.snackbar?.let { message ->
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 24.dp, end = 24.dp, bottom = 84.dp)
                        .background(Aurora.Surface.copy(0.95f), RoundedCornerShape(12.dp))
                        .clickable { vm.consumeSnackbar() }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(message, color = Aurora.Text, fontSize = 12.sp)
                }
            }
        }
    }
}
