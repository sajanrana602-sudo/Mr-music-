package com.mrmusic.player.ui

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.mrmusic.player.core.model.Screen
import com.mrmusic.player.data.health.Slot
import com.mrmusic.player.ui.components.AssetIcon
import com.mrmusic.player.ui.components.BottomNav
import com.mrmusic.player.ui.components.MiniPlayer
import com.mrmusic.player.ui.components.PlacementDialog
import com.mrmusic.player.ui.components.UpdateDialog
import com.mrmusic.player.ui.screens.ArchiveMatrixScreen
import com.mrmusic.player.ui.screens.HomeScreen
import com.mrmusic.player.ui.screens.NowPlayingScreen
import com.mrmusic.player.ui.screens.QueueLyricsScreen
import com.mrmusic.player.ui.screens.SearchScreen
import com.mrmusic.player.ui.screens.SettingsScreen
import com.mrmusic.player.ui.theme.Aurora
import com.mrmusic.player.ui.theme.AuroraBackdrop

@Composable
fun MainRoot(vm: MainViewModel, onPickZip: () -> Unit) {
    val state by vm.state.collectAsState()

    LaunchedEffect(state.snackbar) {
        if (state.snackbar != null) {
            delay(2_500L)
            vm.consumeSnackbar()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AuroraBackdrop()
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Box(Modifier.weight(1f)) {
                when (state.screen) {
                    Screen.HOME -> HomeScreen(state, vm)
                    Screen.SEARCH -> SearchScreen(state, vm)
                    Screen.NOW_PLAYING -> NowPlayingScreen(state, vm)
                    Screen.QUEUE -> QueueLyricsScreen(state, vm)
                    Screen.MATRIX -> ArchiveMatrixScreen(state, vm, onPickZip)
                    Screen.SETTINGS -> SettingsScreen(state, vm, onPickZip)
                }
            }
            val track = state.currentTrack
            if (track != null && state.screen != Screen.NOW_PLAYING && state.screen != Screen.QUEUE) {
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
            BottomNav(state.screen) { screen ->
                vm.setScreen(if (screen == Screen.NOW_PLAYING && state.currentTrack == null) Screen.HOME else screen)
            }
        }

        if (state.showPlacementDialog) PlacementDialog(state, vm)
        if (state.update.available) UpdateDialog(state, vm)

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
