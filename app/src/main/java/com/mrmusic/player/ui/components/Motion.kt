package com.mrmusic.player.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mrmusic.player.ui.theme.Aurora

private val PressSpring = spring<Float>(dampingRatio = 0.7f, stiffness = 500f)
private val ToggleSpring = spring<Float>(dampingRatio = 0.55f, stiffness = 380f)

/** Spring press feedback: the control dips while held and springs back on release. */
@Composable
fun Modifier.pressClick(
    enabled: Boolean = true,
    scaleDown: Float = 0.92f,
    role: Role = Role.Button,
    onClick: () -> Unit
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) scaleDown else 1f,
        animationSpec = PressSpring,
        label = "pressScale"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .semantics { this.role = role }
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Custom-drawn switch: one lazy float animation read only in the draw phase, so toggling never
 * recomposes and mounting many switches spawns no coroutines.
 */
@Composable
fun SmoothSwitch(checked: Boolean, onChecked: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(if (checked) 1f else 0f, ToggleSpring, label = "switch")
    Box(
        modifier
            .size(44.dp, 26.dp)
            .semantics { role = Role.Switch }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onChecked(!checked) }
            .drawBehind {
                val t = progress.coerceIn(0f, 1f)
                val radius = size.height / 2f
                val corner = CornerRadius(radius, radius)
                val trackOff = Color.White.copy(alpha = 0.10f)
                val trackOn = Aurora.Cyan.copy(alpha = 0.16f)
                drawRoundRect(lerp(trackOff, trackOn, t), cornerRadius = corner)
                val border = lerp(Color.White.copy(alpha = 0.20f), Aurora.Cyan.copy(alpha = 0.85f), t)
                drawRoundRect(
                    border,
                    topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                    size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                    cornerRadius = CornerRadius(radius - 1.dp.toPx()),
                    style = Stroke(1.dp.toPx())
                )
                val inset = 3.dp.toPx()
                val thumb = size.height - inset * 2
                val left = inset + (size.width - thumb - inset * 2) * t
                drawCircle(
                    brush = Brush.linearGradient(
                        listOf(
                            lerp(Color.White.copy(alpha = 0.85f), Aurora.Cyan, t),
                            lerp(Color.White.copy(alpha = 0.6f), Aurora.Teal, t)
                        ),
                        start = Offset(left, inset),
                        end = Offset(left + thumb, inset + thumb)
                    ),
                    radius = thumb / 2f,
                    center = Offset(left + thumb / 2f, size.height / 2f)
                )
            }
    )
}

/** Small animated dot/indicator used by nav and pills. */
@Composable
fun GlowDot(active: Boolean, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(if (active) 1f else 0f, PressSpring, label = "dot")
    Box(
        modifier.size(6.dp).drawBehind {
            drawCircle(Aurora.Cyan.copy(alpha = 0.18f + 0.3f * progress), radius = size.minDimension / 2f)
            drawCircle(Aurora.Cyan.copy(alpha = progress), radius = size.minDimension / 3f)
        }
    )
}

/** Staggered fade + rise entrance for list items; runs once per item when it enters composition. */
@Composable
fun Modifier.enterFromBottom(index: Int = 0, distance: Dp = 26.dp): Modifier {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay((index % 12) * 26L)
        shown = true
    }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f),
        label = "enter"
    )
    return this.graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * distance.toPx()
    }
}
