package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAreeThemeSpec
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Romantic atmospheric gradient backdrop that adapts smoothly across all 12 themes.
 */
@Composable
fun AreeBackdrop(
    modifier: Modifier = Modifier,
    showPetals: Boolean = false,
    content: @Composable () -> Unit
) {
    val spec = LocalAreeThemeSpec.current
    val transition = rememberInfiniteTransition(label = "aree_backdrop")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "drift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(spec.gradientTop, spec.gradientBottom)
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            spec.glowPrimary.copy(alpha = if (spec.isDark) 0.16f else 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.08f),
                        radius = size.maxDimension * 0.6f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            spec.glowSecondary.copy(alpha = if (spec.isDark) 0.11f else 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.85f),
                        radius = size.maxDimension * 0.55f
                    )
                )
                if (showPetals) {
                    val count = 10
                    for (i in 0 until count) {
                        val seed = i * 0.173f
                        val xFrac = ((seed * 3.1f) % 1f) + sin((drift * 2 * PI + i).toDouble()).toFloat() * 0.04f
                        val yFrac = (drift + seed) % 1f
                        drawCircle(
                            color = (if (i % 2 == 0) spec.glowPrimary else spec.glowSecondary)
                                .copy(alpha = if (spec.isDark) 0.18f else 0.22f),
                            radius = (4f + (i % 4) * 3f).dp.toPx(),
                            center = Offset(xFrac * size.width, yFrac * size.height)
                        )
                    }
                }
            }
    ) {
        content()
    }
}

/**
 * Interaction 1: Toggle Squash — tactile squash-and-stretch spring switch.
 */
@Composable
fun ToggleSquash(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scaleX = remember { Animatable(1f) }
    val scaleY = remember { Animatable(1f) }
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "thumb_offset"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = tween(220),
        label = "track_color"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "thumb_color"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch {
                    launch {
                        scaleX.animateTo(1.18f, tween(80))
                        scaleX.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
                    }
                    launch {
                        scaleY.animateTo(0.84f, tween(80))
                        scaleY.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
                    }
                }
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 50.dp, height = 28.dp)
                .graphicsLayer {
                    this.scaleX = scaleX.value
                    this.scaleY = scaleY.value
                }
                .clip(RoundedCornerShape(14.dp))
                .background(trackColor)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

/**
 * Interaction 2: Hold to Confirm — safe press-and-hold destructive button with circular/bar progress.
 */
@Composable
fun HoldToConfirmButton(
    label: String,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    holdDurationMs: Int = 950,
    containerColor: Color = MaterialTheme.colorScheme.errorContainer,
    contentColor: Color = MaterialTheme.colorScheme.onErrorContainer,
    fillColor: Color = MaterialTheme.colorScheme.error
) {
    val haptic = LocalHapticFeedback.current
    val progress = remember { Animatable(0f) }
    var holding by remember { mutableStateOf(false) }

    LaunchedEffect(holding) {
        if (holding) {
            progress.animateTo(1f, tween(holdDurationMs, easing = FastOutSlowInEasing))
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onConfirmed()
            progress.snapTo(0f)
            holding = false
        } else {
            progress.animateTo(0f, tween(180))
        }
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        holding = true
                        tryAwaitRelease()
                        holding = false
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.value)
                .align(Alignment.CenterStart)
                .background(fillColor.copy(alpha = 0.85f))
        )
        Text(
            text = if (holding) "Keep holding..." else label,
            style = MaterialTheme.typography.labelLarge,
            color = if (progress.value > 0.5f) Color.White else contentColor,
            modifier = Modifier.padding(horizontal = 18.dp)
        )
    }
}

/**
 * Interaction 3: Magnetic Button — subtle elastic scale & press pull toward touch point.
 */
@Composable
fun MagneticButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    shape: RoundedCornerShape = RoundedCornerShape(18.dp),
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    var pullX by remember { mutableStateOf(0f) }
    var pullY by remember { mutableStateOf(0f) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "mag_scale"
    )
    val animX by animateFloatAsState(pullX, spring(stiffness = Spring.StiffnessMedium), label = "mag_x")
    val animY by animateFloatAsState(pullY, spring(stiffness = Spring.StiffnessMedium), label = "mag_y")

    Surface(
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.45f),
        contentColor = contentColor,
        shape = shape,
        tonalElevation = 3.dp,
        modifier = modifier
            .height(52.dp)
            .offset { IntOffset(animX.roundToInt(), animY.roundToInt()) }
            .scale(scale)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = { offset ->
                        pressed = true
                        pullX = ((offset.x - size.width / 2f) / (size.width / 2f)).coerceIn(-1f, 1f) * 6f
                        pullY = ((offset.y - size.height / 2f) / (size.height / 2f)).coerceIn(-1f, 1f) * 4f
                        val released = tryAwaitRelease()
                        pressed = false
                        pullX = 0f
                        pullY = 0f
                        if (released) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClick()
                        }
                    }
                )
            }
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/**
 * Interaction 4: Tab Pill Glide — sliding pill indicator between segments.
 */
@Composable
fun GlidingTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeIndex = selectedIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
    ) {
        BoxWithConstraints(modifier = Modifier.padding(4.dp)) {
            val tabWidth: Dp = if (tabs.isEmpty()) maxWidth else maxWidth / tabs.size
            val pillOffset by animateDpAsState(
                targetValue = tabWidth * safeIndex,
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
                label = "pill_offset"
            )
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEachIndexed { idx, label ->
                    val selected = idx == safeIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(idx) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interaction 5: Liquid Heart — animated heart burst button for favorites and welcome emblem.
 */
@Composable
fun LiquidHeartButton(
    isFavorite: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp
) {
    val spec = LocalAreeThemeSpec.current
    val haptic = LocalHapticFeedback.current
    val burst = remember { Animatable(0f) }
    val pulse by animateFloatAsState(
        targetValue = if (isFavorite) 1.0f else 0.92f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMedium),
        label = "heart_pulse"
    )
    LaunchedEffect(isFavorite) {
        if (isFavorite) {
            burst.snapTo(0f)
            burst.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        }
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle()
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 1.9f)) {
            if (isFavorite && burst.value in 0.01f..0.99f) {
                val radius = (size.toPx() * 0.45f) + (size.toPx() * 0.55f * burst.value)
                val alpha = 1f - burst.value
                for (i in 0 until 6) {
                    val angle = (i * 60.0) * PI / 180.0
                    val x = center.x + cos(angle).toFloat() * radius
                    val y = center.y + sin(angle).toFloat() * radius
                    drawCircle(
                        color = spec.heartColor.copy(alpha = alpha),
                        radius = (3.dp.toPx() * (1f - burst.value * 0.5f)),
                        center = Offset(x, y)
                    )
                }
            }
        }
        Icon(
            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = "Toggle favorite",
            tint = if (isFavorite) spec.heartColor else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(size)
                .scale(pulse)
        )
    }
}

/**
 * Animated breathing liquid heart centerpiece for the Welcome screen.
 */
@Composable
fun BreathingLiquidHeart(modifier: Modifier = Modifier) {
    val spec = LocalAreeThemeSpec.current
    val transition = rememberInfiniteTransition(label = "liquid_heart")
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val ripple by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple"
    )

    Canvas(modifier = modifier.size(130.dp)) {
        val w = this.size.width
        val h = this.size.height
        val c = Offset(w / 2f, h / 2f)

        // Outer glowing ripple rings
        drawCircle(
            color = spec.heartColor.copy(alpha = (1f - ripple) * 0.35f),
            radius = (w * 0.25f) + (w * 0.28f * ripple),
            center = c,
            style = Stroke(width = 2.dp.toPx())
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(spec.heartColor.copy(alpha = 0.28f), Color.Transparent),
                center = c,
                radius = w * 0.45f
            ),
            radius = w * 0.45f,
            center = c
        )

        // Smooth heart bezier path
        val s = (w * 0.34f) * pulse
        val path = Path().apply {
            moveTo(c.x, c.y + s * 0.72f)
            cubicTo(
                c.x - s * 1.15f, c.y + s * 0.08f,
                c.x - s * 0.98f, c.y - s * 0.95f,
                c.x, c.y - s * 0.28f
            )
            cubicTo(
                c.x + s * 0.98f, c.y - s * 0.95f,
                c.x + s * 1.15f, c.y + s * 0.08f,
                c.x, c.y + s * 0.72f
            )
            close()
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(spec.heartColor, spec.glowPrimary, spec.glowSecondary),
                start = Offset(c.x - s, c.y - s),
                end = Offset(c.x + s, c.y + s)
            )
        )
        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.35f),
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
