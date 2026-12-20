package com.mrmusic.player.ui.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mrmusic.player.data.health.AssetRegistry
import com.mrmusic.player.data.health.Slot

object Aurora {
    val Background = Color(0xFF05060E)
    val Surface = Color(0xFF0B0F1E)
    val Cyan = Color(0xFF5EE7F0)
    val Purple = Color(0xFF9B6BFF)
    val Pink = Color(0xFFF062C6)
    val Teal = Color(0xFF3DD7B5)
    val Amber = Color(0xFFFFC46B)
    val Text = Color(0xFFF5F6FF)
    val Muted = Color(0xFF9AA3BE)
    val Line = Color(0xFF2A3050)
}

/** Selectable looks; the accent pair tints glass borders, pills and the backdrop scrim. */
data class AppTheme(val name: String, val accent: Color, val secondary: Color)

val AppThemes = listOf(
    AppTheme("Prismatic Cosmic Aurora", Aurora.Cyan, Aurora.Pink),
    AppTheme("Midnight Violet", Aurora.Purple, Aurora.Cyan),
    AppTheme("Ember Sunset", Aurora.Amber, Aurora.Pink),
    AppTheme("Frost Mint", Aurora.Teal, Aurora.Cyan)
)

fun appTheme(name: String): AppTheme = AppThemes.firstOrNull { it.name == name } ?: AppThemes[0]

@Composable
fun MrMusicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Aurora.Cyan,
            secondary = Aurora.Purple,
            tertiary = Aurora.Pink,
            background = Aurora.Background,
            surface = Aurora.Surface,
            onPrimary = Aurora.Background,
            onBackground = Aurora.Text,
            onSurface = Aurora.Text
        ),
        typography = Typography()
    ) { content() }
}

/** Static, pre-rendered backdrop: no blur/animation, so scrolling stays smooth. */
@Composable
fun AuroraBackdrop(accent: Color = Aurora.Cyan, secondary: Color = Aurora.Pink) {
    val context = LocalContext.current
    val backgroundRes = remember { AssetRegistry.find(context, Slot.BG) }
    Box(Modifier.fillMaxSize().background(Aurora.Background)) {
        if (backgroundRes != null) {
            Image(
                painter = painterResource(backgroundRes),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = 0.72f
            )
        } else {
            Box(
                Modifier
                    .background(
                        Brush.radialGradient(
                            listOf(Aurora.Purple.copy(0.28f), Color.Transparent)
                        ), CircleShape
                    )
                    .fillMaxSize(0.8f)
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(accent.copy(0.10f), Color.Transparent, secondary.copy(0.08f))
                )
            )
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Aurora.Background.copy(0.55f))
                )
            )
        )
    }
}

/** Thin, gradient-bordered glass panel matching the reference cards. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accent: Color = LocalAccent.current,
    corner: Dp = 18.dp,
    padding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Column(
        modifier
            .background(
                Brush.verticalGradient(listOf(Color.White.copy(0.07f), Color.White.copy(0.025f))),
                shape
            )
            .border(
                1.dp,
                Brush.linearGradient(listOf(accent.copy(0.45f), Color.White.copy(0.09f))),
                shape
            )
            .padding(padding),
        content = content
    )
}

@Composable
fun GlassBox(
    modifier: Modifier = Modifier,
    accent: Color = LocalAccent.current,
    corner: Dp = 16.dp,
    padding: Dp = 12.dp,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier
            .background(
                Brush.verticalGradient(listOf(Color.White.copy(0.07f), Color.White.copy(0.025f))),
                shape
            )
            .border(1.dp, Brush.linearGradient(listOf(accent.copy(0.35f), Color.White.copy(0.07f))), shape)
            .padding(padding)
    ) {
        content()
    }
}

fun accentFor(codec: String): Color = when (codec.uppercase()) {
    "MP3" -> Aurora.Cyan
    "M4A", "AAC" -> Aurora.Purple
    "FLAC" -> Aurora.Teal
    "OPUS", "OGG" -> Aurora.Pink
    else -> Aurora.Amber
}
