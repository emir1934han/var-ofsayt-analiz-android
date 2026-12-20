package com.example.matchanalyzer

import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.journeyapps.barcodescanner.BarcodeEncoder

class QRCreateActivity : AppCompatActivity() {

    private var generatedBitmap: Bitmap? = null
    private var generatedText: String = ""

    private val saveFile = registerForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val bitmap = generatedBitmap
        if (uri != null && bitmap != null) {
            try {
                val saved = contentResolver.openOutputStream(uri)?.use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                } ?: false
                val msg = if (saved) "QR kod başarıyla kaydedildi" else "Dosya kaydedilemedi"
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(this, "Kaydetme sırasında hata oluştu", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_qr_create)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val txtSummary = findViewById<TextView>(R.id.txtQrSummary)
        val imgQr = findViewById<ImageView>(R.id.imgQrCode)
        val btnSaveQr = findViewById<Button>(R.id.btnSaveQr)
        val btnBack = findViewById<Button>(R.id.btnBack)

        generatedText = savedInstanceState?.getString("generatedText")
            ?: intent.getStringExtra("qr_text").orEmpty()

        if (generatedText.isNotBlank()) {
            txtSummary.text = generatedText
            try {
                generatedBitmap = createQRCode(generatedText)
                imgQr.setImageBitmap(generatedBitmap)
            } catch (_: Exception) {
                Toast.makeText(this, "QR kod oluşturulamadı", Toast.LENGTH_SHORT).show()
            }
        }

        btnSaveQr.setOnClickListener {
            if (generatedBitmap == null) {
                Toast.makeText(this, "Kaydedilecek QR kod bulunamadı", Toast.LENGTH_SHORT).show()
            } else {
                saveFile.launch("MatchAnalyzer_QR.png")
            }
        }

        btnBack.setOnClickListener { finish() }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("generatedText", generatedText)
        super.onSaveInstanceState(outState)
    }

    private fun createQRCode(text: String): Bitmap {
        val writer = QRCodeWriter()
        val hints = mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
        val bitMatrix = writer.encode(text, BarcodeFormat.QR_CODE, 600, 600, hints)
        return BarcodeEncoder().createBitmap(bitMatrix)
    }
}