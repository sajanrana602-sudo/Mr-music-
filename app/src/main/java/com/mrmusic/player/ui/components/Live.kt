package com.mrmusic.player.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrmusic.player.core.model.LyricLine
import com.mrmusic.player.core.model.Track
import com.mrmusic.player.core.util.Fmt
import com.mrmusic.player.core.util.activeLyricIndex
import com.mrmusic.player.core.util.parseLyrics
import com.mrmusic.player.ui.MainViewModel
import com.mrmusic.player.ui.theme.Aurora
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Fires [onLoadMore] whenever the last visible item nears the end, so lists never hit an ending. */
@Composable
fun EndlessScroll(
    listState: LazyListState,
    enabled: Boolean,
    buffer: Int = 4,
    onLoadMore: () -> Unit
) {
    LaunchedEffect(listState, enabled) {
        if (!enabled) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .collect { last ->
                val total = listState.layoutInfo.totalItemsCount
                if (last >= total - buffer) onLoadMore()
            }
    }
}

/**
 * Seek bar that reads playback position from its own StateFlow, so the 250 ms tick only
 * recomposes this small composable instead of the whole screen. Dragging is local and springs back.
 */
@Composable
fun LiveSeekBar(vm: MainViewModel, durationMs: Long, modifier: Modifier = Modifier) {
    val position by vm.position.collectAsState()
    SmoothSeekBar(position, durationMs, vm::seek, modifier)
}

@Composable
fun SmoothSeekBar(positionMs: Long, durationMs: Long, onSeek: (Long) -> Unit, modifier: Modifier = Modifier) {
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val live = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val progress by animateFloatAsState(
        targetValue = dragFraction ?: live,
        animationSpec = if (dragFraction != null) androidx.compose.animation.core.snap()
        else spring(dampingRatio = 0.9f, stiffness = 400f),
        label = "seek"
    )
    fun commit(fraction: Float) {
        if (durationMs > 0) onSeek((fraction * durationMs).toLong().coerceIn(0L, durationMs))
    }

    Column(modifier) {
        Box(Modifier.fillMaxWidth().height(46.dp)) {
            Canvas(
                Modifier.fillMaxSize().pointerInput(durationMs) {
                    coroutineScope {
                        launch {
                            detectTapGestures { offset ->
                                val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                commit(fraction)
                            }
                        }
                        launch {
                            detectHorizontalDragGestures(
                                onDragStart = { dragFraction = (it.x / size.width.toFloat()).coerceIn(0f, 1f) },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                },
                                onDragEnd = {
                                    dragFraction?.let(::commit)
                                    dragFraction = null
                                },
                                onDragCancel = { dragFraction = null }
                            )
                        }
                    }
                }
            ) {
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
                drawPath(wave(), Aurora.Line.copy(0.85f), style = Stroke(width = 2.dp.toPx()))
                drawPath(
                    wave(), Brush.linearGradient(listOf(Aurora.Cyan, Aurora.Pink)),
                    style = Stroke(width = 3.dp.toPx())
                )
                val thumbX = progress * w
                drawCircle(Aurora.Pink.copy(0.25f), radius = 12.dp.toPx(), center = Offset(thumbX, mid))
                drawCircle(Aurora.Pink, radius = 6.dp.toPx(), center = Offset(thumbX, mid))
                drawCircle(androidx.compose.ui.graphics.Color.White, radius = 2.5.dp.toPx(), center = Offset(thumbX, mid))
            }
            Box(
                Modifier
                    .offset { IntOffset((progress * 300f - 60).toInt(), 0) }
                    .width(120.dp)
                    .align(Alignment.TopCenter)
            ) { }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(Fmt.duration(positionMs), color = Aurora.Muted, fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            Text(Fmt.duration(durationMs), color = Aurora.Muted, fontSize = 11.sp)
        }
    }
}

/** Compact lyric preview for Now Playing; only this block recomposes on each position tick. */
@Composable
fun LiveLyricsPreview(vm: MainViewModel, track: Track?, enabled: Boolean) {
    val position by vm.position.collectAsState()
    val lines = remember(track?.lyrics) { parseLyrics(track?.lyrics) }
    val active = activeLyricIndex(lines, position)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "SYNCHRONIZED LYRICS (LIVE)", color = Aurora.Muted, fontSize = 11.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.weight(1f)
            )
            LiveWaveform(enabled, Aurora.Cyan, Modifier.width(48.dp))
        }
        Spacer(Modifier.height(12.dp))
        if (lines.isEmpty()) {
            Text("No embedded lyrics for this track.", color = Aurora.Muted, fontSize = 13.sp)
        } else {
            val from = (active - 1).coerceAtLeast(0)
            val to = (active + 2).coerceAtMost(lines.lastIndex)
            for (i in from..to) {
                Text(
                    lines[i].text,
                    color = if (i == active) Aurora.Text else Aurora.Muted.copy(0.65f),
                    fontSize = if (i == active) 15.sp else 13.sp,
                    fontWeight = if (i == active) FontWeight.Bold else FontWeight.Normal
                )
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

/** Expanded lyric sheet for Up Next & Lyrics; scrolls the active line into view. */
@Composable
fun LiveLyricsExpanded(vm: MainViewModel, track: Track?) {
    val position by vm.position.collectAsState()
    val state by vm.state.collectAsState()
    val lyricsText = track?.lyrics?.takeIf { it.isNotBlank() } ?: track?.id?.let { state.fetchedLyrics[it] }
    val lines: List<LyricLine> = remember(track?.id, lyricsText) { parseLyrics(lyricsText) }
    val active = activeLyricIndex(lines, position)
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (lines.isEmpty()) {
            Text("Lyrics not available for this song yet.", color = Aurora.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Text("FETCH LYRICS", color = Aurora.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { vm.fetchLyricsForCurrent() }.padding(8.dp))
        } else {
            lines.forEachIndexed { index, line ->
                val isActive = index == active
                val color by animateColorAsState(
                    targetValue = if (isActive) Aurora.Text else Aurora.Muted.copy(0.7f),
                    label = "lyricColor"
                )
                Text(
                    if (isActive) ">> ${line.text} <<" else line.text,
                    color = color,
                    fontSize = if (isActive) 15.sp else 12.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.padding(vertical = 3.dp)
                )
            }
        }
    }
}
