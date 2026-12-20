package com.example.matchanalyzer

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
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
    private val imageRect = RectF()

    // 4 kalibrasyon noktasi (2 paralel cizgi) + savunmaci + hucumcu
    private val calPoints = mutableListOf<PointF>()
    private var defenderPt: PointF? = null
    private var attackerPt: PointF? = null

    private var attackRight = true
    private var draggingKey: String? = null

    var onStateChanged: ((VarResult) -> Unit)? = null

    private val boxLenM = 16.5f

    private val calLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(185, 0, 230, 140)
        strokeWidth = 5f
        style = Paint.Style.STROKE
    }

    private val defLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(175, 40, 150, 250)
        strokeWidth = 7f
        style = Paint.Style.STROKE
    }

    private val attLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(175, 240, 55, 50)
        strokeWidth = 7f
        style = Paint.Style.STROKE
    }

    private val defGuidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(40, 150, 250)
        strokeWidth = 5f
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
    }

    private val attGuidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(240, 55, 50)
        strokeWidth = 5f
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
    }

    private val pointFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val pointStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        strokeWidth = 4f
        style = Paint.Style.STROKE
    }

    private val emptyTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(180, 188, 200)
        textSize = 42f
        textAlign = Paint.Align.CENTER
    }

    fun setMatchBitmap(bitmap: Bitmap) {
        imageBitmap = bitmap
        clearPoints()
        updateImageRect()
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
        updateImageRect()
    }

    private fun updateImageRect() {
        val bmp = imageBitmap ?: return
        if (width == 0 || height == 0) return

        val scale = min(width.toFloat() / bmp.width, height.toFloat() / bmp.height)
        val drawW = bmp.width * scale
        val drawH = bmp.height * scale
        val left = (width - drawW) / 2f
        val top = (height - drawH) / 2f
        imageRect.set(left, top, left + drawW, top + drawH)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (imageBitmap == null) return false
        val x = event.x.coerceIn(imageRect.left, imageRect.right)
        val y = event.y.coerceIn(imageRect.top, imageRect.bottom)

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                val hit = findNearestPoint(x, y, 48f)
                if (hit != null) {
                    draggingKey = hit
                } else {
                    when {
                        calPoints.size < 4 -> {
                            calPoints.add(PointF(x, y))
                            draggingKey = "cal_${calPoints.lastIndex}"
                        }
                        defenderPt == null -> {
                            defenderPt = PointF(x, y)
                            draggingKey = "def"
                        }
                        attackerPt == null -> {
                            attackerPt = PointF(x, y)
                            draggingKey = "att"
                        }
                    }
                }
                notifyState()
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val key = draggingKey ?: return false
                updatePointByKey(key, x, y)
                notifyState()
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                draggingKey = null
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun findNearestPoint(x: Float, y: Float, threshold: Float): String? {
        val list = mutableListOf<Pair<String, PointF>>()
        attackerPt?.let { list.add("att" to it) }
        defenderPt?.let { list.add("def" to it) }
        calPoints.forEachIndexed { idx, pt -> list.add("cal_$idx" to pt) }

        var bestKey: String? = null
        var bestDist = threshold
        for ((k, pt) in list) {
            val d = hypot(x - pt.x, y - pt.y)
            if (d < bestDist) {
                bestDist = d
                bestKey = k
            }
        }
        return bestKey
    }

    private fun updatePointByKey(key: String, x: Float, y: Float) {
        when {
            key == "def" -> defenderPt = PointF(x, y)
            key == "att" -> attackerPt = PointF(x, y)
            key.startsWith("cal_") -> {
                val idx = key.removePrefix("cal_").toIntOrNull() ?: return
                if (idx in calPoints.indices) calPoints[idx] = PointF(x, y)
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(20, 23, 28))

        val bmp = imageBitmap
        if (bmp == null) {
            canvas.drawText("Analiz icin asagidan mac fotografi secin", width / 2f, height / 2f, emptyTextPaint)
            return
        }

        canvas.drawBitmap(bmp, null, imageRect, null)

        // 1) Saha referans cizgileri
        if (calPoints.size >= 2) {
            canvas.drawLine(calPoints[0].x, calPoints[0].y, calPoints[1].x, calPoints[1].y, calLinePaint)
        }
        if (calPoints.size >= 4) {
            canvas.drawLine(calPoints[2].x, calPoints[2].y, calPoints[3].x, calPoints[3].y, calLinePaint)
        }

        // 2) Once yerdeki ofsayt cizgileri
        if (calPoints.size == 4) {
            val (vp, fallbackDir) = computeVanishingPoint(calPoints[0], calPoints[1], calPoints[2], calPoints[3])
            defenderPt?.let { pt ->
                val dir = if (vp != null) PointF(vp.x - pt.x, vp.y - pt.y) else fallbackDir
                drawInfiniteLineInRect(canvas, pt, dir, defLinePaint)
            }
            attackerPt?.let { pt ->
                val dir = if (vp != null) PointF(vp.x - pt.x, vp.y - pt.y) else fallbackDir
                drawInfiniteLineInRect(canvas, pt, dir, attLinePaint)
            }
        }

        // 3) Referans noktalari
        for (pt in calPoints) {
            drawDot(canvas, pt, Color.rgb(0, 230, 140), 12f)
        }

        // 4) En uste dikey omuz kilavuzlari ve oyuncu noktalari
        defenderPt?.let { pt ->
            val topY = max(imageRect.top, pt.y - 90f)
            canvas.drawLine(pt.x, pt.y, pt.x, topY, defGuidePaint)
            drawDot(canvas, pt, Color.rgb(40, 150, 250), 14f)
        }
        attackerPt?.let { pt ->
            val topY = max(imageRect.top, pt.y - 90f)
            canvas.drawLine(pt.x, pt.y, pt.x, topY, attGuidePaint)
            drawDot(canvas, pt, Color.rgb(240, 55, 50), 14f)
        }
    }

    private fun drawDot(canvas: Canvas, pt: PointF, color: Int, radius: Float) {
        pointFillPaint.color = color
        canvas.drawCircle(pt.x, pt.y, radius, pointFillPaint)
        canvas.drawCircle(pt.x, pt.y, radius, pointStrokePaint)
    }

    private fun drawInfiniteLineInRect(canvas: Canvas, pt: PointF, dir: PointF, paint: Paint) {
        val len = hypot(dir.x, dir.y)
        if (len < 1e-4f) return
        val ux = dir.x / len
        val uy = dir.y / len

        canvas.save()
        canvas.clipRect(imageRect)
        canvas.drawLine(
            pt.x - ux * 3000f, pt.y - uy * 3000f,
            pt.x + ux * 3000f, pt.y + uy * 3000f,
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
        var u2x = v2x / n2
        var u2y = v2y / n2
        val u1x = v1x / n1
        val u1y = v1y / n1
        if (u1x * u2x + u1y * u2y < 0f) {
            u2x = -u2x
            u2y = -u2y
        }
        val avgX = u1x + u2x
        val avgY = u1y + u2y
        val avgN = max(1e-6f, hypot(avgX, avgY))
        val fallback = PointF(avgX / avgN, avgY / avgN)

        // Iki dogrunun kesisimi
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
            imageBitmap == null -> "Fotograf secin"
            calPoints.size == 0 -> "1/6: 1. paralel cizginin basina dokun"
            calPoints.size == 1 -> "2/6: 1. paralel cizginin sonuna dokun"
            calPoints.size == 2 -> "3/6: 2. paralel cizginin basina dokun"
            calPoints.size == 3 -> "4/6: 2. paralel cizginin sonuna dokun"
            defenderPt == null -> "5/6: Savunmaci ayagina dokun (Mavi)"
            attackerPt == null -> "6/6: Hucumcu ayagina dokun (Kirmizi)"
            else -> "Analiz hazir (Noktalari surukleyip duzeltebilirsin)"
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
            val title = if (isOffside) "OFSAYT" else "TEMIZ (OFSAYT YOK)"
            val detail = if (isOffside) "Hucumcu +$diffCm cm onde" else "Savunma $diffCm cm onde/hizada"

            onStateChanged?.invoke(VarResult(step, title, detail, isOffside, true))
        } else {
            onStateChanged?.invoke(
                VarResult(step, "KARAR BEKLENIYOR", "4 referans noktasi + 2 oyuncu secin", null, false)
            )
        }
    }
}