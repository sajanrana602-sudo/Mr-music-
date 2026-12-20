package com.mrmusic.player.ui.theme

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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

@Composable
fun AuroraBackdrop() {
    val transition = rememberInfiniteTransition(label = "aurora")
    val drift by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(16_000), RepeatMode.Reverse), label = "drift"
    )
    Box(Modifier.fillMaxSize().background(Aurora.Background))
    Box(
        Modifier
            .offset(x = (-70).dp + (drift * 90).dp, y = (-120).dp)
            .size(380.dp)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Aurora.Purple.copy(0.46f), Color.Transparent)))
            .blur(100.dp)
    )
    Box(
        Modifier
            .offset(x = 170.dp - (drift * 70).dp, y = 90.dp)
            .size(340.dp)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Aurora.Pink.copy(0.34f), Color.Transparent)))
            .blur(110.dp)
    )
    Box(
        Modifier
            .offset(x = (-160).dp, y = 420.dp)
            .size(360.dp)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Aurora.Cyan.copy(0.26f), Color.Transparent)))
            .blur(110.dp)
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accent: Color = Aurora.Cyan,
    corner: Dp = 20.dp,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Column(
        modifier
            .background(
                Brush.linearGradient(
                    listOf(Color.White.copy(0.10f), Color.White.copy(0.035f))
                ), shape
            )
            .border(
                1.dp,
                Brush.linearGradient(listOf(accent.copy(0.48f), Color.White.copy(0.07f))),
                shape
            )
            .padding(padding),
        content = content
    )
}

@Composable
fun GlassBox(
    modifier: Modifier = Modifier,
    accent: Color = Aurora.Cyan,
    corner: Dp = 16.dp,
    padding: Dp = 12.dp,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier
            .background(Brush.linearGradient(listOf(Color.White.copy(0.09f), Color.White.copy(0.03f))), shape)
            .border(1.dp, Brush.linearGradient(listOf(accent.copy(0.35f), Color.White.copy(0.06f))), shape)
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
