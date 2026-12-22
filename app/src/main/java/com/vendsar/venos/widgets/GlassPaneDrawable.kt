package com.vendsar.venos.widgets

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * A glass pane for the Home widgets, which are Android views: [fill], a [sheen] of white light along the top,
 * and an edge in the vertical gradient [edge] (see GlassStyle.edgeStops), which GradientDrawable cannot draw.
 */
internal class GlassPaneDrawable(
    fill: Color,
    private val radius: Float,
    private val edgeWidth: Float,
    private val edge: List<Pair<Float, Color>>,
    private val sheen: Float,
) : Drawable() {
    private val fillAlpha = (fill.alpha * 255).toInt()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill.toArgb() }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = edgeWidth
    }
    private val pane = RectF()
    private val rim = RectF()

    override fun onBoundsChange(bounds: Rect) {
        pane.set(bounds)
        rim.set(pane)
        rim.inset(edgeWidth / 2f, edgeWidth / 2f)
        val top = pane.top
        edgePaint.shader = LinearGradient(
            0f, top, 0f, pane.bottom,
            edge.map { it.second.toArgb() }.toIntArray(), edge.map { it.first }.toFloatArray(), Shader.TileMode.CLAMP,
        )
        sheenPaint.shader = if (sheen > 0f) LinearGradient(
            0f, top, 0f, top + pane.height() * .55f,
            Color.White.copy(alpha = sheen).toArgb(), Color.Transparent.toArgb(), Shader.TileMode.CLAMP,
        ) else null
    }

    override fun draw(canvas: Canvas) {
        canvas.drawRoundRect(pane, radius, radius, fillPaint)
        if (sheenPaint.shader != null) canvas.drawRoundRect(pane, radius, radius, sheenPaint)
        val inner = (radius - edgeWidth / 2f).coerceAtLeast(0f)
        canvas.drawRoundRect(rim, inner, inner, edgePaint)
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = fillAlpha * alpha / 255
        sheenPaint.alpha = alpha
        edgePaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        sheenPaint.colorFilter = colorFilter
        edgePaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun getOutline(outline: Outline) {
        outline.setRoundRect(bounds, radius)
    }
}
