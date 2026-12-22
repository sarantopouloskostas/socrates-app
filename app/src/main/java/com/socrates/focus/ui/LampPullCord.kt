package com.socrates.focus.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Full-height hanging lamp pull-cord anchored at y = 0 (the very top edge of the screen,
 * spanning across the status bar inset). Drag down past the threshold or tap to toggle Dark Mode.
 */
@Composable
fun LampPullCord(
    isDark: Boolean,
    onToggle: () -> Unit,
    topInset: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val c = Palette
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val maxPullPx = with(density) { 52.dp.toPx() }
    val thresholdPx = with(density) { 28.dp.toPx() }
    val baseLenPx = with(density) { (topInset + 56.dp).toPx() }
    val totalHeightDp = topInset + 132.dp

    val pullOffset = remember { Animatable(0f) }
    val swayOffset = remember { Animatable(0f) }

    val cordColor by animateColorAsState(
        targetValue = if (isDark) c.onHeroMuted.copy(alpha = 0.8f) else c.brandInk.copy(alpha = 0.55f),
        animationSpec = tween(220),
        label = "cordColor"
    )
    val handleColor by animateColorAsState(
        targetValue = if (isDark) c.amber else c.brandInk,
        animationSpec = tween(220),
        label = "handleColor"
    )
    val haloColor by animateColorAsState(
        targetValue = if (isDark) c.amber.copy(alpha = 0.30f) else c.amber.copy(alpha = 0f),
        animationSpec = tween(280),
        label = "handleHalo"
    )

    fun releaseWithBounce() {
        scope.launch {
            pullOffset.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        scope.launch {
            swayOffset.snapTo(10f)
            swayOffset.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
    }

    fun tapToggle() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onToggle()
        scope.launch {
            pullOffset.animateTo(thresholdPx * 0.95f, tween(90))
            releaseWithBounce()
        }
    }

    Box(
        modifier = modifier
            .width(48.dp)
            .height(totalHeightDp)
            .semantics {
                contentDescription = if (isDark) "Τράβηξε το κορδόνι για ημερήσια λειτουργία" else "Τράβηξε το κορδόνι για βραδινή λειτουργία"
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch
            ) { tapToggle() }
            .pointerInput(isDark) {
                var triggered = false
                detectVerticalDragGestures(
                    onDragStart = { triggered = false },
                    onVerticalDrag = { _, dragAmount ->
                        val next = (pullOffset.value + dragAmount).coerceIn(0f, maxPullPx)
                        scope.launch { pullOffset.snapTo(next) }
                        if (!triggered && next >= thresholdPx) {
                            triggered = true
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggle()
                        }
                    },
                    onDragEnd = { releaseWithBounce() },
                    onDragCancel = { releaseWithBounce() }
                )
            },
        contentAlignment = Alignment.TopCenter
    ) {
        Canvas(modifier = Modifier.width(48.dp).height(totalHeightDp)) {
            val anchorX = size.width / 2f
            val tipX = anchorX + swayOffset.value
            val endY = (baseLenPx + pullOffset.value).coerceAtMost(size.height - 20.dp.toPx())

            // Cord starts flush at y = 0 (very top edge of the screen)
            drawLine(
                color = cordColor,
                start = Offset(anchorX, 0f),
                end = Offset(tipX, endY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Beaded accents along the cord near the handle
            val beadSpacing = 7.dp.toPx()
            for (i in 1..2) {
                val t = ((endY - i * beadSpacing) / endY).coerceIn(0f, 1f)
                val bx = anchorX + (tipX - anchorX) * t
                val by = endY - i * beadSpacing
                drawCircle(color = cordColor, radius = 2.dp.toPx(), center = Offset(bx, by))
            }

            // Soft warm halo around handle when Dark Mode is on
            drawCircle(
                color = haloColor,
                radius = 16.dp.toPx(),
                center = Offset(tipX, endY + 9.dp.toPx())
            )

            // Pull-cord acorn / teardrop handle
            drawRoundRect(
                color = handleColor,
                topLeft = Offset(tipX - 5.5.dp.toPx(), endY),
                size = Size(11.dp.toPx(), 18.dp.toPx()),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )

            // Subtle inner glow dot on handle
            drawCircle(
                color = if (isDark) c.bg else c.amber,
                radius = 2.dp.toPx(),
                center = Offset(tipX, endY + 12.dp.toPx())
            )
        }
    }
}
