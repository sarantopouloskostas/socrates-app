package com.socrates.focus.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import java.util.Locale

/**
 * Consistent 24×24 monoline outline icons (1.8f stroke, round caps/joins) for all apps,
 * including custom app names (uniform generic app-window icon instead of mismatched text glyphs).
 */
@Composable
fun AppGlyph(name: String) {
    val key = name.lowercase(Locale.ROOT)
    val glyphColor = Navy
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Pale),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(22.dp)) {
            withTransform({ scale(size.width / 24f, size.height / 24f, Offset.Zero) }) {
                val stroke = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                when (key) {
                    "instagram" -> {
                        drawRoundRect(glyphColor, Offset(3.5f, 3.5f), Size(17f, 17f), CornerRadius(5f), style = stroke)
                        drawCircle(glyphColor, 3.8f, Offset(12f, 12f), style = stroke)
                        drawCircle(glyphColor, 1f, Offset(16.8f, 7.2f))
                    }
                    "youtube" -> {
                        drawRoundRect(glyphColor, Offset(2.5f, 5.5f), Size(19f, 13f), CornerRadius(4f), style = stroke)
                        drawPath(Path().apply {
                            moveTo(10f, 9f); lineTo(15.5f, 12f); lineTo(10f, 15f); close()
                        }, glyphColor, style = stroke)
                    }
                    "tiktok" -> {
                        drawPath(Path().apply {
                            moveTo(13.5f, 4f); lineTo(13.5f, 15.5f)
                            cubicTo(13.5f, 20f, 6.5f, 20.5f, 6.5f, 15.5f)
                            cubicTo(6.5f, 12f, 9.5f, 11f, 11f, 12f)
                            moveTo(13.5f, 4f); cubicTo(14.5f, 7.5f, 17f, 8.5f, 19.5f, 8.5f)
                        }, glyphColor, style = stroke)
                    }
                    "facebook" -> {
                        drawRoundRect(glyphColor, Offset(3.5f, 3.5f), Size(17f, 17f), CornerRadius(4.5f), style = stroke)
                        drawPath(Path().apply {
                            moveTo(13f, 20.5f); lineTo(13f, 10.5f)
                            cubicTo(13f, 8.5f, 14f, 8f, 16f, 8f)
                            moveTo(10f, 13f); lineTo(15.5f, 13f)
                        }, glyphColor, style = stroke)
                    }
                    "whatsapp" -> {
                        drawPath(Path().apply {
                            moveTo(4.5f, 19.5f); lineTo(6f, 15.8f)
                            cubicTo(2.5f, 9.5f, 7f, 4f, 12.2f, 4f)
                            cubicTo(18f, 4f, 21f, 9.2f, 19.5f, 14.8f)
                            cubicTo(18.2f, 19.2f, 12.5f, 20.8f, 8.2f, 18.4f)
                            close()
                        }, glyphColor, style = stroke)
                        drawPath(Path().apply {
                            moveTo(9.5f, 9.5f); cubicTo(9.5f, 12.8f, 11.8f, 14.8f, 14.8f, 14.8f)
                        }, glyphColor, style = stroke)
                    }
                    "netflix" -> {
                        drawRoundRect(glyphColor, Offset(3.5f, 3.5f), Size(17f, 17f), CornerRadius(4.5f), style = stroke)
                        drawPath(Path().apply {
                            moveTo(8.5f, 17f); lineTo(8.5f, 7f); lineTo(15.5f, 17f); lineTo(15.5f, 7f)
                        }, glyphColor, style = stroke)
                    }
                    else -> {
                        // Consistent monoline mobile app tile icon for custom apps
                        drawRoundRect(glyphColor, Offset(4f, 4f), Size(16f, 16f), CornerRadius(4f), style = stroke)
                        drawPath(Path().apply {
                            moveTo(4f, 9f); lineTo(20f, 9f)
                            moveTo(8f, 6.5f); lineTo(8.1f, 6.5f)
                        }, glyphColor, style = stroke)
                    }
                }
            }
        }
    }
}
