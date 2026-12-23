package com.example.matchanalyzer

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

class MiniRadarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var defNorm: PointF? = null
    private var attNorm: PointF? = null

    private val stripeLight = Paint().apply { color = Color.rgb(34, 134, 48) }
    private val stripeDark = Paint().apply { color = Color.rgb(28, 118, 42) }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(230, 240, 245, 240)
        strokeWidth = 2.5f
        style = Paint.Style.STROKE
    }
    private val defLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(45, 155, 250)
        strokeWidth = 3.5f
    }
    private val attLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(240, 55, 50)
        strokeWidth = 3.5f
    }
    private val dotFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val dotStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        strokeWidth = 2f
        style = Paint.Style.STROKE
    }

    fun setPositions(defender: PointF?, attacker: PointF?) {
        defNorm = defender
        attNorm = attacker
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawRadarToCanvas(canvas, width.toFloat(), height.toFloat())
    }

    fun drawRadarToCanvas(canvas: Canvas, w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        val stripeCount = 10
        val stripeW = w / stripeCount
        for (i in 0 until stripeCount) {
            val p = if (i % 2 == 0) stripeLight else stripeDark
            canvas.drawRect(i * stripeW, 0f, (i + 1) * stripeW, h, p)
        }

        val mx = w * 0.045f
        val my = h * 0.065f
        val innerW = w - 2f * mx
        val innerH = h - 2f * my
        val midX = mx + innerW * 0.5f
        val midY = my + innerH * 0.5f

        canvas.drawRect(mx, my, mx + innerW, my + innerH, linePaint)
        canvas.drawLine(midX, my, midX, my + innerH, linePaint)
        canvas.drawCircle(midX, midY, innerH * 0.16f, linePaint)

        val boxW = innerW * (16.5f / 105f)
        val boxH = innerH * (40.32f / 68f)
        val boxTop = midY - boxH * 0.5f
        canvas.drawRect(mx, boxTop, mx + boxW, boxTop + boxH, linePaint)
        canvas.drawRect(mx + innerW - boxW, boxTop, mx + innerW, boxTop + boxH, linePaint)

        val goalW = innerW * (5.5f / 105f)
        val goalH = innerH * (18.32f / 68f)
        val goalTop = midY - goalH * 0.5f
        canvas.drawRect(mx, goalTop, mx + goalW, goalTop + goalH, linePaint)
        canvas.drawRect(mx + innerW - goalW, goalTop, mx + innerW, goalTop + goalH, linePaint)

        defNorm?.let { pt ->
            val dx = mx + pt.x.coerceIn(0.02f, 0.98f) * innerW
            val dy = my + pt.y.coerceIn(0.06f, 0.94f) * innerH
            canvas.drawLine(dx, my, dx, my + innerH, defLinePaint)
            dotFillPaint.color = Color.rgb(45, 155, 250)
            canvas.drawCircle(dx, dy, 6.5f, dotFillPaint)
            canvas.drawCircle(dx, dy, 6.5f, dotStrokePaint)
        }

        attNorm?.let { pt ->
            val ax = mx + pt.x.coerceIn(0.02f, 0.98f) * innerW
            val ay = my + pt.y.coerceIn(0.06f, 0.94f) * innerH
            canvas.drawLine(ax, my, ax, my + innerH, attLinePaint)
            dotFillPaint.color = Color.rgb(240, 55, 50)
            canvas.drawCircle(ax, ay, 6.5f, dotFillPaint)
            canvas.drawCircle(ax, ay, 6.5f, dotStrokePaint)
        }
    }
}