package com.example.matchanalyzer

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class CalibrationMode {
    VP_TWO_LINES,
    BOX_FOUR_CORNERS
}

data class VarResult(
    val stepText: String,
    val verdictTitle: String,
    val verdictDetail: String,
    val isOffside: Boolean?,
    val diffCm: Int,
    val hasResult: Boolean,
    val defNorm: PointF?,
    val attNorm: PointF?,
    val selectedLabel: String,
    val selectedIsPlayer: Boolean,
    val modeLabel: String
)

class VarOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var imageBitmap: Bitmap? = null
    private var grassMaskBitmap: Bitmap? = null
    private var grassTopPx = 0f
    private var grassBotPx = 1f
    private val baseRect = RectF()

    private var zoomScale = 1f
    private var panX = 0f
    private var panY = 0f
    private var lastPanX = 0f
    private var lastPanY = 0f
    private var isPanning = false

    private var lastFocusX = 0f
    private var lastFocusY = 0f
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var hadMultiTouch = false
    private var movedTooMuch = false
    private var pendingNewPoint: PointF? = null
    private var dragOriginPoint: PointF? = null

    private var mode = CalibrationMode.VP_TWO_LINES
    private val calPoints = mutableListOf<PointF>()
    private var defenderPt: PointF? = null
    private var attackerPt: PointF? = null
    private var defDropRatio = 0.08f
    private var attDropRatio = 0.08f

    private var attackRight = true
    private var useGrassMask = true
    private var selectedKey: String? = null
    private var isDraggingPoint = false
    private var showNudgeMagnifier = false
    private val hideMagnifierRunnable = Runnable {
        showNudgeMagnifier = false
        invalidate()
    }

    private var lastDefDir: PointF? = null
    private var lastAttDir: PointF? = null
    private var lastResult: VarResult? = null

    private val boxLenM = 16.5f
    private val boxWidM = 40.32f
    private val pitchLenM = 105.0f
    private val pitchWidM = 68.0f

    var onStateChanged: ((VarResult) -> Unit)? = null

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

    private val calLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(185, 0, 230, 145)
        strokeWidth = 3.5f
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

    private val selectedRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(0, 255, 180)
        strokeWidth = 3.5f
        style = Paint.Style.STROKE
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(0, 255, 165)
        textSize = 24f
        typeface = Typeface.DEFAULT_BOLD
        setShadowLayer(4f, 0f, 0f, Color.BLACK)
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

    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }

    fun hasImage(): Boolean = imageBitmap != null

    fun getCurrentResult(): VarResult? = lastResult

    fun isAttackRight(): Boolean = attackRight

    fun isGrassMaskEnabled(): Boolean = useGrassMask

    fun getMode(): CalibrationMode = mode

    fun setMatchBitmap(bitmap: Bitmap) {
        imageBitmap = bitmap
        buildGrassMask(bitmap)
        resetZoom()
        clearPoints()
        updateBaseRect()
        invalidate()
    }

    fun loadDemoScene() {
        setMatchBitmap(createDemoMatchBitmap())
    }

    fun toggleMode(): CalibrationMode {
        mode = if (mode == CalibrationMode.VP_TWO_LINES) {
            CalibrationMode.BOX_FOUR_CORNERS
        } else {
            CalibrationMode.VP_TWO_LINES
        }
        clearPoints()
        return mode
    }

    fun toggleAttackDirection(): Boolean {
        attackRight = !attackRight
        notifyState()
        invalidate()
        return attackRight
    }

    fun toggleGrassMask(): Boolean {
        useGrassMask = !useGrassMask
        invalidate()
        return useGrassMask
    }

    fun resetZoom() {
        zoomScale = 1f
        panX = 0f
        panY = 0f
        invalidate()
    }

    fun nudgeSelected(dxPx: Float, dyPx: Float) {
        val bmp = imageBitmap ?: return
        val key = selectedKey ?: return
        val cur = getPointByKey(key) ?: return
        val step = max(1f, bmp.width / 700f)
        val nx = (cur.x + dxPx * step).coerceIn(0f, bmp.width.toFloat())
        val ny = (cur.y + dyPx * step).coerceIn(0f, bmp.height.toFloat())
        updatePointByKey(key, PointF(nx, ny))
        triggerNudgeMagnifier()
        notifyState()
        invalidate()
    }

    fun adjustShoulderDrop(delta: Float) {
        when (selectedKey) {
            "def" -> defDropRatio = (defDropRatio + delta).coerceIn(0.02f, 0.25f)
            "att" -> attDropRatio = (attDropRatio + delta).coerceIn(0.02f, 0.25f)
            else -> return
        }
        triggerNudgeMagnifier()
        invalidate()
    }

    private fun triggerNudgeMagnifier() {
        showNudgeMagnifier = true
        removeCallbacks(hideMagnifierRunnable)
        postDelayed(hideMagnifierRunnable, 1600L)
    }

    fun undoLastPoint() {
        isDraggingPoint = false
        when {
            attackerPt != null -> {
                attackerPt = null
                selectedKey = "def"
            }
            defenderPt != null -> {
                defenderPt = null
                selectedKey = if (calPoints.size == 4) "cal_3" else null
            }
            calPoints.isNotEmpty() -> {
                calPoints.removeAt(calPoints.lastIndex)
                selectedKey = if (calPoints.isNotEmpty()) "cal_${calPoints.lastIndex}" else null
            }
        }
        notifyState()
        invalidate()
    }

    fun clearPoints() {
        calPoints.clear()
        defenderPt = null
        attackerPt = null
        selectedKey = null
        isDraggingPoint = false
        lastDefDir = null
        lastAttDir = null
        notifyState()
        invalidate()
    }

    private fun buildGrassMask(bmp: Bitmap) {
        val mw = 180
        val mh = max(1, (mw.toFloat() * bmp.height / bmp.width).roundToInt())
        val small = Bitmap.createScaledBitmap(bmp, mw, mh, true)
        val pixels = IntArray(mw * mh)
        small.getPixels(pixels, 0, mw, 0, 0, mw, mh)
        small.recycle()

        val maskPixels = IntArray(mw * mh)
        val hsv = FloatArray(3)
        var minOverallY = mh
        var maxOverallY = 0
        var greenColumns = 0

        for (x in 0 until mw) {
            var colTop = mh
            var colBot = -1
            var count = 0
            for (y in 0 until mh) {
                val c = pixels[y * mw + x]
                Color.RGBToHSV(Color.red(c), Color.green(c), Color.blue(c), hsv)
                if (hsv[0] in 48f..165f && hsv[1] >= 0.16f && hsv[2] >= 0.14f) {
                    if (y < colTop) colTop = y
                    if (y > colBot) colBot = y
                    count++
                }
            }
            if (count >= 3 && colBot > colTop) {
                greenColumns++
                if (colTop < minOverallY) minOverallY = colTop
                if (colBot > maxOverallY) maxOverallY = colBot
                for (y in colTop..colBot) {
                    maskPixels[y * mw + x] = Color.WHITE
                }
            }
        }

        if (greenColumns > mw * 0.15f && maxOverallY > minOverallY) {
            val mask = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
            mask.setPixels(maskPixels, 0, mw, 0, 0, mw, mh)
            grassMaskBitmap = mask
            grassTopPx = (minOverallY.toFloat() / mh) * bmp.height
            grassBotPx = (maxOverallY.toFloat() / mh) * bmp.height
        } else {
            grassMaskBitmap = null
            grassTopPx = 0f
            grassBotPx = bmp.height.toFloat()
        }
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

    private fun bitmapToScreen(pt: PointF): PointF {
        val bmp = imageBitmap ?: return pt
        val bx = baseRect.left + (pt.x / bmp.width) * baseRect.width()
        val by = baseRect.top + (pt.y / bmp.height) * baseRect.height()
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
            hadMultiTouch = true
            pendingNewPoint = null
            isDraggingPoint = false
            isPanning = false
            return true
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                downTime = event.eventTime
                hadMultiTouch = false
                movedTooMuch = false
                pendingNewPoint = null
                dragOriginPoint = null
                isPanning = false

                val hit = findNearestPointOnScreen(event.x, event.y, 48f)
                if (hit != null) {
                    selectedKey = hit
                    dragOriginPoint = getPointByKey(hit)?.let { PointF(it.x, it.y) }
                    isDraggingPoint = true
                    notifyState()
                } else {
                    isDraggingPoint = false
                    val waitingPoint = calPoints.size < 4 || defenderPt == null || attackerPt == null
                    if (waitingPoint) {
                        pendingNewPoint = screenToBitmap(event.x, event.y)
                    }
                    lastPanX = event.x
                    lastPanY = event.y
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                hadMultiTouch = true
                pendingNewPoint = null
                if (isDraggingPoint && selectedKey != null && dragOriginPoint != null && (event.eventTime - downTime < 250L)) {
                    updatePointByKey(selectedKey!!, dragOriginPoint!!)
                    notifyState()
                }
                isDraggingPoint = false
                isPanning = false
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (hadMultiTouch || event.pointerCount > 1) {
                    pendingNewPoint = null
                    isDraggingPoint = false
                    return true
                }

                val moveDist = hypot(event.x - downX, event.y - downY)
                if (moveDist > 18f) {
                    movedTooMuch = true
                    pendingNewPoint = null
                    if (!isDraggingPoint && zoomScale > 1f) {
                        isPanning = true
                    }
                }

                if (isDraggingPoint && selectedKey != null) {
                    val bmpPt = screenToBitmap(event.x, event.y) ?: return true
                    updatePointByKey(selectedKey!!, bmpPt)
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

            MotionEvent.ACTION_UP -> {
                if (!hadMultiTouch && !movedTooMuch && pendingNewPoint != null) {
                    val bmpPt = pendingNewPoint!!
                    when {
                        calPoints.size < 4 -> {
                            calPoints.add(bmpPt)
                            selectedKey = "cal_${calPoints.lastIndex}"
                        }
                        defenderPt == null -> {
                            defenderPt = bmpPt
                            selectedKey = "def"
                        }
                        attackerPt == null -> {
                            attackerPt = bmpPt
                            selectedKey = "att"
                        }
                    }
                    notifyState()
                }
                pendingNewPoint = null
                dragOriginPoint = null
                isDraggingPoint = false
                isPanning = false
                hadMultiTouch = false
                movedTooMuch = false
                invalidate()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                pendingNewPoint = null
                dragOriginPoint = null
                isDraggingPoint = false
                isPanning = false
                hadMultiTouch = false
                movedTooMuch = false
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

    private fun getSelectedLabel(key: String?): String {
        if (key == null) return "Yok"
        return when {
            key == "def" -> "Savunmacı (Mavi)"
            key == "att" -> "Hücumcu (Kırmızı)"
            key.startsWith("cal_") -> {
                val idx = key.removePrefix("cal_").toIntOrNull() ?: return "Yok"
                val names = if (mode == CalibrationMode.VP_TWO_LINES) {
                    listOf("C1-A", "C1-B", "C2-A", "C2-B")
                } else {
                    listOf("K1", "K2", "K3", "K4")
                }
                names.getOrNull(idx) ?: "Nokta"
            }
            else -> "Yok"
        }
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

        drawScene(canvas, bmp, drawRect, forReport = false)

        val focusPt = getPointByKey(selectedKey)
        if (focusPt != null && (isDraggingPoint || showNudgeMagnifier)) {
            drawMagnifier(canvas, bmp, focusPt)
        }
    }

    private fun drawScene(canvas: Canvas, bmp: Bitmap, drawRect: RectF, forReport: Boolean) {
        canvas.drawBitmap(bmp, null, drawRect, null)

        fun toView(pt: PointF): PointF {
            return PointF(
                drawRect.left + (pt.x / bmp.width) * drawRect.width(),
                drawRect.top + (pt.y / bmp.height) * drawRect.height()
            )
        }

        if (calPoints.size >= 2) {
            calLinePaint.alpha = if (forReport) 95 else 185
            if (mode == CalibrationMode.VP_TWO_LINES) {
                val a = toView(calPoints[0])
                val b = toView(calPoints[1])
                canvas.drawLine(a.x, a.y, b.x, b.y, calLinePaint)
                if (calPoints.size >= 4) {
                    val c = toView(calPoints[2])
                    val d = toView(calPoints[3])
                    canvas.drawLine(c.x, c.y, d.x, d.y, calLinePaint)
                }
            } else {
                val path = Path()
                val first = toView(calPoints[0])
                path.moveTo(first.x, first.y)
                for (i in 1 until calPoints.size) {
                    val p = toView(calPoints[i])
                    path.lineTo(p.x, p.y)
                }
                if (calPoints.size == 4) path.close()
                canvas.drawPath(path, calLinePaint)
            }
        }

        if (calPoints.size == 4) {
            val applyMask = useGrassMask && grassMaskBitmap != null
            val saveCount = if (applyMask) canvas.saveLayer(drawRect, null) else -1

            defenderPt?.let { pt ->
                lastDefDir?.let { dir ->
                    drawInfiniteLine(canvas, drawRect, toView(pt), toView(PointF(pt.x + dir.x, pt.y + dir.y)), defLinePaint)
                }
            }
            attackerPt?.let { pt ->
                lastAttDir?.let { dir ->
                    drawInfiniteLine(canvas, drawRect, toView(pt), toView(PointF(pt.x + dir.x, pt.y + dir.y)), attLinePaint)
                }
            }

            if (applyMask) {
                canvas.drawBitmap(grassMaskBitmap!!, null, drawRect, maskPaint)
                canvas.restoreToCount(saveCount)
            }
        }

        if (!forReport) {
            val names = if (mode == CalibrationMode.VP_TWO_LINES) {
                listOf("C1-A", "C1-B", "C2-A", "C2-B")
            } else {
                listOf("K1", "K2", "K3", "K4")
            }
            calPoints.forEachIndexed { idx, pt ->
                val sp = toView(pt)
                drawDot(canvas, sp, Color.rgb(0, 230, 145), 9f, selectedKey == "cal_$idx")
                canvas.drawText(names[idx], sp.x + 12f, sp.y - 10f, labelPaint)
            }
        }

        defenderPt?.let { pt ->
            val sp = toView(pt)
            val dropH = drawRect.height() * defDropRatio
            val topY = max(drawRect.top, sp.y - dropH)
            canvas.drawLine(sp.x, sp.y, sp.x, topY, defGuidePaint)
            pointFillPaint.color = Color.rgb(45, 155, 250)
            canvas.drawCircle(sp.x, topY, 5f, pointFillPaint)
            drawDot(canvas, sp, Color.rgb(45, 155, 250), 10f, !forReport && selectedKey == "def")
        }

        attackerPt?.let { pt ->
            val sp = toView(pt)
            val dropH = drawRect.height() * attDropRatio
            val topY = max(drawRect.top, sp.y - dropH)
            canvas.drawLine(sp.x, sp.y, sp.x, topY, attGuidePaint)
            pointFillPaint.color = Color.rgb(240, 55, 50)
            canvas.drawCircle(sp.x, topY, 5f, pointFillPaint)
            drawDot(canvas, sp, Color.rgb(240, 55, 50), 10f, !forReport && selectedKey == "att")
        }
    }

    private fun drawMagnifier(canvas: Canvas, bmp: Bitmap, focusBmpPt: PointF) {
        val boxSize = min(width, height) * 0.34f
        val margin = 18f
        val activeScreen = bitmapToScreen(focusBmpPt)
        val placeRight = activeScreen.x < width * 0.45f && activeScreen.y < height * 0.55f
        val left = if (placeRight) width - boxSize - margin else margin
        val dst = RectF(left, margin, left + boxSize, margin + boxSize)

        drawZoomCrop(canvas, bmp, focusBmpPt, dst, showCrosshair = true)
        canvas.drawRect(dst, loupeBorderPaint)
    }

    private fun drawZoomCrop(canvas: Canvas, bmp: Bitmap, focusBmpPt: PointF, dst: RectF, showCrosshair: Boolean) {
        val halfWin = max(26f, min(bmp.width, bmp.height) * 0.065f)
        val leftSrc = (focusBmpPt.x - halfWin).coerceIn(0f, max(0f, bmp.width - 2f * halfWin))
        val topSrc = (focusBmpPt.y - halfWin).coerceIn(0f, max(0f, bmp.height - 2f * halfWin))
        val srcRect = Rect(
            leftSrc.roundToInt(),
            topSrc.roundToInt(),
            min(bmp.width, (leftSrc + 2f * halfWin).roundToInt()),
            min(bmp.height, (topSrc + 2f * halfWin).roundToInt())
        )

        canvas.save()
        canvas.clipRect(dst)
        canvas.drawBitmap(bmp, srcRect, dst, null)

        val scaleX = dst.width() / max(1f, srcRect.width().toFloat())
        val scaleY = dst.height() / max(1f, srcRect.height().toFloat())
        fun toLocal(p: PointF): PointF = PointF(
            dst.left + (p.x - srcRect.left) * scaleX,
            dst.top + (p.y - srcRect.top) * scaleY
        )

        if (calPoints.size == 4) {
            defenderPt?.let { pt ->
                lastDefDir?.let { dir ->
                    drawInfiniteLine(canvas, dst, toLocal(pt), toLocal(PointF(pt.x + dir.x, pt.y + dir.y)), defLinePaint)
                }
            }
            attackerPt?.let { pt ->
                lastAttDir?.let { dir ->
                    drawInfiniteLine(canvas, dst, toLocal(pt), toLocal(PointF(pt.x + dir.x, pt.y + dir.y)), attLinePaint)
                }
            }
        }

        defenderPt?.let { pt ->
            val lp = toLocal(pt)
            val drop = bmp.height * defDropRatio * scaleY
            canvas.drawLine(lp.x, lp.y, lp.x, lp.y - drop, defGuidePaint)
            drawDot(canvas, lp, Color.rgb(45, 155, 250), 6f, false)
        }
        attackerPt?.let { pt ->
            val lp = toLocal(pt)
            val drop = bmp.height * attDropRatio * scaleY
            canvas.drawLine(lp.x, lp.y, lp.x, lp.y - drop, attGuidePaint)
            drawDot(canvas, lp, Color.rgb(240, 55, 50), 6f, false)
        }

        if (showCrosshair) {
            val fp = toLocal(focusBmpPt)
            canvas.drawLine(fp.x, dst.top, fp.x, dst.bottom, crosshairPaint)
            canvas.drawLine(dst.left, fp.y, dst.right, fp.y, crosshairPaint)
            canvas.drawCircle(fp.x, fp.y, 12f, crosshairPaint)
        }
        canvas.restore()
    }

    private fun drawDot(canvas: Canvas, pt: PointF, color: Int, radius: Float, selected: Boolean) {
        pointFillPaint.color = color
        canvas.drawCircle(pt.x, pt.y, radius, pointFillPaint)
        canvas.drawCircle(pt.x, pt.y, radius, pointStrokePaint)
        if (selected) {
            canvas.drawCircle(pt.x, pt.y, radius + 6f, selectedRingPaint)
        }
    }

    private fun drawInfiniteLine(canvas: Canvas, clip: RectF, p1: PointF, p2: PointF, paint: Paint) {
        val dx = p2.x - p1.x
        val dy = p2.y - p1.y
        val len = hypot(dx, dy)
        if (len < 1e-4f) return
        val ux = dx / len
        val uy = dy / len

        canvas.save()
        canvas.clipRect(clip)
        canvas.drawLine(
            p1.x - ux * 4500f, p1.y - uy * 4500f,
            p1.x + ux * 4500f, p1.y + uy * 4500f,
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
        if (hypot(vx, vy) > 50000f) return null to fallback

        return PointF(vx, vy) to fallback
    }

    private fun lineXAtY(pt: PointF, dir: PointF, targetY: Float): Float {
        if (abs(dir.y) < 1e-4f) return pt.x
        return pt.x + ((targetY - pt.y) / dir.y) * dir.x
    }

    private fun notifyState() {
        val modeLabel = if (mode == CalibrationMode.VP_TWO_LINES) "2 Çizgi (Ufuk Noktası)" else "4 Köşe (Homography)"
        val step = when {
            imageBitmap == null -> "Fotoğraf yükleyin veya demo açın"
            mode == CalibrationMode.VP_TWO_LINES && calPoints.size == 0 -> "1/6: 1. paralel çizginin başına dokun"
            mode == CalibrationMode.VP_TWO_LINES && calPoints.size == 1 -> "2/6: 1. paralel çizginin sonuna dokun"
            mode == CalibrationMode.VP_TWO_LINES && calPoints.size == 2 -> "3/6: 2. paralel çizginin başına dokun"
            mode == CalibrationMode.VP_TWO_LINES && calPoints.size == 3 -> "4/6: 2. paralel çizginin sonuna dokun"
            mode == CalibrationMode.BOX_FOUR_CORNERS && calPoints.size == 0 -> "1/6: Ceza sahası SOL-ÜST köşe"
            mode == CalibrationMode.BOX_FOUR_CORNERS && calPoints.size == 1 -> "2/6: Ceza sahası SAĞ-ÜST köşe"
            mode == CalibrationMode.BOX_FOUR_CORNERS && calPoints.size == 2 -> "3/6: Ceza sahası SAĞ-ALT köşe"
            mode == CalibrationMode.BOX_FOUR_CORNERS && calPoints.size == 3 -> "4/6: Ceza sahası SOL-ALT köşe"
            defenderPt == null -> "5/6: Savunmacı ayağına dokun (Mavi)"
            attackerPt == null -> "6/6: Hücumcu ayağına dokun (Kırmızı)"
            else -> "Hazır! Noktayı seçip ince ayar yapabilirsin"
        }

        lastDefDir = null
        lastAttDir = null
        var defNorm: PointF? = null
        var attNorm: PointF? = null
        var verdictTitle = "KARAR BEKLENİYOR"
        var verdictDetail = "4 saha noktası + 2 oyuncu seçin"
        var isOffside: Boolean? = null
        var diffCm = 0
        var hasResult = false

        if (calPoints.size == 4) {
            if (mode == CalibrationMode.VP_TWO_LINES) {
                val (vp, fallback) = computeVanishingPoint(calPoints[0], calPoints[1], calPoints[2], calPoints[3])
                fun getDir(p: PointF) = if (vp != null) PointF(vp.x - p.x, vp.y - p.y) else fallback

                val dir1 = PointF(calPoints[1].x - calPoints[0].x, calPoints[1].y - calPoints[0].y)
                val dir2 = PointF(calPoints[3].x - calPoints[2].x, calPoints[3].y - calPoints[2].y)
                val gSpan = max(20f, grassBotPx - grassTopPx)

                fun toRadar(pt: PointF, ptDir: PointF, refY: Float): Triple<PointF, Float, Float> {
                    val xp = lineXAtY(pt, ptDir, refY)
                    val xr1 = lineXAtY(calPoints[0], dir1, refY)
                    val xr2 = lineXAtY(calPoints[2], dir2, refY)
                    val xLeft = min(xr1, xr2)
                    val xRight = max(xr1, xr2)
                    val spanPx = max(15f, xRight - xLeft)
                    val u = (xp - xLeft) / spanPx
                    val pitchX = if (attackRight) (pitchLenM - boxLenM) + u * boxLenM else u * boxLenM
                    val nx = (pitchX / pitchLenM).coerceIn(0.02f, 0.98f)
                    val ny = ((pt.y - grassTopPx) / gSpan).coerceIn(0.08f, 0.92f)
                    return Triple(PointF(nx, ny), xp, spanPx)
                }

                defenderPt?.let { lastDefDir = getDir(it) }
                attackerPt?.let { lastAttDir = getDir(it) }

                if (defenderPt != null && attackerPt != null && lastDefDir != null && lastAttDir != null) {
                    val yMid = (defenderPt!!.y + attackerPt!!.y) * 0.5f
                    val (dN, xDef, spanPx) = toRadar(defenderPt!!, lastDefDir!!, yMid)
                    val (aN, xAtt, _) = toRadar(attackerPt!!, lastAttDir!!, yMid)
                    defNorm = dN
                    attNorm = aN

                    val pxDiff = if (attackRight) (xAtt - xDef) else (xDef - xAtt)
                    val diffM = pxDiff * (boxLenM / spanPx)
                    diffCm = (abs(diffM) * 100f).roundToInt()
                    hasResult = true
                    isOffside = diffM > 0.05f
                    verdictTitle = if (isOffside) "OFSAYT" else "TEMİZ (OFSAYT YOK)"
                    verdictDetail = if (isOffside) "Hücumcu +$diffCm cm önde" else "Savunma $diffCm cm önde/hizada"
                } else {
                    defenderPt?.let { pt ->
                        lastDefDir?.let { d -> defNorm = toRadar(pt, d, pt.y).first }
                    }
                    attackerPt?.let { pt ->
                        lastAttDir?.let { d -> attNorm = toRadar(pt, d, pt.y).first }
                    }
                }
            } else {
                val src = floatArrayOf(
                    calPoints[0].x, calPoints[0].y,
                    calPoints[1].x, calPoints[1].y,
                    calPoints[2].x, calPoints[2].y,
                    calPoints[3].x, calPoints[3].y
                )
                val dst = floatArrayOf(
                    0f, 0f,
                    boxLenM, 0f,
                    boxLenM, boxWidM,
                    0f, boxWidM
                )
                val hMatrix = Matrix()
                val hInvMatrix = Matrix()
                if (hMatrix.setPolyToPoly(src, 0, dst, 0, 4) && hMatrix.invert(hInvMatrix)) {
                    fun toWorld(pt: PointF): PointF {
                        val arr = floatArrayOf(pt.x, pt.y)
                        hMatrix.mapPoints(arr)
                        return PointF(arr[0], arr[1])
                    }
                    fun toPixel(wPt: PointF): PointF {
                        val arr = floatArrayOf(wPt.x, wPt.y)
                        hInvMatrix.mapPoints(arr)
                        return PointF(arr[0], arr[1])
                    }
                    fun toRadar(xm: Float, ym: Float): PointF {
                        val pxM = if (attackRight) (pitchLenM - boxLenM) + xm else xm
                        val pyM = (pitchWidM - boxWidM) * 0.5f + ym
                        return PointF((pxM / pitchLenM).coerceIn(0.02f, 0.98f), (pyM / pitchWidM).coerceIn(0.06f, 0.94f))
                    }

                    var defWorld: PointF? = null
                    var attWorld: PointF? = null

                    defenderPt?.let { pt ->
                        val w = toWorld(pt)
                        defWorld = w
                        val stepY = if (w.y < boxWidM * 0.5f) 4f else -4f
                        val other = toPixel(PointF(w.x, w.y + stepY))
                        lastDefDir = PointF(other.x - pt.x, other.y - pt.y)
                        defNorm = toRadar(w.x, w.y)
                    }

                    attackerPt?.let { pt ->
                        val w = toWorld(pt)
                        attWorld = w
                        val stepY = if (w.y < boxWidM * 0.5f) 4f else -4f
                        val other = toPixel(PointF(w.x, w.y + stepY))
                        lastAttDir = PointF(other.x - pt.x, other.y - pt.y)
                        attNorm = toRadar(w.x, w.y)
                    }

                    if (defWorld != null && attWorld != null) {
                        val diffM = if (attackRight) (attWorld!!.x - defWorld!!.x) else (defWorld!!.x - attWorld!!.x)
                        diffCm = (abs(diffM) * 100f).roundToInt()
                        hasResult = true
                        isOffside = diffM > 0.05f
                        verdictTitle = if (isOffside) "OFSAYT" else "TEMİZ (OFSAYT YOK)"
                        verdictDetail = if (isOffside) "Hücumcu +$diffCm cm önde" else "Savunma $diffCm cm önde/hizada"
                    }
                }
            }
        }

        val result = VarResult(
            stepText = step,
            verdictTitle = verdictTitle,
            verdictDetail = verdictDetail,
            isOffside = isOffside,
            diffCm = diffCm,
            hasResult = hasResult,
            defNorm = defNorm,
            attNorm = attNorm,
            selectedLabel = getSelectedLabel(selectedKey),
            selectedIsPlayer = selectedKey == "def" || selectedKey == "att",
            modeLabel = modeLabel
        )
        lastResult = result
        onStateChanged?.invoke(result)
    }

    fun renderReportBitmap(radarView: MiniRadarView): Bitmap? {
        val bmp = imageBitmap ?: return null
        val res = lastResult ?: return null

        val repW = 1200
        val repH = 820
        val report = Bitmap.createBitmap(repW, repH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(report)
        canvas.drawColor(Color.rgb(18, 22, 28))

        val topMaxW = repW - 48f
        val topMaxH = 530f
        val scale = min(topMaxW / bmp.width, topMaxH / bmp.height)
        val nw = bmp.width * scale
        val nh = bmp.height * scale
        val ox = (repW - nw) * 0.5f
        val oy = 18f + (topMaxH - nh) * 0.5f
        val topRect = RectF(ox, oy, ox + nw, oy + nh)

        drawScene(canvas, bmp, topRect, forReport = true)

        val borderPaint = Paint().apply {
            color = Color.rgb(75, 85, 102)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRect(topRect, borderPaint)

        val y0 = 574f
        val defRect = RectF(24f, y0, 209f, y0 + 185f)
        val attRect = RectF(230f, y0, 415f, y0 + 185f)
        val radarRect = RectF(438f, y0, 758f, y0 + 185f)

        defenderPt?.let { drawZoomCrop(canvas, bmp, it, defRect, showCrosshair = false) }
        attackerPt?.let { drawZoomCrop(canvas, bmp, it, attRect, showCrosshair = false) }

        val defBoxBorder = Paint(borderPaint).apply { color = Color.rgb(45, 155, 250); strokeWidth = 3f }
        val attBoxBorder = Paint(borderPaint).apply { color = Color.rgb(240, 55, 50); strokeWidth = 3f }
        canvas.drawRect(defRect, defBoxBorder)
        canvas.drawRect(attRect, attBoxBorder)

        canvas.save()
        canvas.translate(radarRect.left, radarRect.top)
        radarView.drawRadarToCanvas(canvas, radarRect.width(), radarRect.height())
        canvas.restore()
        canvas.drawRect(radarRect, borderPaint)

        val labelSmall = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(210, 218, 230)
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText("SAVUNMACI YAKIN", 28f, y0 + 212f, labelSmall)
        canvas.drawText("HÜCUMCU YAKIN", 242f, y0 + 212f, labelSmall)
        canvas.drawText("2D KONUM RADARI", 510f, y0 + 212f, labelSmall)

        val cardRect = RectF(782f, y0, repW - 24f, y0 + 84f)
        val cardFill = Paint().apply {
            color = when (res.isOffside) {
                true -> Color.rgb(195, 42, 42)
                false -> Color.rgb(34, 142, 72)
                null -> Color.rgb(55, 62, 75)
            }
        }
        canvas.drawRoundRect(cardRect, 10f, 10f, cardFill)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(235, 240, 248)
            textSize = 19f
        }
        canvas.drawText(res.verdictTitle, cardRect.left + 16f, cardRect.top + 36f, titlePaint)
        canvas.drawText(res.verdictDetail, cardRect.left + 16f, cardRect.top + 66f, subPaint)

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(195, 204, 218)
            textSize = 18f
        }
        val dateText = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date())
        canvas.drawText("Yöntem : ${res.modeLabel}", 788f, y0 + 122f, metaPaint)
        canvas.drawText("Yön    : ${if (attackRight) "Sağa" else "Sola"}", 788f, y0 + 152f, metaPaint)
        canvas.drawText("Tarih  : $dateText", 788f, y0 + 182f, metaPaint)

        return report
    }

    private fun createDemoMatchBitmap(): Bitmap {
        val topW = 800
        val topH = 600
        val top = Bitmap.createBitmap(topW, topH, Bitmap.Config.ARGB_8888)
        val tc = Canvas(top)

        val light = Paint().apply { color = Color.rgb(44, 138, 48) }
        val dark = Paint().apply { color = Color.rgb(38, 124, 42) }
        for (i in 0 until 10) {
            tc.drawRect(i * 80f, 0f, (i + 1) * 80f, topH.toFloat(), if (i % 2 == 0) light else dark)
        }

        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = 6f
            style = Paint.Style.STROKE
        }
        tc.drawRect(140f, 80f, 680f, 520f, line)
        tc.drawRect(500f, 195f, 680f, 405f, line)
        tc.drawLine(680f, 0f, 680f, topH.toFloat(), line)
        tc.drawArc(RectF(55f, 215f, 225f, 385f), 125f, 110f, false, line)

        val outW = 920
        val outH = 620
        val warped = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val wc = Canvas(warped)
        wc.drawColor(Color.rgb(28, 34, 42))

        val m = Matrix()
        val src = floatArrayOf(0f, 0f, topW.toFloat(), 0f, topW.toFloat(), topH.toFloat(), 0f, topH.toFloat())
        val dst = floatArrayOf(175f, 115f, 765f, 130f, 910f, 595f, 15f, 570f)
        m.setPolyToPoly(src, 0, dst, 0, 4)
        wc.drawBitmap(top, m, Paint(Paint.FILTER_BITMAP_FLAG))
        top.recycle()

        val standPaint = Paint().apply { color = Color.rgb(30, 35, 45) }
        wc.drawRect(0f, 0f, outW.toFloat(), 104f, standPaint)

        fun drawPlayer(fx: Float, fy: Float, jerseyColor: Int, tag: String) {
            val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(22, 60, 24) }
            val leg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = 5f }
            val jersey = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = jerseyColor }
            val head = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(235, 205, 185) }
            val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
            }
            wc.drawOval(RectF(fx - 14f, fy - 5f, fx + 14f, fy + 6f), shadow)
            wc.drawLine(fx - 5f, fy, fx - 4f, fy - 24f, leg)
            wc.drawLine(fx + 5f, fy, fx + 4f, fy - 24f, leg)
            wc.drawRect(fx - 11f, fy - 54f, fx + 11f, fy - 22f, jersey)
            wc.drawCircle(fx, fy - 64f, 9f, head)
            wc.drawText(tag, fx, fy - 80f, txt)
        }

        drawPlayer(435f, 355f, Color.rgb(35, 115, 225), "SAVUNMA")
        drawPlayer(470f, 280f, Color.rgb(225, 45, 45), "HÜCUM")

        return warped
    }
}