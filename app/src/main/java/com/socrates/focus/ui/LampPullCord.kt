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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Tactile hanging lamp pull-cord switch pinned to the top-right corner.
 * Drag down past the threshold (or tap) to toggle Light / Dark mode with spring bounce & haptics.
 */
@Composable
fun LampPullCord(
    isDark: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Palette
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val maxPullPx = with(density) { 46.dp.toPx() }
    val thresholdPx = with(density) { 26.dp.toPx() }
    val baseLenPx = with(density) { 44.dp.toPx() }

    val pullOffset = remember { Animatable(0f) }

    val cordColor by animateColorAsState(
        targetValue = if (isDark) c.onHeroMuted.copy(alpha = 0.72f) else c.brandInk.copy(alpha = 0.5f),
        animationSpec = tween(220),
        label = "cordColor"
    )
    val knobFill by animateColorAsState(
        targetValue = if (isDark) c.amber else c.brandInk,
        animationSpec = tween(220),
        label = "knobFill"
    )
    val haloColor by animateColorAsState(
        targetValue = if (isDark) c.amber.copy(alpha = 0.28f) else c.amber.copy(alpha = 0f),
        animationSpec = tween(260),
        label = "knobHalo"
    )

    fun bounceAndToggle() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onToggle()
        scope.launch {
            pullOffset.animateTo(
                targetValue = thresholdPx * 0.9f,
                animationSpec = tween(90)
            )
            pullOffset.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    Box(
        modifier = modifier
            .width(48.dp)
            .height(112.dp)
            .semantics {
                contentDescription = if (isDark) "Τράβηξε για ημερήσια λειτουργία" else "Τράβηξε για βραδινή λειτουργία"
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch
            ) { bounceAndToggle() }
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
                    onDragEnd = {
                        scope.launch {
                            pullOffset.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            pullOffset.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    }
                )
            },
        contentAlignment = Alignment.TopCenter
    ) {
        Canvas(modifier = Modifier.width(48.dp).height(112.dp)) {
            val cx = size.width / 2f
            val endY = (baseLenPx + pullOffset.value).coerceAtMost(size.height - 14.dp.toPx())

            // Ceiling anchor bar
            drawLine(
                color = cordColor,
                start = Offset(cx - 7.dp.toPx(), 1.dp.toPx()),
                end = Offset(cx + 7.dp.toPx(), 1.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Hanging cord
            drawLine(
                color = cordColor,
                start = Offset(cx, 1.dp.toPx()),
                end = Offset(cx, endY),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Subtle warm halo when in Dark Mode (desk lamp lit vibe)
            drawCircle(
                color = haloColor,
                radius = 15.dp.toPx(),
                center = Offset(cx, endY + 7.dp.toPx())
            )

            // Pull knob
            drawCircle(
                color = knobFill,
                radius = 7.dp.toPx(),
                center = Offset(cx, endY + 7.dp.toPx())
            )

            // Tiny inner highlight on knob
            drawCircle(
                color = if (isDark) c.bg else c.amber,
                radius = 2.2.dp.toPx(),
                center = Offset(cx, endY + 7.dp.toPx())
            )
        }
    }
}
