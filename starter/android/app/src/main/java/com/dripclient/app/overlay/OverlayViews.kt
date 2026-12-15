package com.dripclient.app.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import kotlin.math.min

/** Purple circular floating button. Plain View: zero cost while idle. */
class BubbleView(context: Context) : View(context) {
    private val d = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB026FF.toInt() }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x66FFFFFF
        strokeWidth = 3f * d
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x55B026FF
        strokeWidth = 6f * d
    }
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        glyph.textSize = min(w, h) * 0.42f
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f - 4f * d
        canvas.drawCircle(cx, cy, r + 2f * d, glow)
        canvas.drawCircle(cx, cy, r, fill)
        canvas.drawCircle(cx, cy, r - 1.5f * d, ring)
        val baseline = cy - (glyph.ascent() + glyph.descent()) / 2f
        canvas.drawText("D", cx, baseline, glyph)
    }
}

enum class CrosshairStyle { DOT, CROSS, CROSS_GAP, CIRCLE, T_SHAPE }

data class CrosshairConfig(
    val style: CrosshairStyle = CrosshairStyle.CROSS_GAP,
    val sizeDp: Int = 32,
    val thicknessDp: Int = 2,
    val gapDp: Int = 4,
    val colorArgb: Int = 0xFFB026FF.toInt(),
    val opacity: Float = 0.8f,      // window alpha; hard-capped at 0.8 by the service
    val offsetXDp: Int = 0,
    val offsetYDp: Int = 0,
    val outline: Boolean = true,
)

/** Crosshair drawn in its own untouchable window. Pre-allocated paints, no allocation in onDraw. */
class CrosshairView(context: Context) : View(context) {
    var config: CrosshairConfig = CrosshairConfig()
        set(value) { field = value; invalidate() }

    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }

    override fun onDraw(canvas: Canvas) {
        val c = config
        val cx = width / 2f
        val cy = height / 2f
        val half = c.sizeDp * d / 2f
        val t = c.thicknessDp * d
        val gap = if (c.style == CrosshairStyle.CROSS) 0f else c.gapDp * d
        paint.color = c.colorArgb
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = t
        edge.style = Paint.Style.STROKE
        edge.strokeWidth = t + 2f * d

        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            if (c.outline) canvas.drawLine(x1, y1, x2, y2, edge)
            canvas.drawLine(x1, y1, x2, y2, paint)
        }

        when (c.style) {
            CrosshairStyle.DOT -> {
                val r = t * 1.5f
                if (c.outline) { edge.style = Paint.Style.FILL; canvas.drawCircle(cx, cy, r + d, edge) }
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, r, paint)
            }
            CrosshairStyle.CIRCLE -> {
                if (c.outline) canvas.drawCircle(cx, cy, half, edge)
                canvas.drawCircle(cx, cy, half, paint)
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
}
