package com.example.matchanalyzer

import android.app.Dialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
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
import com.example.matchanalyzer.data.MatchDatabaseHelper
import com.example.matchanalyzer.model.MatchAnalysis
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryActivity : AppCompatActivity() {

    private lateinit var dbHelper: MatchDatabaseHelper
    private lateinit var containerHistory: LinearLayout
    private lateinit var txtEmpty: TextView
    private val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())

    private var exportBitmap: Bitmap? = null

    private val savePngLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri: Uri? ->
            val bmp = exportBitmap
            if (uri != null && bmp != null) {
                try {
                    val saved = contentResolver.openOutputStream(uri)?.use {
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
                    } ?: false
                    val msg = if (saved) "VAR raporu kaydedildi" else "Kaydedilemedi"
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                } catch (_: Exception) {
                    Toast.makeText(this, "Kaydetme sırasında hata oluştu", Toast.LENGTH_SHORT).show()
                }
            }
            exportBitmap = null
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

        dbHelper = MatchDatabaseHelper(this)
        containerHistory = findViewById(R.id.containerHistory)
        txtEmpty = findViewById(R.id.txtEmpty)

        findViewById<Button>(R.id.btnBack).setOnClickListener {
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        loadHistory()
    }

    private fun loadHistory() {
        containerHistory.removeAllViews()
        val items = dbHelper.getAll()

        if (items.isEmpty()) {
            txtEmpty.visibility = View.VISIBLE
            return
        }
        txtEmpty.visibility = View.GONE

        for (item in items) {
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
            }
            val thumbBmp = decodeThumb(item.reportPath)
            if (thumbBmp != null) {
                thumbView.setImageBitmap(thumbBmp)
            }

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val topRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val badge = TextView(this).apply {
                text = item.verdict
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                setPadding(18, 6, 18, 6)
                background = GradientDrawable().apply {
                    cornerRadius = 14f
                    setColor(if (item.isOffside()) Color.rgb(185, 36, 36) else Color.rgb(28, 132, 68))
                }
            }

            val tvDate = TextView(this).apply {
                text = dateFormat.format(Date(item.createdAt))
                textSize = 11f
                setTextColor(Color.parseColor("#94A3B8"))
                setPadding(18, 0, 0, 0)
            }

            topRow.addView(badge)
            topRow.addView(tvDate)

            val tvTitle = TextView(this).apply {
                text = item.title
                textSize = 16f
                setTextColor(Color.WHITE)
                setTypeface(null, Typeface.BOLD)
                setPadding(0, 10, 0, 4)
            }

            val diffText = if (item.isOffside()) {
                "Hücumcu +${item.diffCm} cm önde"
            } else {
                "Savunma ${item.diffCm} cm önde/hizada"
            }

            val tvDetails = TextView(this).apply {
                text = "$diffText  •  ${item.mode}  •  Yön: ${item.attackDirection}"
                textSize = 12f
                setTextColor(Color.parseColor("#CBD5E1"))
                setPadding(0, 0, 0, 14)
            }

            val rowButtons = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            val btnView = AppCompatButton(this).apply {
                text = "Raporu Gör"
                setTextColor(Color.WHITE)
                textSize = 12f
                setBackgroundResource(R.drawable.bg_btn_dark)
                layoutParams = LinearLayout.LayoutParams(0, 84, 1f).apply { marginEnd = 12 }
                setOnClickListener { openReportViewer(item) }
            }

            val btnQr = AppCompatButton(this).apply {
                text = "QR Paylaş"
                setTextColor(Color.WHITE)
                textSize = 12f
                setBackgroundResource(R.drawable.bg_btn_green)
                layoutParams = LinearLayout.LayoutParams(0, 84, 1f).apply { marginEnd = 12 }
                setOnClickListener {
                    val intent = Intent(this@HistoryActivity, QRCreateActivity::class.java).apply {
                        putExtra("analysis_id", item.id)
                        putExtra("report_path", item.reportPath)
                        putExtra("report_url", item.reportUrl)
                        putExtra("qr_text", item.toQrSummary())
                    }
                    startActivity(intent)
                }
            }

            val btnDelete = AppCompatButton(this).apply {
                text = "Sil"
                setTextColor(Color.WHITE)
                textSize = 12f
                setBackgroundResource(R.drawable.bg_btn_red)
                layoutParams = LinearLayout.LayoutParams(0, 84, 0.6f)
                setOnClickListener {
                    if (item.reportPath.isNotBlank()) {
                        File(item.reportPath).delete()
                    }
                    dbHelper.deleteById(item.id)
                    Toast.makeText(this@HistoryActivity, "Kayıt silindi", Toast.LENGTH_SHORT).show()
                    loadHistory()
                }
            }

            rowButtons.addView(btnView)
            rowButtons.addView(btnQr)
            rowButtons.addView(btnDelete)

            infoCol.addView(topRow)
            infoCol.addView(tvTitle)
            infoCol.addView(tvDetails)
            infoCol.addView(rowButtons)

            card.addView(thumbView)
            card.addView(infoCol)
            containerHistory.addView(card)
        }
    }

    private fun decodeThumb(path: String): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun openReportViewer(item: MatchAnalysis) {
        val file = File(item.reportPath)
        if (item.reportPath.isBlank() || !file.exists()) {
            Toast.makeText(this, "Bu kayıt için rapor görseli bulunamadı", Toast.LENGTH_SHORT).show()
            return
        }

        val fullBmp = BitmapFactory.decodeFile(file.absolutePath) ?: return
        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F1318"))
            setPadding(24, 16, 24, 16)
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 12 }
        }

        val tvHeader = TextView(this).apply {
            text = "${item.title}  —  ${item.verdict}"
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val btnDownload = AppCompatButton(this).apply {
            text = "PNG İndir"
            setTextColor(Color.WHITE)
            textSize = 12f
            setBackgroundResource(R.drawable.bg_btn_green)
            setPadding(24, 0, 24, 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                80
            ).apply { marginEnd = 12 }
            setOnClickListener {
                exportBitmap = fullBmp
                val stamp = SimpleDateFormat("HHmmss", Locale.getDefault()).format(Date())
                savePngLauncher.launch("var_rapor_$stamp.png")
            }
        }

        val btnClose = AppCompatButton(this).apply {
            text = "Kapat"
            setTextColor(Color.WHITE)
            textSize = 12f
            setBackgroundResource(R.drawable.bg_btn_red)
            setPadding(24, 0, 24, 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, 80)
            setOnClickListener { dialog.dismiss() }
        }

        topBar.addView(tvHeader)
        topBar.addView(btnDownload)
        topBar.addView(btnClose)

        val imgView = ZoomableImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setImageBitmap(fullBmp)
        }

        root.addView(topBar)
        root.addView(imgView)
        dialog.setContentView(root)
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        dialog.show()
    }
}