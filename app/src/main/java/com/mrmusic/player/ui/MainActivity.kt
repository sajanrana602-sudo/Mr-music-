package com.mrmusic.player.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.mrmusic.player.ui.theme.MrMusicTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    private val pickZip = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.pickedZip(uri)
    }

    private val requestStorage = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.scanDevice()
    }

    private fun storagePermissions(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
    else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 42)
        }
        setContent {
            MrMusicTheme {
                MainRoot(
                    vm = vm,
                    onPickZip = { pickZip.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                    onScanDevice = { requestStorage.launch(storagePermissions()) }
                )
            }
        }
    }
}
