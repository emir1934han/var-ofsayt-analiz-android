package com.example.matchanalyzer

import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.view.ViewGroup
import android.view.Window
import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.example.matchanalyzer.data.MatchDatabaseHelper
import com.example.matchanalyzer.model.MatchAnalysis
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class QuizQuestion(
    val drawableName: String,
    val isOffside: Boolean
)

class AnalyzeActivity : AppCompatActivity() {

    private lateinit var varOverlayView: VarOverlayView
    private lateinit var miniRadarView: MiniRadarView
    private lateinit var layoutWelcome: LinearLayout
    private lateinit var tvModeBadge: TextView
    private lateinit var tvGameStatus: TextView
    private lateinit var tvStep: TextView
    private lateinit var layoutVerdict: LinearLayout
    private lateinit var tvVerdictTitle: TextView
    private lateinit var tvVerdictDetail: TextView
    private lateinit var tvSelectedPoint: TextView
    private lateinit var btnToggleMode: Button
    private lateinit var btnDirection: Button
    private lateinit var btnGrassMask: Button
    private lateinit var dbHelper: MatchDatabaseHelper

    private var pendingReportBitmap: Bitmap? = null

    private var isGameMode = false
    private val quizCatalog = listOf(
        QuizQuestion("oyun_1", false),
        QuizQuestion("oyun_2", false),
        QuizQuestion("oyun_3", false),
        QuizQuestion("oyun_4", true),
        QuizQuestion("oyun_5", true),
        QuizQuestion("oyun_6", false),
        QuizQuestion("oyun_7", true),
        QuizQuestion("oyun_8", false),
        QuizQuestion("oyun_9", true),
        QuizQuestion("oyun_10", false)
    )
    private var activeQuizList = listOf<Pair<Int, Boolean>>()
    private var quizIndex = 0
    private var quizScore = 0

    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                loadBitmapFromUri(uri)
            }
        }

    private val saveReportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri: Uri? ->
            val bmp = pendingReportBitmap
            if (uri != null && bmp != null) {
                try {
                    val saved = contentResolver.openOutputStream(uri)?.use {
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
                    } ?: false
                    val msg = if (saved) "VAR raporu kaydedildi" else "Rapor kaydedilemedi"
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                } catch (_: Exception) {
                    Toast.makeText(this, "Kaydetme sırasında hata oluştu", Toast.LENGTH_SHORT).show()
                }
            }
            pendingReportBitmap = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_analyze)

        dbHelper = MatchDatabaseHelper(this)
        isGameMode = intent.getBooleanExtra("game_mode", false)

        varOverlayView = findViewById(R.id.varOverlayView)
        miniRadarView = findViewById(R.id.miniRadarView)
        layoutWelcome = findViewById(R.id.layoutWelcome)
        tvModeBadge = findViewById(R.id.tvModeBadge)
        tvGameStatus = findViewById(R.id.tvGameStatus)
        tvStep = findViewById(R.id.tvStep)
        layoutVerdict = findViewById(R.id.layoutVerdict)
        tvVerdictTitle = findViewById(R.id.tvVerdictTitle)
        tvVerdictDetail = findViewById(R.id.tvVerdictDetail)
        tvSelectedPoint = findViewById(R.id.tvSelectedPoint)
        btnToggleMode = findViewById(R.id.btnToggleMode)
        btnDirection = findViewById(R.id.btnDirection)
        btnGrassMask = findViewById(R.id.btnGrassMask)

        val layoutNormalActions = findViewById<LinearLayout>(R.id.layoutNormalActions)
        val layoutGameActions = findViewById<LinearLayout>(R.id.layoutGameActions)

        findViewById<Button>(R.id.btnWelcomeUpload).setOnClickListener {
            pickImageLauncher.launch("image/*")
        }
        findViewById<Button>(R.id.btnWelcomeDemo).setOnClickListener {
            varOverlayView.loadDemoScene()
            layoutWelcome.visibility = View.GONE
        }
        findViewById<Button>(R.id.btnBackAnalyze).setOnClickListener {
            finish()
        }

        findViewById<Button>(R.id.btnNudgeLeft).setOnClickListener { varOverlayView.nudgeSelected(-1f, 0f) }
        findViewById<Button>(R.id.btnNudgeRight).setOnClickListener { varOverlayView.nudgeSelected(1f, 0f) }
        findViewById<Button>(R.id.btnNudgeUp).setOnClickListener { varOverlayView.nudgeSelected(0f, -1f) }
        findViewById<Button>(R.id.btnNudgeDown).setOnClickListener { varOverlayView.nudgeSelected(0f, 1f) }

        findViewById<Button>(R.id.btnShoulderUp).setOnClickListener { varOverlayView.adjustShoulderDrop(0.015f) }
        findViewById<Button>(R.id.btnShoulderDown).setOnClickListener { varOverlayView.adjustShoulderDrop(-0.015f) }

        btnToggleMode.setOnClickListener {
            val m = varOverlayView.toggleMode()
            btnToggleMode.text = if (m == CalibrationMode.VP_TWO_LINES) "Mod: 2 Çizgi" else "Mod: 4 Köşe"
        }

        btnDirection.setOnClickListener {
            val isRight = varOverlayView.toggleAttackDirection()
            btnDirection.text = if (isRight) "Yön: Sağ" else "Yön: Sol"
        }

        btnGrassMask.setOnClickListener {
            val enabled = varOverlayView.toggleGrassMask()
            btnGrassMask.text = if (enabled) "Çim: Açık" else "Çim: Kapalı"
            btnGrassMask.setTextColor(if (enabled) Color.parseColor("#00E676") else Color.parseColor("#94A3B8"))
        }

        findViewById<Button>(R.id.btnResetZoom).setOnClickListener { varOverlayView.resetZoom() }
        findViewById<Button>(R.id.btnUndo).setOnClickListener { varOverlayView.undoLastPoint() }
        findViewById<Button>(R.id.btnReset).setOnClickListener { varOverlayView.clearPoints() }
        findViewById<Button>(R.id.btnPickPhoto).setOnClickListener { pickImageLauncher.launch("image/*") }

        findViewById<Button>(R.id.btnSaveAnalysis).setOnClickListener {
            openSaveDialog()
        }

        findViewById<Button>(R.id.btnExportReport).setOnClickListener {
            val res = varOverlayView.getCurrentResult()
            if (!varOverlayView.hasImage() || res == null || !res.hasResult) {
                Toast.makeText(this, "Rapor için önce 6 noktayı tamamlayın", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            pendingReportBitmap = varOverlayView.renderReportBitmap(miniRadarView)
            val stamp = SimpleDateFormat("HHmmss", Locale.getDefault()).format(Date())
            saveReportLauncher.launch("var_rapor_$stamp.png")
        }

        findViewById<Button>(R.id.btnGuessOffside).setOnClickListener {
            submitGameGuess(true)
        }
        findViewById<Button>(R.id.btnGuessOnside).setOnClickListener {
            submitGameGuess(false)
        }

        varOverlayView.onStateChanged = { result ->
            tvModeBadge.text = "Mod: ${result.modeLabel}"
            tvStep.text = result.stepText
            tvVerdictTitle.text = result.verdictTitle
            tvVerdictDetail.text = result.verdictDetail
            tvSelectedPoint.text = "Seçili Nokta: ${result.selectedLabel}"
            miniRadarView.setPositions(result.defNorm, result.attNorm)

            val bg = GradientDrawable().apply {
                cornerRadius = 20f
                setColor(
                    when (result.isOffside) {
                        true -> Color.rgb(185, 36, 36)
                        false -> Color.rgb(28, 132, 68)
                        null -> Color.rgb(33, 41, 54)
                    }
                )
            }
            layoutVerdict.background = bg
        }

        if (isGameMode) {
            layoutWelcome.visibility = View.GONE
            layoutNormalActions.visibility = View.GONE
            layoutGameActions.visibility = View.VISIBLE
            tvGameStatus.visibility = View.VISIBLE
            startNewGame()
        }
    }

    private fun startNewGame() {
        val loaded = quizCatalog.mapNotNull { q ->
            val resId = resources.getIdentifier(q.drawableName, "drawable", packageName)
            if (resId != 0) resId to q.isOffside else null
        }

        activeQuizList = if (loaded.isNotEmpty()) {
            loaded.shuffled().take(10)
        } else {
            Toast.makeText(this, "res/drawable içine oyun_1..oyun_10 ekleyin (Demo açıldı)", Toast.LENGTH_LONG).show()
            listOf(0 to true)
        }

        quizIndex = 0
        quizScore = 0
        loadCurrentQuizQuestion()
    }

    private fun loadCurrentQuizQuestion() {
        if (quizIndex >= activeQuizList.size) return
        val (resId, _) = activeQuizList[quizIndex]
        tvGameStatus.text = "Soru: ${quizIndex + 1}/${activeQuizList.size}  |  Doğru: $quizScore"

        if (resId == 0) {
            varOverlayView.loadDemoScene()
        } else {
            val bmp = BitmapFactory.decodeResource(resources, resId)
            if (bmp != null) {
                varOverlayView.setMatchBitmap(bmp)
            }
        }
    }

    private fun submitGameGuess(guessedOffside: Boolean) {
        if (quizIndex >= activeQuizList.size) return
        val (_, realOffside) = activeQuizList[quizIndex]
        val isCorrect = guessedOffside == realOffside
        if (isCorrect) quizScore++

        tvGameStatus.text = "Soru: ${quizIndex + 1}/${activeQuizList.size}  |  Doğru: $quizScore"

        val realText = if (realOffside) "OFSAYT" else "OFSAYT DEĞİL"
        val hasNext = quizIndex + 1 < activeQuizList.size

        showModernGameDialog(
            badgeText = if (isCorrect) "DOĞRU TAHMİN" else "YANLIŞ TAHMİN",
            badgeColor = if (isCorrect) Color.rgb(30, 142, 78) else Color.rgb(185, 36, 36),
            title = if (isCorrect) "Tebrikler, Bildiniz!" else "Yanlış Tahmin!",
            mainInfo = "Gerçek Karar: $realText",
            mainInfoColor = if (realOffside) Color.rgb(248, 113, 113) else Color.rgb(0, 230, 118),
            subInfo = "Mevcut Skor: $quizScore / ${quizIndex + 1}",
            primaryText = if (hasNext) "Sonraki Pozisyon" else "Sonucu Gör",
            secondaryText = null,
            onPrimary = {
                if (hasNext) {
                    quizIndex++
                    loadCurrentQuizQuestion()
                } else {
                    showGameFinishedDialog()
                }
            },
            onSecondary = null
        )
    }

    private fun showGameFinishedDialog() {
        val total = activeQuizList.size
        val rate = if (total > 0) (quizScore * 100) / total else 0
        val title = when {
            rate >= 80 -> "Harika Hakemlik!"
            rate >= 50 -> "İyi Performans!"
            else -> "Oyun Tamamlandı"
        }

        showModernGameDialog(
            badgeText = "OYUN BİTTİ",
            badgeColor = Color.rgb(2, 132, 199),
            title = title,
            mainInfo = "Skor: $quizScore / $total  (%$rate)",
            mainInfoColor = Color.rgb(56, 189, 248),
            subInfo = "Toplam $total pozisyondan $quizScore doğru tahmin yaptınız.",
            primaryText = "Tekrar Oyna",
            secondaryText = "Ana Menü",
            onPrimary = { startNewGame() },
            onSecondary = { finish() }
        )
    }

    private fun showModernGameDialog(
        badgeText: String,
        badgeColor: Int,
        title: String,
        mainInfo: String,
        mainInfoColor: Int,
        subInfo: String,
        primaryText: String,
        secondaryText: String?,
        onPrimary: () -> Unit,
        onSecondary: (() -> Unit)?
    ) {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.setCancelable(false)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val widthPx = (resources.displayMetrics.density * 400).toInt()
        dialog.window?.setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT)

        val tvBadge = dialog.findViewById<TextView>(R.id.tvDialogBadge)
        val tvTitle = dialog.findViewById<TextView>(R.id.tvDialogTitle)
        val tvMainInfo = dialog.findViewById<TextView>(R.id.tvDialogMainInfo)
        val tvSubInfo = dialog.findViewById<TextView>(R.id.tvDialogSubInfo)
        val btnPrimary = dialog.findViewById<Button>(R.id.btnDialogPrimary)
        val btnSecondary = dialog.findViewById<Button>(R.id.btnDialogSecondary)

        tvBadge.text = badgeText
        tvBadge.background = GradientDrawable().apply {
            cornerRadius = 40f
            setColor(badgeColor)
        }

        tvTitle.text = title
        tvMainInfo.text = mainInfo
        tvMainInfo.setTextColor(mainInfoColor)
        tvSubInfo.text = subInfo

        btnPrimary.text = primaryText
        btnPrimary.setOnClickListener {
            dialog.dismiss()
            onPrimary()
        }

        if (secondaryText != null && onSecondary != null) {
            btnSecondary.visibility = View.VISIBLE
            btnSecondary.text = secondaryText
            btnSecondary.setOnClickListener {
                dialog.dismiss()
                onSecondary()
            }
        } else {
            btnSecondary.visibility = View.GONE
        }

        dialog.show()
    }

    private fun saveReportToInternalStorage(): String {
        val bmp = varOverlayView.renderReportBitmap(miniRadarView) ?: return ""
        return try {
            val dir = File(filesDir, "reports").apply { mkdirs() }
            val file = File(dir, "var_rapor_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bmp.recycle()
            file.absolutePath
        } catch (_: Exception) {
            ""
        }
    }

    private fun openSaveDialog() {
        val res = varOverlayView.getCurrentResult()
        if (res == null || !res.hasResult) {
            Toast.makeText(this, "Kaydetmek için önce analizi tamamlayın", Toast.LENGTH_SHORT).show()
            return
        }

        val input = EditText(this).apply {
            hint = "Örn: GS - FB 64. dk"
            setPadding(40, 28, 40, 28)
        }

        AlertDialog.Builder(this)
            .setTitle("VAR Analizini Kaydet")
            .setMessage("${res.verdictTitle} — ${res.verdictDetail}")
            .setView(input)
            .setPositiveButton("Kaydet") { _, _ ->
                val title = input.text.toString().trim().ifEmpty { "VAR Pozisyon Analizi" }
                val reportPath = saveReportToInternalStorage()
                val record = MatchAnalysis(
                    title = title,
                    verdict = res.verdictTitle,
                    diffCm = res.diffCm,
                    mode = res.modeLabel,
                    attackDirection = if (varOverlayView.isAttackRight()) "Sağa" else "Sola",
                    reportPath = reportPath
                )
                dbHelper.insert(record)
                Toast.makeText(this, "Analiz ve rapor görseli kaydedildi", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun loadBitmapFromUri(uri: Uri) {
        try {
            contentResolver.openInputStream(uri)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream)
                if (bmp != null) {
                    varOverlayView.setMatchBitmap(bmp)
                    layoutWelcome.visibility = View.GONE
                } else {
                    Toast.makeText(this, "Fotoğraf okunamadı", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Hata: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}