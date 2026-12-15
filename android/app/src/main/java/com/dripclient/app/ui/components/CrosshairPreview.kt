package com.dripclient.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.dripclient.app.domain.CrosshairSpec
import com.dripclient.app.domain.CrosshairStyle
import com.dripclient.app.ui.theme.DripColors

/**
 * Compose rendering of the crosshair, matching `CrosshairView` (overlay) so the preview is honest.
 * Colours and sizes come from the settings; nothing here touches the game.
 */
@Composable
fun CrosshairPreview(
    style: CrosshairStyle,
    sizeDp: Int,
    thicknessDp: Int,
    gapDp: Int,
    colorArgb: Int,
    outline: Boolean,
    opacity: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(140.dp)
            .background(DripColors.Surface, RoundedCornerShape(12.dp))
            .border(1.dp, DripColors.Border, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            drawCrosshair(
                style = style,
                sizePx = sizeDp.dp.toPx(),
                thicknessPx = thicknessDp.dp.toPx(),
                gapPx = gapDp.dp.toPx(),
                color = Color(colorArgb).copy(alpha = CrosshairSpec.clampOpacity(opacity)),
                outline = outline,
                outlineWidthPx = 1.dp.toPx(),
            )
        }
    }
}

fun DrawScope.drawCrosshair(
    style: CrosshairStyle,
    sizePx: Float,
    thicknessPx: Float,
    gapPx: Float,
    color: Color,
    outline: Boolean,
    outlineWidthPx: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val half = sizePx / 2f
    val edgeColor = Color.Black.copy(alpha = color.alpha)
    val gap = if (style == CrosshairStyle.CROSS) 0f else gapPx

    fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
        if (outline) {
            drawLine(
                color = edgeColor,
                start = Offset(x1, y1),
                end = Offset(x2, y2),
                strokeWidth = thicknessPx + 2f * outlineWidthPx,
            )
        }
        drawLine(color = color, start = Offset(x1, y1), end = Offset(x2, y2), strokeWidth = thicknessPx)
    }

    when (style) {
        CrosshairStyle.DOT -> {
            val radius = thicknessPx * 1.5f
            if (outline) {
                drawCircle(edgeColor, radius = radius + outlineWidthPx, center = Offset(cx, cy))
            }
            drawCircle(color, radius = radius, center = Offset(cx, cy))
        }

        CrosshairStyle.CIRCLE -> {
            if (outline) {
                drawCircle(
                    color = edgeColor,
                    radius = half,
                    center = Offset(cx, cy),
                    style = Stroke(width = thicknessPx + 2f * outlineWidthPx),
                )
            }
            drawCircle(color, radius = half, center = Offset(cx, cy), style = Stroke(width = thicknessPx))
        }

        CrosshairStyle.CROSS, CrosshairStyle.CROSS_GAP -> {
            line(cx - half, cy, cx - gap, cy)
            line(cx + gap, cy, cx + half, cy)
            line(cx, cy - half, cx, cy - gap)
            line(cx, cy + gap, cx, cy + half)
        }

        CrosshairStyle.T_SHAPE -> {
            line(cx - half, cy, cx - gap, cy)
            line(cx + gap, cy, cx + half, cy)
            line(cx, cy + gap, cx, cy + half)
        }
    }
}
