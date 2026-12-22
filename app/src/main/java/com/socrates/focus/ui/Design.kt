package com.socrates.focus.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.socrates.focus.Page

@Immutable
data class SocratesColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val brandInk: Color,
    val muted: Color,
    val line: Color,
    val pale: Color,
    val primary: Color,
    val onPrimary: Color,
    val ring: Color,
    val heroBg: Color,
    val heroBorder: Color,
    val heroTrack: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    val amber: Color,
    val coachBg: Color,
    val avatarBg: Color,
    val dayDoneBg: Color,
    val dayDoneFg: Color
)

// High-contrast WCAG AA/AAA tokens
val LightSocratesColors = SocratesColors(
    isDark = false,
    bg = Color(0xFFF7F4ED),
    surface = Color(0xFFFFFDF8),
    ink = Color(0xFF111827),        // 16.2:1 on bg
    brandInk = Color(0xFF132238),   // 14.5:1 on bg
    muted = Color(0xFF425066),      // 7.5:1 on bg, 6.6:1 on pale
    line = Color(0xFFD6DEE8),
    pale = Color(0xFFEAEFF7),
    primary = Color(0xFF1D4ED8),    // 6.7:1 with white onPrimary
    onPrimary = Color(0xFFFFFFFF),
    ring = Color(0xFF3B82F6),
    heroBg = Color(0xFF132238),
    heroBorder = Color.Transparent,
    heroTrack = Color(0xFF2D4363),
    onHero = Color(0xFFFFFFFF),     // 15.8:1 on heroBg
    onHeroMuted = Color(0xFFD6E2F2),// 11.4:1 on heroBg
    amber = Color(0xFFF8C662),      // 10.2:1 on heroBg
    coachBg = Color(0xFFEDF2FA),
    avatarBg = Color(0xFF1B3152),
    dayDoneBg = Color(0xFF132238),
    dayDoneFg = Color(0xFFF8C662)
)

val DarkSocratesColors = SocratesColors(
    isDark = true,
    bg = Color(0xFF0B1320),
    surface = Color(0xFF132033),
    ink = Color(0xFFF8FAFC),        // 17.5:1 on bg
    brandInk = Color(0xFFEBF2FC),
    muted = Color(0xFFB2C0D4),      // 8.9:1 on bg, 7.4:1 on surface
    line = Color(0xFF243752),
    pale = Color(0xFF1B2D47),
    primary = Color(0xFF2563EB),    // 5.17:1 with white onPrimary
    onPrimary = Color(0xFFFFFFFF),
    ring = Color(0xFF60A5FA),
    heroBg = Color(0xFF162740),
    heroBorder = Color(0xFF294163),
    heroTrack = Color(0xFF2D466B),
    onHero = Color(0xFFFFFFFF),
    onHeroMuted = Color(0xFFD6E2F2),
    amber = Color(0xFFF8C662),
    coachBg = Color(0xFF132033),
    avatarBg = Color(0xFF1F3657),
    dayDoneBg = Color(0xFF2563EB),
    dayDoneFg = Color(0xFFFFFFFF)
)

val LocalSocratesColors = staticCompositionLocalOf { LightSocratesColors }
val Palette: SocratesColors @Composable get() = LocalSocratesColors.current

val Cream: Color @Composable get() = Palette.bg
val Paper: Color @Composable get() = Palette.surface
val Ink: Color @Composable get() = Palette.ink
val Navy: Color @Composable get() = Palette.brandInk
val NavyLight: Color @Composable get() = Palette.avatarBg
val Slate: Color @Composable get() = Palette.heroTrack
val Muted: Color @Composable get() = Palette.muted
val Line: Color @Composable get() = Palette.line
val Blue: Color @Composable get() = Palette.primary
val BlueLight: Color @Composable get() = Palette.onHeroMuted
val AccentInk: Color @Composable get() = Palette.onPrimary
val Pale: Color @Composable get() = Palette.pale
val Amber: Color @Composable get() = Palette.amber
val LocalActionBusy = staticCompositionLocalOf { false }

@Composable
fun SocratesTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val target = if (darkTheme) DarkSocratesColors else LightSocratesColors
    val bg by animateColorAsState(target.bg, tween(320), label = "themeBg")
    val surface by animateColorAsState(target.surface, tween(320), label = "themeSurface")
    val ink by animateColorAsState(target.ink, tween(320), label = "themeInk")
    val muted by animateColorAsState(target.muted, tween(320), label = "themeMuted")
    val line by animateColorAsState(target.line, tween(320), label = "themeLine")
    val pale by animateColorAsState(target.pale, tween(320), label = "themePale")
    val palette = target.copy(
        bg = bg,
        surface = surface,
        ink = ink,
        muted = muted,
        line = line,
        pale = pale
    )
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.primary, onPrimary = palette.onPrimary,
            background = palette.bg, onBackground = palette.ink,
            surface = palette.surface, onSurface = palette.ink,
            secondary = palette.amber, onSecondary = Color(0xFF132238),
            outline = palette.line
        )
    } else {
        lightColorScheme(
            primary = palette.primary, onPrimary = palette.onPrimary,
            background = palette.bg, onBackground = palette.ink,
            surface = palette.surface, onSurface = palette.ink,
            secondary = palette.amber, onSecondary = Color(0xFF132238),
            outline = palette.line
        )
    }
    CompositionLocalProvider(LocalSocratesColors provides palette) {
        MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
    }
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = Ink,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = Ink,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    )
}

/** Emphasized primary CTA: elevated, high-contrast, directional cue, clear loading state. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit) {
    PrimaryButton(text = text, showArrow = true, onClick = onClick)
}

@Composable
fun PrimaryButton(text: String, showArrow: Boolean, onClick: () -> Unit) {
    val busy = LocalActionBusy.current
    val c = Palette
    val bg by animateColorAsState(if (busy) c.primary.copy(alpha = 0.82f) else c.primary, tween(150), label = "ctaBg")
    Button(
        onClick = onClick,
        enabled = !busy,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .shadow(if (busy) 0.dp else 6.dp, RoundedCornerShape(16.dp), ambientColor = c.primary, spotColor = c.primary),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = c.onPrimary,
            disabledContainerColor = bg,
            disabledContentColor = c.onPrimary
        )
    ) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = c.onPrimary,
                strokeWidth = 2.dp
            )
            Spacer(Modifier.width(10.dp))
            Text("Εκτέλεση…", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                if (showArrow) {
                    InlineIcon(IconKind.ARROW_RIGHT, c.onPrimary, Modifier.size(18.dp))
                }
            }
        }
    }
}

/** Quiet secondary button so it never competes visually with PrimaryButton. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val busy = LocalActionBusy.current
    val c = Palette
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !busy,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, c.line),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = c.surface,
            contentColor = c.ink
        )
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Clean surface group without heavy decorative borders. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = Palette
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.surface)
            .border(1.dp, c.line.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

/** Compact wordmark without filler subtitle. */
@Composable
fun BrandHeader() {
    val c = Palette
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(c.heroBg), contentAlignment = Alignment.Center) {
            Text("Σ", color = c.amber, fontSize = 19.sp, fontFamily = FontFamily.Serif)
        }
        Text("SOCRATES", color = c.brandInk, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
    }
}

/** Solid, clean hero backdrop without decorative gradient gloss. */
@Composable
fun FocusBackdrop(modifier: Modifier = Modifier) {
    val c = Palette
    Box(
        modifier
            .background(c.heroBg)
            .then(
                if (c.heroBorder != Color.Transparent)
                    Modifier.border(1.dp, c.heroBorder, RoundedCornerShape(24.dp))
                else Modifier
            )
    )
}

/** Pulsing skeleton screen for initial data loading (Point 9: loading states without layout jump). */
@Composable
fun LoadingSkeletonScreen() {
    val c = Palette
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "skeletonAlpha"
    )
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 24.dp)
            .alpha(alpha),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(Modifier.width(120.dp).height(24.dp).clip(RoundedCornerShape(8.dp)).background(c.pale))
        Box(Modifier.width(230.dp).height(34.dp).clip(RoundedCornerShape(10.dp)).background(c.pale))
        Box(Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(24.dp)).background(c.pale))
        Box(Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(18.dp)).background(c.pale))
        Box(Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(18.dp)).background(c.pale))
    }
}

enum class IconKind { ARROW_RIGHT, CHECK, CHEVRON_DOWN, SHARE }

/** Unified 24×24 monoline icon system (stroke 1.8, round caps & joins). */
@Composable
fun InlineIcon(kind: IconKind, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        withTransform({ scale(size.width / 24f, size.height / 24f, Offset.Zero) }) {
            val stroke = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (kind) {
                IconKind.ARROW_RIGHT -> {
                    drawPath(Path().apply {
                        moveTo(5f, 12f); lineTo(19f, 12f)
                        moveTo(13f, 6f); lineTo(19f, 12f); lineTo(13f, 18f)
                    }, color, style = stroke)
                }
                IconKind.CHECK -> {
                    drawPath(Path().apply {
                        moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7.5f)
                    }, color, style = stroke)
                }
                IconKind.CHEVRON_DOWN -> {
                    drawPath(Path().apply {
                        moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f)
                    }, color, style = stroke)
                }
                IconKind.SHARE -> {
                    drawPath(Path().apply {
                        moveTo(12f, 3f); lineTo(12f, 15f)
                        moveTo(7f, 8f); lineTo(12f, 3f); lineTo(17f, 8f)
                        moveTo(5f, 14f); lineTo(5f, 20f); lineTo(19f, 20f); lineTo(19f, 14f)
                    }, color, style = stroke)
                }
            }
        }
    }
}

/** Unified 24×24 monoline navigation icons (consistent 1.8f stroke, round caps & joins). */
@Composable
fun NavigationGlyph(page: Page, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        withTransform({ scale(size.width / 24f, size.height / 24f, Offset.Zero) }) {
            val stroke = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (page) {
                Page.HOME -> {
                    drawPath(Path().apply {
                        moveTo(3.5f, 10.5f); lineTo(12f, 3.5f); lineTo(20.5f, 10.5f)
                        moveTo(6f, 9f); lineTo(6f, 20f); lineTo(18f, 20f); lineTo(18f, 9f)
                    }, color, style = stroke)
                }
                Page.FOCUS -> {
                    drawCircle(color, 8f, Offset(12f, 13f), style = stroke)
                    drawPath(Path().apply {
                        moveTo(10f, 2.5f); lineTo(14f, 2.5f)
                        moveTo(12f, 8.5f); lineTo(12f, 13f); lineTo(15f, 15f)
                    }, color, style = stroke)
                }
                Page.CIRCLE -> {
                    drawCircle(color, 3.2f, Offset(9f, 8f), style = stroke)
                    drawPath(Path().apply {
                        moveTo(3.5f, 19.5f)
                        cubicTo(3.5f, 15.5f, 6f, 14f, 9f, 14f)
                        cubicTo(12f, 14f, 14.5f, 15.5f, 14.5f, 19.5f)
                    }, color, style = stroke)
                    drawCircle(color, 2.6f, Offset(16.5f, 9f), style = stroke)
                    drawPath(Path().apply {
                        moveTo(15.5f, 14.3f)
                        cubicTo(18.5f, 14.5f, 20.5f, 16f, 20.5f, 19.5f)
                    }, color, style = stroke)
                }
                Page.RECAP -> {
                    drawRoundRect(color, Offset(4f, 13f), Size(3.5f, 7f), CornerRadius(1.2f), style = stroke)
                    drawRoundRect(color, Offset(10.25f, 8.5f), Size(3.5f, 11.5f), CornerRadius(1.2f), style = stroke)
                    drawRoundRect(color, Offset(16.5f, 4f), Size(3.5f, 16f), CornerRadius(1.2f), style = stroke)
                }
                Page.SETTINGS -> {
                    // Clean horizontal sliders icon (uniform monoline stroke, 100% consistent with other tabs)
                    drawPath(Path().apply {
                        moveTo(4f, 7f); lineTo(10f, 7f); moveTo(14f, 7f); lineTo(20f, 7f)
                        moveTo(4f, 17f); lineTo(10f, 17f); moveTo(14f, 17f); lineTo(20f, 17f)
                    }, color, style = stroke)
                    drawCircle(color, 2.2f, Offset(12f, 7f), style = stroke)
                    drawCircle(color, 2.2f, Offset(12f, 17f), style = stroke)
                }
                else -> Unit
            }
        }
    }
}

/** Original vector portrait drawn in a 120 × 140 coordinate space. */
@Composable
fun SocratesPortrait(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        withTransform({ scale(size.width / 120f, size.height / 140f, Offset.Zero) }) {
            val hair = Color(0xFFE8E1CC)
            val shadowHair = Color(0xFFB8B8A0)
            val skin = Color(0xFFC78959)
            val dark = Color(0xFF0C182B)
            drawPath(Path().apply {
                moveTo(4f, 140f); cubicTo(9f, 112f, 32f, 106f, 60f, 105f)
                cubicTo(91f, 105f, 111f, 117f, 118f, 140f); close()
            }, dark)
            drawPath(Path().apply {
                moveTo(36f, 110f); lineTo(59f, 137f); lineTo(77f, 108f)
                lineTo(67f, 140f); lineTo(46f, 140f); close()
            }, Color(0xFF6385B7))
            drawOval(shadowHair, Offset(22f, 11f), Size(77f, 94f))
            for ((x, y, r) in listOf(
                Triple(30f, 34f, 12f), Triple(38f, 23f, 13f), Triple(52f, 16f, 13f),
                Triple(68f, 16f, 14f), Triple(83f, 22f, 13f), Triple(92f, 35f, 11f),
                Triple(25f, 53f, 10f), Triple(95f, 54f, 9f)
            )) drawCircle(hair, r, Offset(x, y))
            drawOval(skin, Offset(29f, 27f), Size(63f, 78f))
            drawOval(skin, Offset(24f, 56f), Size(12f, 17f))
            drawOval(skin, Offset(87f, 56f), Size(11f, 17f))
            drawPath(Path().apply {
                moveTo(30f, 68f); cubicTo(34f, 78f, 39f, 77f, 44f, 78f)
                cubicTo(51f, 72f, 64f, 72f, 72f, 78f)
                cubicTo(79f, 79f, 85f, 74f, 90f, 67f)
                cubicTo(92f, 95f, 75f, 115f, 60f, 123f)
                cubicTo(43f, 114f, 30f, 94f, 30f, 68f); close()
            }, hair)
            drawPath(Path().apply {
                moveTo(43f, 88f); quadraticTo(52f, 83f, 60f, 86f)
                quadraticTo(69f, 83f, 78f, 88f)
            }, shadowHair, style = Stroke(width = 3f, cap = StrokeCap.Round))
            drawLine(dark, Offset(37f, 48f), Offset(50f, 46f), 3f, StrokeCap.Round)
            drawLine(dark, Offset(69f, 46f), Offset(82f, 48f), 3f, StrokeCap.Round)
            drawCircle(dark, 2.4f, Offset(45f, 57f))
            drawCircle(dark, 2.4f, Offset(76f, 57f))
            drawCircle(dark, 12f, Offset(44f, 57f), style = Stroke(2.4f))
            drawCircle(dark, 12f, Offset(77f, 57f), style = Stroke(2.4f))
            drawLine(dark, Offset(56f, 55f), Offset(65f, 55f), 2f)
            drawLine(Color(0xFF9C6041), Offset(60f, 58f), Offset(57f, 70f), 2f, StrokeCap.Round)
        }
    }
}
