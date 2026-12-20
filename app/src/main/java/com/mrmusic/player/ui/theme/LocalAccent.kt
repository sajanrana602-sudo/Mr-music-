package com.mrmusic.player.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/** Accent derived from the current album artwork; glass components read this. */
val LocalAccent = compositionLocalOf<Color> { Aurora.Cyan }
