package com.mrmusic.player.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mrmusic.player.core.model.Track
import com.mrmusic.player.data.health.AssetRegistry
import com.mrmusic.player.data.health.Slot
import com.mrmusic.player.ui.theme.Aurora
import java.io.File

@Composable
fun OrbitalDisc(track: Track, isPlaying: Boolean, enabled: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val ringRes = remember { AssetRegistry.find(context, Slot.VINYL) }
    val rotation = rememberInfiniteTransition(label = "disc").animateFloat(
        0f, 360f, infiniteRepeatable(tween(14_000)), label = "spin"
    ).value
    val ringSpin = rememberInfiniteTransition(label = "rings").animateFloat(
        0f, 360f, infiniteRepeatable(tween(40_000), RepeatMode.Restart), label = "ringSpin"
    ).value
    val pulse = rememberInfiniteTransition(label = "pulse").animateFloat(
        0.92f, 1.04f, infiniteRepeatable(tween(2_600), RepeatMode.Reverse), label = "pulse"
    ).value
    val file = remember(track.thumbnailPath) { track.thumbnailPath?.let { File(it) } }

    Box(modifier.size(268.dp), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.matchParentSize().graphicsLayer {
                rotationZ = ringSpin
                scaleX = pulse
                scaleY = pulse
            }
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            for (i in 0..5) {
                val rx = 60f + i * 18f
                val ry = 52f + i * 14f
                drawArc(
                    brush = Brush.linearGradient(listOf(Aurora.Cyan.copy(0.55f), Aurora.Pink.copy(0.35f))),
                    startAngle = 0f, sweepAngle = 360f, useCenter = false,
                    topLeft = Offset(cx - rx, cy - ry), size = Size(rx * 2, ry * 2),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            drawCircle(
                Brush.radialGradient(listOf(Aurora.Purple.copy(0.25f), androidx.compose.ui.graphics.Color.Transparent)),
                radius = 120f, center = Offset(cx, cy)
            )
        }
        Box(
            Modifier
                .size(148.dp)
                .clip(CircleShape)
                .graphicsLayer { rotationZ = if (isPlaying && enabled) rotation else 0f },
            contentAlignment = Alignment.Center
        ) {
            if (file != null && file.exists()) {
                AsyncImage(model = file, contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            } else if (!track.artworkUrl.isNullOrBlank()) {
                AsyncImage(model = track.artworkUrl, contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            } else {
                Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(Aurora.Purple, Aurora.Cyan))))
            }
            Box(Modifier.size(44.dp).clip(CircleShape).background(Aurora.Background.copy(0.55f)))
            Box(Modifier.size(12.dp).clip(CircleShape).background(Aurora.Text.copy(0.75f)))
        }
        if (ringRes != null) {
            Image(
                painterResource(ringRes), contentDescription = null,
                modifier = Modifier.matchParentSize(), contentScale = ContentScale.Fit
            )
        }
        androidx.compose.material3.Text(
            "kun faya kun…", color = Aurora.Text.copy(0.8f), fontSize = 12.sp,
            fontStyle = FontStyle.Italic,
            modifier = Modifier.offset(x = 66.dp, y = (-56).dp).rotate(-18f)
        )
    }
}

@Composable
fun LiveWaveform(active: Boolean, color: androidx.compose.ui.graphics.Color = Aurora.Cyan, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "wave")
    Row(modifier.height(26.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(16) { index ->
            val animated = transition.animateFloat(
                4f, 22f,
                infiniteRepeatable(tween(420 + index * 37), RepeatMode.Reverse),
                label = "bar$index"
            ).value
            Box(
                Modifier
                    .width(2.dp)
                    .height(if (active) animated.dp else 5.dp)
                    .background(color, RoundedCornerShape(2.dp))
            )
        }
    }
}
