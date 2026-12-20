package com.mrmusic.player.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrmusic.player.core.model.UiState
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
                    "Confirm your 44 drawables are in app/src/main/res/drawable/ and bundle.zip is in app/src/main/assets/bundle.zip.",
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
