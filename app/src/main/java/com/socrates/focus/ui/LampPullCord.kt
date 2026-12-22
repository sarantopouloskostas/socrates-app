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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
 * Minimal ceiling lamp pull-cord inspired by the user's reference:
 * - Thin single cord descending straight from y = 0 (very top edge of the screen)
 * - Smooth 3D-shaded warm wooden/brass teardrop pull handle
 * - Subtle soft reading-lamp glow in the top-right corner when Dark Mode is active
 * - Elastic pull & gentle pendulum sway with haptics
 */
@Composable
fun LampPullCord(
    isDark: Boolean,
    onToggle: () -> Unit,
    topInset: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val maxPullPx = with(density) { 58.dp.toPx() }
    val thresholdPx = with(density) { 28.dp.toPx() }
    val baseLenPx = with(density) { (topInset + 108.dp).toPx() }
    val totalHeightDp = topInset + 190.dp

    val pullOffset = remember { Animatable(0f) }
    val swayOffset = remember { Animatable(0f) }
    var isGrabbing by remember { mutableStateOf(false) }

    val cordColor by animateColorAsState(
        targetValue = if (isDark) Color(0xFFD8D2C5).copy(alpha = 0.78f) else Color(0xFF7D786C).copy(alpha = 0.65f),
        animationSpec = tween(260),
        label = "cordColor"
    )
    val glowAlpha by animateColorAsState(
        targetValue = if (isDark) Color(0xFFD99A4E).copy(alpha = 0.16f) else Color.Transparent,
        animationSpec = tween(420),
        label = "lampGlow"
    )

    fun releaseWithBounce() {
        isGrabbing = false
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
            swayOffset.snapTo(12f)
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
            pullOffset.animateTo(thresholdPx * 1.15f, tween(95))
            releaseWithBounce()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle warm reading-lamp glow radiating from the top-right corner in Dark Mode
        if (isDark) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowAlpha, Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.08f),
                        radius = size.width * 0.95f
                    ),
                    center = Offset(size.width * 0.92f, size.height * 0.08f),
                    radius = size.width * 0.95f
                )
            }
        }

        Box(
            modifier = modifier
                .align(Alignment.TopEnd)
                .width(56.dp)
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
                        onDragStart = {
                            isGrabbing = true
                            triggered = false
                        },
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
            Canvas(modifier = Modifier.width(56.dp).height(totalHeightDp)) {
                val anchorX = size.width / 2f
                val tipX = anchorX + swayOffset.value
                val endY = (baseLenPx + pullOffset.value).coerceAtMost(size.height - 26.dp.toPx())

                // Thin single cord coming straight from y = 0 (very top bezel edge)
                drawLine(
                    color = cordColor,
                    start = Offset(anchorX, 0f),
                    end = Offset(tipX, endY + 2.dp.toPx()),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )

                val knobW = 14.dp.toPx()
                val knobH = 19.dp.toPx()
                val knobCenter = Offset(tipX, endY + knobH / 2f)

                // Soft circular touch halo while grabbing / resting in light mode
                if (isGrabbing || !isDark) {
                    drawCircle(
                        color = if (isDark) Color(0xFFFFFFFF).copy(alpha = 0.14f)
                        else Color(0xFFFFFFFF).copy(alpha = 0.72f),
                        radius = if (isGrabbing) 18.dp.toPx() else 14.dp.toPx(),
                        center = knobCenter
                    )
                }

                // 3D-shaded smooth warm wooden / brass teardrop (egg) handle
                val woodBrush = Brush.radialGradient(
                    colors = if (isDark) {
                        listOf(Color(0xFFE9BA80), Color(0xFFB57C43), Color(0xFF6B421E))
                    } else {
                        listOf(Color(0xFFDAB993), Color(0xFFB18A61), Color(0xFF7B5A38))
                    },
                    center = Offset(tipX - knobW * 0.22f, endY + knobH * 0.30f),
                    radius = knobH * 0.92f
                )

                drawOval(
                    brush = woodBrush,
                    topLeft = Offset(tipX - knobW / 2f, endY),
                    size = Size(knobW, knobH)
                )
            }
        }
    }
}
