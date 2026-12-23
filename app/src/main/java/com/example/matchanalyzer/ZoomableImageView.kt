package com.example.matchanalyzer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.min

class ZoomableImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var imageBitmap: Bitmap? = null
    private val baseRect = RectF()

    private var zoomScale = 1f
    private var panX = 0f
    private var panY = 0f
    private var lastPanX = 0f
    private var lastPanY = 0f
    private var lastFocusX = 0f
    private var lastFocusY = 0f
    private var isPanning = false

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                lastFocusX = detector.focusX
                lastFocusY = detector.focusY
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val oldScale = zoomScale
                zoomScale = (zoomScale * detector.scaleFactor).coerceIn(1f, 6f)
                val factor = zoomScale / oldScale
                panX = detector.focusX - (lastFocusX - panX) * factor
                panY = detector.focusY - (lastFocusY - panY) * factor
                lastFocusX = detector.focusX
                lastFocusY = detector.focusY
                clampPan()
                invalidate()
                return true
            }
        }
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (zoomScale > 1.05f) {
                    resetZoom()
                } else {
                    val oldScale = zoomScale
                    zoomScale = 2.6f
                    val factor = zoomScale / oldScale
                    panX = e.x - (e.x - panX) * factor
                    panY = e.y - (e.y - panY) * factor
                    clampPan()
                    invalidate()
                }
                return true
            }
        }
    )

    fun setImageBitmap(bitmap: Bitmap) {
        imageBitmap = bitmap
        resetZoom()
        updateBaseRect()
        invalidate()
    }

    fun resetZoom() {
        zoomScale = 1f
        panX = 0f
        panY = 0f
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateBaseRect()
        clampPan()
    }

    private fun updateBaseRect() {
        val bmp = imageBitmap ?: return
        if (width == 0 || height == 0) return
        val scale = min(width.toFloat() / bmp.width, height.toFloat() / bmp.height)
        val drawW = bmp.width * scale
        val drawH = bmp.height * scale
        val left = (width - drawW) / 2f
        val top = (height - drawH) / 2f
        baseRect.set(left, top, left + drawW, top + drawH)
    }

    private fun clampPan() {
        if (zoomScale <= 1f || baseRect.isEmpty) {
            panX = 0f
            panY = 0f
            return
        }
        val minPanX = width - baseRect.right * zoomScale
        val maxPanX = -baseRect.left * zoomScale
        panX = if (minPanX > maxPanX) (minPanX + maxPanX) * 0.5f else panX.coerceIn(minPanX, maxPanX)

        val minPanY = height - baseRect.bottom * zoomScale
        val maxPanY = -baseRect.top * zoomScale
        panY = if (minPanY > maxPanY) (minPanY + maxPanY) * 0.5f else panY.coerceIn(minPanY, maxPanY)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (imageBitmap == null) return false
        gestureDetector.onTouchEvent(event)
        scaleDetector.onTouchEvent(event)

        if (scaleDetector.isInProgress) {
            isPanning = false
            return true
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (zoomScale > 1f) {
                    isPanning = true
                    lastPanX = event.x
                    lastPanY = event.y
                }
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                isPanning = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (isPanning && event.pointerCount == 1) {
                    panX += event.x - lastPanX
                    panY += event.y - lastPanY
                    lastPanX = event.x
                    lastPanY = event.y
                    clampPan()
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isPanning = false
                return true
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(15, 19, 24))
        val bmp = imageBitmap ?: return
        val drawRect = RectF(
            baseRect.left * zoomScale + panX,
            baseRect.top * zoomScale + panY,
            baseRect.right * zoomScale + panX,
            baseRect.bottom * zoomScale + panY
        )
        canvas.drawBitmap(bmp, null, drawRect, null)
    }
}