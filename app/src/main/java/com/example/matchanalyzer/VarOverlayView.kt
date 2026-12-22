package com.example.matchanalyzer

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class VarResult(
    val stepText: String,
    val verdictTitle: String,
    val verdictDetail: String,
    val isOffside: Boolean?,
    val hasResult: Boolean
)

class VarOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var imageBitmap: Bitmap? = null
    private val baseRect = RectF()

    // Yakınlaştırma ve kaydırma değişkenleri
    private var zoomScale = 1f
    private var panX = 0f
    private var panY = 0f
    private var lastPanX = 0f
    private var lastPanY = 0f
    private var isPanning = false

    // Tüm noktalar doğrudan fotoğrafın piksel koordinatında tutulur
    private val calPoints = mutableListOf<PointF>()
    private var defenderPt: PointF? = null
    private var attackerPt: PointF? = null

    private var attackRight = true
    private var draggingKey: String? = null
    private val boxLenM = 16.5f

    var onStateChanged: ((VarResult) -> Unit)? = null

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val oldScale = zoomScale
                zoomScale = (zoomScale * detector.scaleFactor).coerceIn(1f, 5f)
                val factor = zoomScale / oldScale
                panX = detector.focusX - (detector.focusX - panX) * factor
                panY = detector.focusY - (detector.focusY - panY) * factor
                clampPan()
                invalidate()
                return true
            }
        }
    )

    private val calLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(180, 0, 230, 145)
        strokeWidth = 4f
        style = Paint.Style.STROKE
    }

    private val defLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(165, 45, 155, 250)
        strokeWidth = 6f
        style = Paint.Style.STROKE
    }

    private val attLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(165, 240, 55, 50)
        strokeWidth = 6f
        style = Paint.Style.STROKE
    }

    private val defGuidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(45, 155, 250)
        strokeWidth = 4f
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
    }

    private val attGuidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(240, 55, 50)
        strokeWidth = 4f
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
    }

    private val pointFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val pointStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        strokeWidth = 3f
        style = Paint.Style.STROKE
    }

    private val emptyTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(175, 185, 200)
        textSize = 38f
        textAlign = Paint.Align.CENTER
    }

    private val loupeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(0, 230, 145)
        strokeWidth = 4f
        style = Paint.Style.STROKE
    }

    private val crosshairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(200, 0, 255, 150)
        strokeWidth = 2f
    }

    fun setMatchBitmap(bitmap: Bitmap) {
        imageBitmap = bitmap
        resetZoom()
        clearPoints()
        updateBaseRect()
        invalidate()
    }

    fun resetZoom() {
        zoomScale = 1f
        panX = 0f
        panY = 0f
        invalidate()
    }

    fun toggleAttackDirection(): Boolean {
        attackRight = !attackRight
        notifyState()
        invalidate()
        return attackRight
    }

    fun undoLastPoint() {
        when {
            attackerPt != null -> attackerPt = null
            defenderPt != null -> defenderPt = null
            calPoints.isNotEmpty() -> calPoints.removeAt(calPoints.lastIndex)
        }
        notifyState()
        invalidate()
    }

    fun clearPoints() {
        calPoints.clear()
        defenderPt = null
        attackerPt = null
        draggingKey = null
        notifyState()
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
        if (zoomScale <= 1f) {
            panX = 0f
            panY = 0f
            return
        }
        val maxPanX = width * (zoomScale - 1f)
        val maxPanY = height * (zoomScale - 1f)
        panX = panX.coerceIn(-maxPanX, maxPanX * 0.5f)
        panY = panY.coerceIn(-maxPanY, maxPanY * 0.5f)
    }

    // Fotoğraf piksel koordinatı <-> Ekran koordinatı dönüşümleri
    private fun bitmapToScreen(pt: PointF): PointF {
        val bmp = imageBitmap ?: return pt
        val nx = pt.x / bmp.width
        val ny = pt.y / bmp.height
        val bx = baseRect.left + nx * baseRect.width()
        val by = baseRect.top + ny * baseRect.height()
        return PointF(bx * zoomScale + panX, by * zoomScale + panY)
    }

    private fun screenToBitmap(sx: Float, sy: Float): PointF? {
        val bmp = imageBitmap ?: return null
        val bx = (sx - panX) / zoomScale
        val by = (sy - panY) / zoomScale
        if (!baseRect.contains(bx, by)) return null
        val px = ((bx - baseRect.left) / baseRect.width()) * bmp.width
        val py = ((by - baseRect.top) / baseRect.height()) * bmp.height
        return PointF(px.coerceIn(0f, bmp.width.toFloat()), py.coerceIn(0f, bmp.height.toFloat()))
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (imageBitmap == null) return false

        scaleDetector.onTouchEvent(event)
        if (scaleDetector.isInProgress) {
            draggingKey = null
            isPanning = false
            return true
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val hit = findNearestPointOnScreen(event.x, event.y, 52f)
                if (hit != null) {
                    draggingKey = hit
                    isPanning = false
                } else {
                    val bmpPt = screenToBitmap(event.x, event.y)
                    if (bmpPt != null && (calPoints.size < 4 || defenderPt == null || attackerPt == null)) {
                        when {
                            calPoints.size < 4 -> {
                                calPoints.add(bmpPt)
                                draggingKey = "cal_${calPoints.lastIndex}"
                            }
                            defenderPt == null -> {
                                defenderPt = bmpPt
                                draggingKey = "def"
                            }
                            attackerPt == null -> {
                                attackerPt = bmpPt
                                draggingKey = "att"
                            }
                        }
                        notifyState()
                    } else if (zoomScale > 1f) {
                        isPanning = true
                        lastPanX = event.x
                        lastPanY = event.y
                    }
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                draggingKey = null
                isPanning = true
                lastPanX = event.x
                lastPanY = event.y
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (draggingKey != null && event.pointerCount == 1) {
                    val bmpPt = screenToBitmap(event.x, event.y) ?: return true
                    updatePointByKey(draggingKey!!, bmpPt)
                    notifyState()
                    invalidate()
                } else if (isPanning) {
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
                draggingKey = null
                isPanning = false
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun findNearestPointOnScreen(sx: Float, sy: Float, threshold: Float): String? {
        val list = mutableListOf<Pair<String, PointF>>()
        attackerPt?.let { list.add("att" to it) }
        defenderPt?.let { list.add("def" to it) }
        calPoints.forEachIndexed { idx, pt -> list.add("cal_$idx" to pt) }

        var bestKey: String? = null
        var bestDist = threshold
        for ((k, bmpPt) in list) {
            val sp = bitmapToScreen(bmpPt)
            val d = hypot(sx - sp.x, sy - sp.y)
            if (d < bestDist) {
                bestDist = d
                bestKey = k
            }
        }
        return bestKey
    }

    private fun updatePointByKey(key: String, bmpPt: PointF) {
        when {
            key == "def" -> defenderPt = bmpPt
            key == "att" -> attackerPt = bmpPt
            key.startsWith("cal_") -> {
                val idx = key.removePrefix("cal_").toIntOrNull() ?: return
                if (idx in calPoints.indices) calPoints[idx] = bmpPt
            }
        }
    }

    private fun getPointByKey(key: String?): PointF? {
        if (key == null) return null
        return when {
            key == "def" -> defenderPt
            key == "att" -> attackerPt
            key.startsWith("cal_") -> calPoints.getOrNull(key.removePrefix("cal_").toIntOrNull() ?: -1)
            else -> null
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(18, 21, 26))

        val bmp = imageBitmap
        if (bmp == null) {
            canvas.drawText("Başlamak için sağdan 'Fotoğraf Seç' butonuna dokunun", width / 2f, height / 2f, emptyTextPaint)
            return
        }

        // Görüntü alanı (zoom ve pan uygulanmış)
        val drawRect = RectF(
            baseRect.left * zoomScale + panX,
            baseRect.top * zoomScale + panY,
            baseRect.right * zoomScale + panX,
            baseRect.bottom * zoomScale + panY
        )
        canvas.drawBitmap(bmp, null, drawRect, null)

        // 1) Saha referans çizgileri
        if (calPoints.size >= 2) {
            val a = bitmapToScreen(calPoints[0])
            val b = bitmapToScreen(calPoints[1])
            canvas.drawLine(a.x, a.y, b.x, b.y, calLinePaint)
        }
        if (calPoints.size >= 4) {
            val c = bitmapToScreen(calPoints[2])
            val d = bitmapToScreen(calPoints[3])
            canvas.drawLine(c.x, c.y, d.x, d.y, calLinePaint)
        }

        // 2) Önce yerdeki ofsayt çizgileri
        if (calPoints.size == 4) {
            val (vp, fallback) = computeVanishingPoint(calPoints[0], calPoints[1], calPoints[2], calPoints[3])
            defenderPt?.let { pt ->
                val dir = if (vp != null) PointF(vp.x - pt.x, vp.y - pt.y) else fallback
                drawInfiniteLineInRect(canvas, drawRect, pt, dir, defLinePaint)
            }
            attackerPt?.let { pt ->
                val dir = if (vp != null) PointF(vp.x - pt.x, vp.y - pt.y) else fallback
                drawInfiniteLineInRect(canvas, drawRect, pt, dir, attLinePaint)
            }
        }

        // 3) Referans noktaları
        for (pt in calPoints) {
            drawDot(canvas, bitmapToScreen(pt), Color.rgb(0, 230, 145), 10f)
        }

        // 4) En üste dikey omuz kılavuzları ve oyuncu noktaları
        defenderPt?.let { pt ->
            val sp = bitmapToScreen(pt)
            val topY = max(drawRect.top, sp.y - 75f)
            canvas.drawLine(sp.x, sp.y, sp.x, topY, defGuidePaint)
            drawDot(canvas, sp, Color.rgb(45, 155, 250), 12f)
        }
        attackerPt?.let { pt ->
            val sp = bitmapToScreen(pt)
            val topY = max(drawRect.top, sp.y - 75f)
            canvas.drawLine(sp.x, sp.y, sp.x, topY, attGuidePaint)
            drawDot(canvas, sp, Color.rgb(240, 55, 50), 12f)
        }

        // 5) Sürükleme sırasında sol üstte canlı 3x büyüteç
        val activePt = getPointByKey(draggingKey)
        if (activePt != null) {
            drawMagnifier(canvas, bmp, activePt)
        }
    }

    private fun drawMagnifier(canvas: Canvas, bmp: Bitmap, focusBmpPt: PointF) {
        val boxSize = 220f
        val margin = 20f
        val dst = RectF(margin, margin, margin + boxSize, margin + boxSize)

        val halfWin = max(24f, min(bmp.width, bmp.height) * 0.06f)
        val src = Rect(
            (focusBmpPt.x - halfWin).roundToInt().coerceIn(0, bmp.width - 1),
            (focusBmpPt.y - halfWin).roundToInt().coerceIn(0, bmp.height - 1),
            (focusBmpPt.x + halfWin).roundToInt().coerceIn(1, bmp.width),
            (focusBmpPt.y + halfWin).roundToInt().coerceIn(1, bmp.height)
        )

        canvas.drawBitmap(bmp, src, dst, null)
        val cx = dst.centerX()
        val cy = dst.centerY()
        canvas.drawLine(cx, dst.top, cx, dst.bottom, crosshairPaint)
        canvas.drawLine(dst.left, cy, dst.right, cy, crosshairPaint)
        canvas.drawRect(dst, loupeBorderPaint)
    }

    private fun drawDot(canvas: Canvas, pt: PointF, color: Int, radius: Float) {
        pointFillPaint.color = color
        canvas.drawCircle(pt.x, pt.y, radius, pointFillPaint)
        canvas.drawCircle(pt.x, pt.y, radius, pointStrokePaint)
    }

    private fun drawInfiniteLineInRect(canvas: Canvas, clip: RectF, bmpPt: PointF, bmpDir: PointF, paint: Paint) {
        val sp1 = bitmapToScreen(bmpPt)
        val sp2 = bitmapToScreen(PointF(bmpPt.x + bmpDir.x, bmpPt.y + bmpDir.y))
        val dx = sp2.x - sp1.x
        val dy = sp2.y - sp1.y
        val len = hypot(dx, dy)
        if (len < 1e-4f) return
        val ux = dx / len
        val uy = dy / len

        canvas.save()
        canvas.clipRect(clip)
        canvas.drawLine(
            sp1.x - ux * 4000f, sp1.y - uy * 4000f,
            sp1.x + ux * 4000f, sp1.y + uy * 4000f,
            paint
        )
        canvas.restore()
    }

    private fun computeVanishingPoint(
        p1: PointF, p2: PointF, p3: PointF, p4: PointF
    ): Pair<PointF?, PointF> {
        val v1x = p2.x - p1.x
        val v1y = p2.y - p1.y
        val v2x = p4.x - p3.x
        val v2y = p4.y - p3.y

        val n1 = max(1e-6f, hypot(v1x, v1y))
        val n2 = max(1e-6f, hypot(v2x, v2y))
        val u1x = v1x / n1
        val u1y = v1y / n1
        var u2x = v2x / n2
        var u2y = v2y / n2
        if (u1x * u2x + u1y * u2y < 0f) {
            u2x = -u2x
            u2y = -u2y
        }
        val avgX = u1x + u2x
        val avgY = u1y + u2y
        val avgN = max(1e-6f, hypot(avgX, avgY))
        val fallback = PointF(avgX / avgN, avgY / avgN)

        val a1 = p1.y - p2.y
        val b1 = p2.x - p1.x
        val c1 = p1.x * p2.y - p2.x * p1.y

        val a2 = p3.y - p4.y
        val b2 = p4.x - p3.x
        val c2 = p3.x * p4.y - p4.x * p3.y

        val det = a1 * b2 - a2 * b1
        if (abs(det) < 1e-4f) return null to fallback

        val vx = (b1 * c2 - b2 * c1) / det
        val vy = (c1 * a2 - c2 * a1) / det
        if (hypot(vx, vy) > 40000f) return null to fallback

        return PointF(vx, vy) to fallback
    }

    private fun lineXAtY(pt: PointF, dir: PointF, targetY: Float): Float {
        if (abs(dir.y) < 1e-4f) return pt.x
        val t = (targetY - pt.y) / dir.y
        return pt.x + t * dir.x
    }

    private fun notifyState() {
        val step = when {
            imageBitmap == null -> "Fotoğraf seçin"
            calPoints.size == 0 -> "1/6: 1. paralel çizginin başına dokun"
            calPoints.size == 1 -> "2/6: 1. paralel çizginin sonuna dokun"
            calPoints.size == 2 -> "3/6: 2. paralel çizginin başına dokun"
            calPoints.size == 3 -> "4/6: 2. paralel çizginin sonuna dokun"
            defenderPt == null -> "5/6: Savunmacı ayağına dokun (Mavi)"
            attackerPt == null -> "6/6: Hücumcu ayağına dokun (Kırmızı)"
            else -> "Hazır! Noktaları sürükleyerek ince ayar yap"
        }

        if (calPoints.size == 4 && defenderPt != null && attackerPt != null) {
            val def = defenderPt!!
            val att = attackerPt!!
            val (vp, fallback) = computeVanishingPoint(calPoints[0], calPoints[1], calPoints[2], calPoints[3])
            val defDir = if (vp != null) PointF(vp.x - def.x, vp.y - def.y) else fallback
            val attDir = if (vp != null) PointF(vp.x - att.x, vp.y - att.y) else fallback

            val yMid = (def.y + att.y) / 2f
            val xDef = lineXAtY(def, defDir, yMid)
            val xAtt = lineXAtY(att, attDir, yMid)

            val dir1 = PointF(calPoints[1].x - calPoints[0].x, calPoints[1].y - calPoints[0].y)
            val dir2 = PointF(calPoints[3].x - calPoints[2].x, calPoints[3].y - calPoints[2].y)
            val xRef1 = lineXAtY(calPoints[0], dir1, yMid)
            val xRef2 = lineXAtY(calPoints[2], dir2, yMid)
            val spanPx = max(20f, abs(xRef2 - xRef1))

            val pxDiff = if (attackRight) (xAtt - xDef) else (xDef - xAtt)
            val diffM = pxDiff * (boxLenM / spanPx)
            val diffCm = (abs(diffM) * 100f).roundToInt()

            val isOffside = diffM > 0.05f
            val title = if (isOffside) "OFSAYT" else "TEMİZ (OFSAYT YOK)"
            val detail = if (isOffside) "Hücumcu +$diffCm cm önde" else "Savunma $diffCm cm önde/hizada"

            onStateChanged?.invoke(VarResult(step, title, detail, isOffside, true))
        } else {
            onStateChanged?.invoke(
                VarResult(step, "KARAR BEKLENİYOR", "4 saha noktası + 2 oyuncu seçin", null, false)
            )
        }
    }
}