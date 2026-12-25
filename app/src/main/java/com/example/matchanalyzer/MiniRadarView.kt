package com.example.matchanalyzer

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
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
    private val playerLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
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
        val stripeW = w / 10f
        for (i in 0 until 10) {
            canvas.drawRect(i * stripeW, 0f, (i + 1) * stripeW, h, if (i % 2 == 0) stripeLight else stripeDark)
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

        drawSymmetricBoxes(canvas, mx, midY, innerW, innerW * (16.5f / 105f), innerH * (40.32f / 68f))
        drawSymmetricBoxes(canvas, mx, midY, innerW, innerW * (5.5f / 105f), innerH * (18.32f / 68f))

        defNorm?.let { drawPlayer(canvas, it, Color.rgb(45, 155, 250), mx, my, innerW, innerH) }
        attNorm?.let { drawPlayer(canvas, it, Color.rgb(240, 55, 50), mx, my, innerW, innerH) }
    }

    private fun drawSymmetricBoxes(canvas: Canvas, mx: Float, midY: Float, innerW: Float, boxW: Float, boxH: Float) {
        val top = midY - boxH * 0.5f
        canvas.drawRect(mx, top, mx + boxW, top + boxH, linePaint)
        canvas.drawRect(mx + innerW - boxW, top, mx + innerW, top + boxH, linePaint)
    }

    private fun drawPlayer(canvas: Canvas, pt: PointF, color: Int, mx: Float, my: Float, innerW: Float, innerH: Float) {
        val px = mx + pt.x.coerceIn(0.02f, 0.98f) * innerW
        val py = my + pt.y.coerceIn(0.06f, 0.94f) * innerH
        playerLinePaint.color = color
        dotFillPaint.color = color
        canvas.drawLine(px, my, px, my + innerH, playerLinePaint)
        canvas.drawCircle(px, py, 6.5f, dotFillPaint)
        canvas.drawCircle(px, py, 6.5f, dotStrokePaint)
    }
}