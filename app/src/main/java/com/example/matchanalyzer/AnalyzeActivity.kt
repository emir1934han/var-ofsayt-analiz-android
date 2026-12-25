package com.example.matchanalyzer

import android.app.AlertDialog
import android.app.Dialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.example.matchanalyzer.data.VarDatabaseHelper
import com.example.matchanalyzer.model.VarAnalysis
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    private lateinit var dbHelper: VarDatabaseHelper

    private var pendingReportBitmap: Bitmap? = null
    private var activeQuizList = listOf<Pair<Int, Boolean>>()
    private var quizIndex = 0
    private var quizScore = 0

    private val quizCatalog = listOf(
        "oyun_1" to false,
        "oyun_2" to false,
        "oyun_3" to false,
        "oyun_4" to true,
        "oyun_5" to true,
        "oyun_6" to false,
        "oyun_7" to true,
        "oyun_8" to false,
        "oyun_9" to true,
        "oyun_10" to false
    )

    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) loadBitmapFromUri(uri)
        }

    private val saveReportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
            val bmp = pendingReportBitmap
            pendingReportBitmap = null
            if (uri == null || bmp == null) return@registerForActivityResult
            val msg = try {
                val saved = contentResolver.openOutputStream(uri)?.use {
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
                } ?: false
                if (saved) "VAR raporu kaydedildi" else "Rapor kaydedilemedi"
            } catch (_: Exception) {
                "Kaydetme sırasında hata oluştu"
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_analyze)

        dbHelper = VarDatabaseHelper(this)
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

        val btnToggleMode = findViewById<Button>(R.id.btnToggleMode)
        val btnDirection = findViewById<Button>(R.id.btnDirection)
        val btnGrassMask = findViewById<Button>(R.id.btnGrassMask)

        findViewById<Button>(R.id.btnWelcomeUpload).setOnClickListener { pickImageLauncher.launch("image/*") }
        findViewById<Button>(R.id.btnWelcomeDemo).setOnClickListener {
            varOverlayView.loadDemoScene()
            layoutWelcome.visibility = View.GONE
        }
        findViewById<Button>(R.id.btnBackAnalyze).setOnClickListener { finish() }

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
            btnGrassMask.setTextColor(Color.parseColor(if (enabled) "#00E676" else "#94A3B8"))
        }

        findViewById<Button>(R.id.btnResetZoom).setOnClickListener { varOverlayView.resetZoom() }
        findViewById<Button>(R.id.btnUndo).setOnClickListener { varOverlayView.undoLastPoint() }
        findViewById<Button>(R.id.btnReset).setOnClickListener { varOverlayView.clearPoints() }
        findViewById<Button>(R.id.btnPickPhoto).setOnClickListener { pickImageLauncher.launch("image/*") }
        findViewById<Button>(R.id.btnSaveAnalysis).setOnClickListener { openSaveDialog() }
        findViewById<Button>(R.id.btnExportReport).setOnClickListener { exportReportPng() }
        findViewById<Button>(R.id.btnGuessOffside).setOnClickListener { submitGameGuess(true) }
        findViewById<Button>(R.id.btnGuessOnside).setOnClickListener { submitGameGuess(false) }

        varOverlayView.onStateChanged = { result ->
            tvModeBadge.text = "Mod: ${result.modeLabel}"
            tvStep.text = result.stepText
            tvVerdictTitle.text = result.verdictTitle
            tvVerdictDetail.text = result.verdictDetail
            tvSelectedPoint.text = "Seçili Nokta: ${result.selectedLabel}"
            miniRadarView.setPositions(result.defNorm, result.attNorm)
            layoutVerdict.background = GradientDrawable().apply {
                cornerRadius = 20f
                setColor(
                    when (result.isOffside) {
                        true -> Color.rgb(185, 36, 36)
                        false -> Color.rgb(28, 132, 68)
                        null -> Color.rgb(33, 41, 54)
                    }
                )
            }
        }

        if (intent.getBooleanExtra("game_mode", false)) {
            layoutWelcome.visibility = View.GONE
            findViewById<LinearLayout>(R.id.layoutNormalActions).visibility = View.GONE
            findViewById<LinearLayout>(R.id.layoutGameActions).visibility = View.VISIBLE
            tvGameStatus.visibility = View.VISIBLE
            startNewGame()
        }
    }

    private fun exportReportPng() {
        val res = varOverlayView.getCurrentResult()
        if (!varOverlayView.hasImage() || res == null || !res.hasResult) {
            Toast.makeText(this, "Rapor için önce 6 noktayı tamamlayın", Toast.LENGTH_SHORT).show()
            return
        }
        pendingReportBitmap = varOverlayView.renderReportBitmap(miniRadarView)
        val stamp = SimpleDateFormat("HHmmss", Locale.getDefault()).format(Date())
        saveReportLauncher.launch("var_rapor_$stamp.png")
    }

    private fun startNewGame() {
        val loaded = quizCatalog.mapNotNull { (name, offside) ->
            val resId = resources.getIdentifier(name, "drawable", packageName)
            if (resId != 0) resId to offside else null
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
            BitmapFactory.decodeResource(resources, resId)?.let { varOverlayView.setMatchBitmap(it) }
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
            onPrimary = {
                if (hasNext) {
                    quizIndex++
                    loadCurrentQuizQuestion()
                } else {
                    showGameFinishedDialog()
                }
            }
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
        secondaryText: String? = null,
        onPrimary: () -> Unit,
        onSecondary: (() -> Unit)? = null
    ) {
        val dialog = Dialog(this).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(R.layout.dialog_game_result)
            setCancelable(false)
            window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window?.setLayout((resources.displayMetrics.density * 400).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        dialog.findViewById<TextView>(R.id.tvDialogBadge).apply {
            text = badgeText
            background = GradientDrawable().apply {
                cornerRadius = 40f
                setColor(badgeColor)
            }
        }
        dialog.findViewById<TextView>(R.id.tvDialogTitle).text = title
        dialog.findViewById<TextView>(R.id.tvDialogMainInfo).apply {
            text = mainInfo
            setTextColor(mainInfoColor)
        }
        dialog.findViewById<TextView>(R.id.tvDialogSubInfo).text = subInfo

        dialog.findViewById<Button>(R.id.btnDialogPrimary).apply {
            text = primaryText
            setOnClickListener {
                dialog.dismiss()
                onPrimary()
            }
        }

        val btnSecondary = dialog.findViewById<Button>(R.id.btnDialogSecondary)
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
            val file = File(File(filesDir, "reports").apply { mkdirs() }, "var_rapor_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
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
                dbHelper.insert(
                    VarAnalysis(
                        title = title,
                        verdict = res.verdictTitle,
                        diffCm = res.diffCm,
                        mode = res.modeLabel,
                        attackDirection = if (varOverlayView.isAttackRight()) "Sağa" else "Sola",
                        reportPath = saveReportToInternalStorage()
                    )
                )
                Toast.makeText(this, "Analiz ve rapor görseli kaydedildi", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun loadBitmapFromUri(uri: Uri) {
        try {
            val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            if (bmp != null) {
                varOverlayView.setMatchBitmap(bmp)
                layoutWelcome.visibility = View.GONE
            } else {
                Toast.makeText(this, "Fotoğraf okunamadı", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Hata: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}