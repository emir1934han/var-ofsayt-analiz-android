package com.example.matchanalyzer

import android.app.Dialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.matchanalyzer.data.VarDatabaseHelper
import com.example.matchanalyzer.model.VarAnalysis
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryActivity : AppCompatActivity() {

    private lateinit var dbHelper: VarDatabaseHelper
    private lateinit var containerHistory: LinearLayout
    private lateinit var txtEmpty: TextView
    private val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
    private var exportBitmap: Bitmap? = null

    private val savePngLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
            val bmp = exportBitmap
            exportBitmap = null
            if (uri == null || bmp == null) return@registerForActivityResult
            val msg = try {
                val saved = contentResolver.openOutputStream(uri)?.use {
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
                } ?: false
                if (saved) "VAR raporu kaydedildi" else "Kaydedilemedi"
            } catch (_: Exception) {
                "Kaydetme sırasında hata oluştu"
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_history)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left + 28, bars.top + 16, bars.right + 28, bars.bottom + 16)
            insets
        }

        dbHelper = VarDatabaseHelper(this)
        containerHistory = findViewById(R.id.containerHistory)
        txtEmpty = findViewById(R.id.txtEmpty)
        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        loadHistory()
    }

    private fun loadHistory() {
        containerHistory.removeAllViews()
        val items = dbHelper.getAll()
        txtEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE

        for (item in items) {
            containerHistory.addView(buildHistoryCard(item))
        }
    }

    private fun buildHistoryCard(item: VarAnalysis): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 20, 24, 20)
            setBackgroundResource(R.drawable.bg_card)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 20 }
            setOnClickListener { openReportViewer(item) }
        }

        val thumbView = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(240, 165).apply { marginEnd = 24 }
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundResource(R.drawable.bg_panel_box)
            setPadding(4, 4, 4, 4)
            decodeThumb(item.reportPath)?.let { setImageBitmap(it) }
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(this@HistoryActivity).apply {
                text = item.verdict
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                setPadding(18, 6, 18, 6)
                background = GradientDrawable().apply {
                    cornerRadius = 14f
                    setColor(if (item.isOffside()) Color.rgb(185, 36, 36) else Color.rgb(28, 132, 68))
                }
            })
            addView(TextView(this@HistoryActivity).apply {
                text = dateFormat.format(Date(item.createdAt))
                textSize = 11f
                setTextColor(Color.parseColor("#94A3B8"))
                setPadding(18, 0, 0, 0)
            })
        }

        val diffText = if (item.isOffside()) "Hücumcu +${item.diffCm} cm önde" else "Savunma ${item.diffCm} cm önde/hizada"

        val rowButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(createButton("Raporu Gör", R.drawable.bg_btn_dark, 1f, 12) { openReportViewer(item) })
            addView(createButton("QR Paylaş", R.drawable.bg_btn_green, 1f, 12) {
                startActivity(Intent(this@HistoryActivity, QRCreateActivity::class.java).apply {
                    putExtra("analysis_id", item.id)
                    putExtra("report_path", item.reportPath)
                    putExtra("report_url", item.reportUrl)
                    putExtra("qr_text", item.toQrSummary())
                })
            })
            addView(createButton("Sil", R.drawable.bg_btn_red, 0.6f, 0) {
                if (item.reportPath.isNotBlank()) File(item.reportPath).delete()
                dbHelper.deleteById(item.id)
                Toast.makeText(this@HistoryActivity, "Kayıt silindi", Toast.LENGTH_SHORT).show()
                loadHistory()
            })
        }

        val infoCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(topRow)
            addView(TextView(this@HistoryActivity).apply {
                text = item.title
                textSize = 16f
                setTextColor(Color.WHITE)
                setTypeface(null, Typeface.BOLD)
                setPadding(0, 10, 0, 4)
            })
            addView(TextView(this@HistoryActivity).apply {
                text = "$diffText  •  ${item.mode}  •  Yön: ${item.attackDirection}"
                textSize = 12f
                setTextColor(Color.parseColor("#CBD5E1"))
                setPadding(0, 0, 0, 14)
            })
            addView(rowButtons)
        }

        card.addView(thumbView)
        card.addView(infoCol)
        return card
    }

    private fun createButton(
        label: String,
        bgRes: Int,
        weight: Float? = null,
        marginEndPx: Int = 0,
        onClick: () -> Unit
    ) = AppCompatButton(this).apply {
        text = label
        setTextColor(Color.WHITE)
        textSize = 12f
        setBackgroundResource(bgRes)
        layoutParams = if (weight != null) {
            LinearLayout.LayoutParams(0, 84, weight).apply { marginEnd = marginEndPx }
        } else {
            setPadding(24, 0, 24, 0)
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, 80).apply { marginEnd = marginEndPx }
        }
        setOnClickListener { onClick() }
    }

    private fun decodeThumb(path: String): Bitmap? {
        val file = File(path)
        if (path.isBlank() || !file.exists()) return null
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun openReportViewer(item: VarAnalysis) {
        val file = File(item.reportPath)
        if (item.reportPath.isBlank() || !file.exists()) {
            Toast.makeText(this, "Bu kayıt için rapor görseli bulunamadı", Toast.LENGTH_SHORT).show()
            return
        }

        val fullBmp = BitmapFactory.decodeFile(file.absolutePath) ?: return
        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 12 }

            addView(TextView(this@HistoryActivity).apply {
                text = "${item.title}  —  ${item.verdict}"
                setTextColor(Color.WHITE)
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(createButton("PNG İndir", R.drawable.bg_btn_green, marginEndPx = 12) {
                exportBitmap = fullBmp
                val stamp = SimpleDateFormat("HHmmss", Locale.getDefault()).format(Date())
                savePngLauncher.launch("var_rapor_$stamp.png")
            })
            addView(createButton("Kapat", R.drawable.bg_btn_red) { dialog.dismiss() })
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F1318"))
            setPadding(24, 16, 24, 16)
            addView(topBar)
            addView(ZoomableImageView(this@HistoryActivity).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
                setImageBitmap(fullBmp)
            })
        }

        dialog.setContentView(root)
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        dialog.show()
    }
}