package com.example.matchanalyzer

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

class QRReadActivity : AppCompatActivity() {

    private lateinit var txtScanResult: TextView

    private val barcodeLauncher = registerForActivityResult(ScanContract()) { result ->
        if (result.contents == null) {
            Toast.makeText(this, "Tarama iptal edildi", Toast.LENGTH_SHORT).show()
        } else {
            txtScanResult.text = result.contents
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_qr_read)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        txtScanResult = findViewById(R.id.txtScanResult)
        val btnStartScan = findViewById<Button>(R.id.btnStartScan)
        val btnBack = findViewById<Button>(R.id.btnBack)

        btnStartScan.setOnClickListener {
            val options = ScanOptions().apply {
                setPrompt("Analiz özet QR kodunu kameraya gösterin")
                setBeepEnabled(true)
                setOrientationLocked(false)
            }
            barcodeLauncher.launch(options)
        }

        btnBack.setOnClickListener { finish() }
    }
}