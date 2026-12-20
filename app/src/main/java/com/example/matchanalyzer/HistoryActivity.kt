package com.example.matchanalyzer

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.matchanalyzer.data.MatchDatabaseHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryActivity : AppCompatActivity() {

    private lateinit var dbHelper: MatchDatabaseHelper
    private lateinit var containerHistory: LinearLayout
    private lateinit var txtEmpty: TextView
    private val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_history)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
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
                orientation = LinearLayout.VERTICAL
                setPadding(32, 24, 32, 24)
                setBackgroundColor(Color.parseColor("#14000000"))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 24 }
            }

            val tvTitle = TextView(this).apply {
                text = "${item.title}  •  ${dateFormat.format(Date(item.createdAt))}"
                textSize = 16f
                setTypeface(null, android.graphics.Typeface.BOLD)
            }

            val tvStats = TextView(this).apply {
                text = String.format(
                    Locale.US,
                    "Max Şut: %.1f km/s | Max Oyuncu: %.1f km/s\nOrt. Hız: %.1f km/s | Takım A: %d - Takım B: %d",
                    item.maxShotSpeedKmh,
                    item.maxPlayerSpeedKmh,
                    item.avgPlayerSpeedKmh,
                    item.teamACount,
                    item.teamBCount
                )
                setPadding(0, 8, 0, 16)
            }

            val rowButtons = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            val btnQr = Button(this).apply {
                text = "QR Paylaş"
                setOnClickListener {
                    val intent = Intent(this@HistoryActivity, QRCreateActivity::class.java)
                    intent.putExtra("qr_text", item.toQrSummary())
                    startActivity(intent)
                }
            }

            val btnDelete = Button(this).apply {
                text = "Sil"
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = 16 }
                setOnClickListener {
                    dbHelper.deleteById(item.id)
                    Toast.makeText(this@HistoryActivity, "Kayıt silindi", Toast.LENGTH_SHORT).show()
                    loadHistory()
                }
            }

            rowButtons.addView(btnQr)
            rowButtons.addView(btnDelete)
            card.addView(tvTitle)
            card.addView(tvStats)
            card.addView(rowButtons)
            containerHistory.addView(card)
        }
    }
}