package com.mrmusic.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mrmusic.player.core.model.Screen
import com.mrmusic.player.core.model.Track
import com.mrmusic.player.core.util.Fmt
import com.mrmusic.player.data.health.AssetRegistry
import com.mrmusic.player.data.health.Slot
import com.mrmusic.player.ui.theme.Aurora
import com.mrmusic.player.ui.theme.Motion
import com.mrmusic.player.ui.theme.accentFor
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun AssetIcon(slotKey: String, modifier: Modifier = Modifier, tint: Color = Aurora.Text) {
    val context = LocalContext.current
    val resId = remember(slotKey) { AssetRegistry.find(context, slotKey) }
    if (resId != null) {
        Image(
            painter = painterResource(resId), contentDescription = slotKey, modifier = modifier,
            colorFilter = ColorFilter.tint(tint)
        )
    } else {
        fallbackVector(slotKey)?.let { Icon(it, contentDescription = slotKey, modifier = modifier, tint = tint) }
    }
}

private fun fallbackVector(key: String): ImageVector? = when (key) {
    Slot.BACK -> Icons.Filled.ArrowBack
    Slot.CHEVRON -> Icons.Filled.ChevronRight
    Slot.CLEAR -> Icons.Filled.Close
    Slot.MORE -> Icons.Filled.MoreVert
    Slot.ADD -> Icons.Filled.AddCircleOutline
    Slot.CAST -> Icons.Filled.Cast
    Slot.QUEUE -> Icons.Filled.Reorder
    Slot.MUSIC -> Icons.Filled.MusicNote
    Slot.CACHE -> Icons.Filled.Storage
    Slot.MEMORY -> Icons.Filled.Memory
    Slot.CODEC -> Icons.Filled.GraphicEq
    Slot.PLAY -> Icons.Filled.PlayArrow
    Slot.PAUSE -> Icons.Filled.Pause
    Slot.NEXT -> Icons.Filled.SkipNext
    Slot.PREV -> Icons.Filled.SkipPrevious
    Slot.SHUFFLE -> Icons.Filled.Shuffle
    Slot.REPEAT -> Icons.Filled.Repeat
    Slot.AVATAR -> Icons.Filled.Person
    Slot.DRAG -> Icons.Filled.Reorder
    else -> null
}

@Composable
fun AssetBackdrop(
    slotKey: String,
    modifier: Modifier = Modifier,
    fallbackAccent: Color = Aurora.Cyan,
    corner: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    val resId = remember(slotKey) { AssetRegistry.find(context, slotKey) }
    val shape = RoundedCornerShape(corner)
    Box(modifier.clip(shape)) {
        when {
            // Cards use a real Compose glass panel with a thin gradient border (matches the reference).
            slotKey == Slot.CARD || resId == null -> {
                Box(
                    Modifier.matchParentSize()
                        .background(
                            Brush.verticalGradient(listOf(Color.White.copy(0.07f), Color.White.copy(0.025f))),
                            shape
                        )
                        .border(
                            1.dp,
                            Brush.linearGradient(listOf(fallbackAccent.copy(0.42f), Color.White.copy(0.09f))),
                            shape
                        )
                )
            }
            else -> {
                Image(
                    painterResource(resId), contentDescription = null,
                    modifier = Modifier.matchParentSize(), contentScale = ContentScale.FillBounds
                )
                Box(
                    Modifier.matchParentSize().border(
                        1.dp,
                        Brush.linearGradient(listOf(fallbackAccent.copy(0.35f), Color.White.copy(0.07f))),
                        shape
                    )
                )
            }
        }
        content()
    }
}

@Composable
fun SectionTitle(text: String, trailing: @Composable (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Aurora.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun StatusPill(text: String, accent: Color = Aurora.Cyan, modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(accent.copy(0.10f), RoundedCornerShape(50.dp))
            .border(1.dp, accent.copy(0.32f), RoundedCornerShape(50.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).background(accent, RoundedCornerShape(50.dp)))
        Spacer(Modifier.width(6.dp))
        Text(text, color = Aurora.Text, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun CodecBadge(codec: String) {
    val accent = accentFor(codec)
    Text(
        codec, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(accent.copy(0.13f), RoundedCornerShape(50.dp))
            .border(1.dp, accent.copy(0.38f), RoundedCornerShape(50.dp))
            .padding(horizontal = 9.dp, vertical = 3.dp)
    )
}

@Composable
fun AlbumThumb(track: Track, size: Dp = 46.dp) {
    val path = track.thumbnailPath
    val artworkUrl = track.artworkUrl
    val file = remember(path) { path?.let { File(it) } }
    val shape = RoundedCornerShape(9.dp)
    Box(Modifier.size(size).clip(shape)) {
        if (file != null && file.exists()) {
            AsyncImage(model = file, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else if (!artworkUrl.isNullOrBlank()) {
            AsyncImage(model = artworkUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Box(
                Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Aurora.Purple.copy(0.55f), Aurora.Cyan.copy(0.35f)))),
                contentAlignment = Alignment.Center
            ) {
                AssetIcon(Slot.MUSIC, Modifier.size(size / 2), Aurora.Text)
            }
        }
    }
}

@Composable
fun TopBar(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, actions: @Composable (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) AssetIcon(Slot.BACK, Modifier.clickable { onBack() }.size(28.dp), Aurora.Cyan)
        else Spacer(Modifier.size(28.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title.uppercase(), color = Aurora.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            if (subtitle != null) Text(subtitle, color = Aurora.Muted, fontSize = 10.sp)
        }
        Box(Modifier.size(28.dp)) { actions?.invoke() }
    }
}

@Composable
fun TrackRow(
    track: Track,
    modifier: Modifier = Modifier,
    showIndex: Boolean = false,
    isCurrent: Boolean = false,
    onPlay: () -> Unit,
    onMore: () -> Unit = {}
) {
    val accent = accentFor(track.codec)
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier.clickable { onPlay() }.padding(vertical = 8.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showIndex) {
                Text("%02d".format(track.indexInZip + 1), color = Aurora.Muted, fontSize = 11.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.width(26.dp))
            }
            AlbumThumb(track, 46.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(track.displayTitle, color = if (isCurrent) Aurora.Cyan else Aurora.Text,
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${track.displayArtist} • ${track.displayAlbum}", color = Aurora.Muted,
                    fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(Fmt.duration(track.durationMs), color = Aurora.Muted, fontSize = 11.sp)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CodecBadge(track.codec)
                    Spacer(Modifier.width(6.dp))
                    AssetIcon(Slot.MORE, Modifier.clickable { onMore() }.size(18.dp), Aurora.Muted)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(accent.copy(0.08f)))
    }
}

@Composable
fun MiniPlayer(track: Track, isPlaying: Boolean, onToggle: () -> Unit, onNext: () -> Unit, onClick: () -> Unit) {
    AssetBackdrop(Slot.MINI_PLAYER, Modifier.fillMaxWidth().height(60.dp).clickable { onClick() }) {
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            AlbumThumb(track, 40.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(track.displayTitle, color = Aurora.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.displayArtist, color = Aurora.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            AssetIcon(if (isPlaying) Slot.PAUSE else Slot.PLAY, Modifier.size(26.dp).pressClick { onToggle() }, Aurora.Cyan)
            Spacer(Modifier.width(10.dp))
            AssetIcon(Slot.NEXT, Modifier.size(24.dp).pressClick { onNext() }, Aurora.Text)
        }
    }
}

private data class NavItem(val screen: Screen, val icon: String, val active: String, val label: String)

@Composable
fun BottomNav(current: Screen, onNavigate: (Screen) -> Unit) {
    val items = listOf(
        NavItem(Screen.HOME, Slot.NAV_HOME, Slot.NAV_HOME_ACTIVE, "Home"),
        NavItem(Screen.SEARCH, Slot.NAV_SEARCH, Slot.NAV_SEARCH_ACTIVE, "Search"),
        NavItem(Screen.NOW_PLAYING, Slot.NAV_PLAYER, Slot.NAV_PLAYER_ACTIVE, "Player"),
        NavItem(Screen.MATRIX, Slot.NAV_VIS, Slot.NAV_VIS_ACTIVE, "Matrix"),
        NavItem(Screen.SETTINGS, Slot.NAV_SETTINGS, Slot.NAV_SETTINGS_ACTIVE, "Settings")
    )
    Row(
        Modifier.fillMaxWidth().height(68.dp).background(Aurora.Surface.copy(0.9f)),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            val selected = current == item.screen || (item.screen == Screen.NOW_PLAYING && current == Screen.QUEUE)
            val pill by animateFloatAsState(if (selected) 1f else 0f, Motion.Screen, label = "pill")
            val scale by animateFloatAsState(if (selected) 1.08f else 1f, Motion.Press, label = "navScale")
            Column(
                Modifier
                    .padding(horizontal = 6.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onNavigate(item.screen) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(38.dp, 26.dp)
                            .graphicsLayer { alpha = pill * 0.16f }
                            .background(Aurora.Cyan, RoundedCornerShape(50))
                    )
                    AssetIcon(
                        if (selected) item.active else item.icon,
                        Modifier.size(24.dp).graphicsLayer { scaleX = scale; scaleY = scale },
                        if (selected) Aurora.Cyan else Aurora.Muted
                    )
                }
                Text(item.label, color = if (selected) Aurora.Cyan else Aurora.Muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
fun WaveSeekBar(positionMs: Long, durationMs: Long, onSeek: (Long) -> Unit) {
    val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    BoxWithConstraints(Modifier.fillMaxWidth().height(58.dp)) {
        Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
            detectTapGestures { offset ->
                val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                onSeek((fraction * durationMs).toLong().coerceIn(0L, durationMs))
            }
        }) {
            val w = size.width
            val mid = size.height / 2f
            fun wave(): Path = Path().apply {
                moveTo(0f, mid)
                var x = 0f
                while (x <= w) {
                    val envelope = 0.35f + 0.65f * abs(sin(x / w * 3f * PI.toFloat()))
                    lineTo(x, mid + sin(x / w * 12f * PI.toFloat()) * 12f * envelope)
                    x += 3f
                }
            }
            drawPath(wave(), Aurora.Line.copy(0.9f), style = Stroke(width = 2.dp.toPx()))
            drawPath(wave(), Brush.linearGradient(listOf(Aurora.Cyan, Aurora.Pink)), style = Stroke(width = 3.dp.toPx()))
            val thumbX = progress * w
            drawCircle(Aurora.Pink, radius = 7.dp.toPx(), center = Offset(thumbX, mid))
            drawCircle(Color.White, radius = 3.dp.toPx(), center = Offset(thumbX, mid))
        }
        Box(Modifier.offset(x = (progress * maxWidth.value - 26f).dp)) {
            StatusPill(Fmt.duration(positionMs), Aurora.Pink)
        }
    }
}

@Composable
fun TransportPod(
    isPlaying: Boolean, shuffle: Boolean, repeatMode: Int,
    onToggle: () -> Unit, onPrev: () -> Unit, onNext: () -> Unit,
    onShuffle: () -> Unit, onRepeat: () -> Unit
) {
    AssetBackdrop(Slot.CONTROL_POD, Modifier.fillMaxWidth().height(74.dp)) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AssetIcon(Slot.SHUFFLE, Modifier.size(24.dp).pressClick { onShuffle() }, if (shuffle) Aurora.Cyan else Aurora.Muted)
            AssetIcon(Slot.PREV, Modifier.size(28.dp).pressClick { onPrev() }, Aurora.Text)
            AssetIcon(if (isPlaying) Slot.PAUSE else Slot.PLAY, Modifier.size(36.dp).pressClick { onToggle() }, Aurora.Cyan)
            AssetIcon(Slot.NEXT, Modifier.size(28.dp).pressClick { onNext() }, Aurora.Text)
            AssetIcon(Slot.REPEAT, Modifier.size(24.dp).pressClick { onRepeat() }, if (repeatMode != 0) Aurora.Cyan else Aurora.Muted)
        }
    }
}

@Composable
fun GlassSwitch(checked: Boolean, onChecked: (Boolean) -> Unit) {
    SmoothSwitch(checked, onChecked)
}

@Composable
fun ThinSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float> = 1f..50f
) {
    val progress = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(26.dp)
            .pointerInput(range, onValueChange) {
                fun update(x: Float) {
                    val fraction = (x / size.width.toFloat()).coerceIn(0f, 1f)
                    onValueChange(range.start + fraction * (range.endInclusive - range.start))
                }
                detectTapGestures { update(it.x) }
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    update(change.position.x)
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val y = size.height / 2f
            val thumbX = progress * size.width
            drawLine(Aurora.Line, Offset(0f, y), Offset(size.width, y), 4.dp.toPx())
            drawLine(
                Brush.linearGradient(listOf(Aurora.Purple, Aurora.Cyan)),
                Offset(0f, y), Offset(thumbX, y), 4.dp.toPx()
            )
            drawCircle(Aurora.Cyan.copy(0.22f), radius = 11.dp.toPx(), center = Offset(thumbX, y))
            drawCircle(Aurora.Text, radius = 5.dp.toPx(), center = Offset(thumbX, y))
        }
    }
}

@Composable
fun SettingRow(title: String, subtitle: String? = null, trailing: @Composable () -> Unit, onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().clickable(enabled = onClick != null) { onClick?.invoke() }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Aurora.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, color = Aurora.Muted, fontSize = 11.sp)
        }
        Spacer(Modifier.width(10.dp))
        trailing()
    }
}
