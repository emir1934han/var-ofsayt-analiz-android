package com.example.matchanalyzer

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.net.HttpURLConnection
import java.net.URL

class QRReadActivity : AppCompatActivity() {

    private lateinit var txtScanResult: TextView
    private lateinit var imgScannedReport: ImageView
    private lateinit var btnOpenLink: Button
    private var lastScannedUrl: String? = null

    private val barcodeLauncher = registerForActivityResult(ScanContract()) { result ->
        val content = result.contents
        if (content == null) {
            Toast.makeText(this, "Tarama iptal edildi", Toast.LENGTH_SHORT).show()
            return@registerForActivityResult
        }

        txtScanResult.text = content
        if (content.startsWith("http://") || content.startsWith("https://")) {
            lastScannedUrl = content
            btnOpenLink.visibility = View.VISIBLE
            loadImageFromUrl(content)
        } else {
            lastScannedUrl = null
            btnOpenLink.visibility = View.GONE
            imgScannedReport.setImageDrawable(null)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_qr_read)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left + 20, bars.top + 14, bars.right + 20, bars.bottom + 14)
            insets
        }

        txtScanResult = findViewById(R.id.txtScanResult)
        imgScannedReport = findViewById(R.id.imgScannedReport)
        btnOpenLink = findViewById(R.id.btnOpenLink)

        findViewById<Button>(R.id.btnStartScan).setOnClickListener {
            val options = ScanOptions().apply {
                setPrompt("VAR Rapor QR kodunu kameraya gösterin")
                setBeepEnabled(true)
                setOrientationLocked(false)
            }
            barcodeLauncher.launch(options)
        }

        btnOpenLink.setOnClickListener {
            val url = lastScannedUrl ?: return@setOnClickListener
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }

        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }
    }

    private fun loadImageFromUrl(urlString: String) {
        Thread {
            try {
                val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 15000
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                }
                val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }
                runOnUiThread {
                    if (!isFinishing && !isDestroyed && bmp != null) {
                        imgScannedReport.setImageBitmap(bmp)
                    }
                }
            } catch (_: Exception) {
            }
        }.start()
    }
}