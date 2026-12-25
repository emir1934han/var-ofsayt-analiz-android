package com.example.matchanalyzer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import com.example.matchanalyzer.data.VarDatabaseHelper
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.journeyapps.barcodescanner.BarcodeEncoder
import org.json.JSONObject
import java.io.DataOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class QRCreateActivity : AppCompatActivity() {

    private var generatedBitmap: Bitmap? = null

    private val saveFile = registerForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val bitmap = generatedBitmap ?: return@registerForActivityResult
        if (uri == null) return@registerForActivityResult
        val msg = try {
            val saved = contentResolver.openOutputStream(uri)?.use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            } ?: false
            if (saved) "QR kod kaydedildi" else "Dosya kaydedilemedi"
        } catch (_: Exception) {
            "Kaydetme sırasında hata oluştu"
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_qr_create)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left + 20, bars.top + 14, bars.right + 20, bars.bottom + 14)
            insets
        }

        val imgQr = findViewById<ImageView>(R.id.imgQrCode)
        val imgPreview = findViewById<ImageView>(R.id.imgReportPreview)
        val tvStatus = findViewById<TextView>(R.id.tvQrStatus)
        val txtSummary = findViewById<TextView>(R.id.txtQrSummary)

        val analysisId = intent.getIntExtra("analysis_id", -1)
        val reportPath = intent.getStringExtra("report_path").orEmpty()
        val existingUrl = intent.getStringExtra("report_url").orEmpty()
        val summaryText = intent.getStringExtra("qr_text").orEmpty()
        val reportFile = File(reportPath)

        txtSummary.text = summaryText

        if (reportPath.isNotBlank() && reportFile.exists()) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            imgPreview.setImageBitmap(BitmapFactory.decodeFile(reportFile.absolutePath, opts))
        }

        when {
            existingUrl.startsWith("http") -> {
                showQr(existingUrl, imgQr, tvStatus, "Kamerayla okutunca VAR Rapor PNG açılır")
            }
            reportPath.isNotBlank() && reportFile.exists() -> {
                tvStatus.text = "Rapor görseli yükleniyor..."
                Thread {
                    val uploadedUrl = uploadReport(reportFile)
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        if (uploadedUrl != null) {
                            if (analysisId > 0) VarDatabaseHelper(this).updateReportUrl(analysisId, uploadedUrl)
                            showQr(uploadedUrl, imgQr, tvStatus, "Kamerayla okutunca VAR Rapor PNG açılır")
                        } else {
                            showQr(summaryText, imgQr, tvStatus, "Çevrimdışı: Metin özeti ile QR oluşturuldu")
                        }
                    }
                }.start()
            }
            summaryText.isNotBlank() -> {
                showQr(summaryText, imgQr, tvStatus, "Metin özeti QR kodu hazır")
            }
        }

        findViewById<Button>(R.id.btnSaveQr).setOnClickListener {
            if (generatedBitmap == null) {
                Toast.makeText(this, "QR kod henüz hazır değil", Toast.LENGTH_SHORT).show()
            } else {
                saveFile.launch("VAR_Ofsayt_QR.png")
            }
        }

        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }
    }

    private fun showQr(payload: String, imgQr: ImageView, tvStatus: TextView, statusMsg: String) {
        try {
            generatedBitmap = createQRCode(payload)
            imgQr.setImageBitmap(generatedBitmap)
            tvStatus.text = statusMsg
        } catch (_: Exception) {
            tvStatus.text = "QR kod oluşturulamadı"
        }
    }

    private fun uploadReport(file: File): String? {
        val catbox = uploadFile("https://catbox.moe/user/api.php", "fileToUpload", file, "reqtype" to "fileupload")
        if (catbox != null && catbox.startsWith("https://")) return catbox

        val tmpBody = uploadFile("https://tmpfiles.org/api/v1/upload", "file", file) ?: return null
        return try {
            JSONObject(tmpBody).getJSONObject("data").getString("url")
                .replace("http://", "https://")
                .replace("tmpfiles.org/", "tmpfiles.org/dl/")
        } catch (_: Exception) {
            null
        }
    }

    private fun uploadFile(
        endpoint: String,
        fileField: String,
        file: File,
        extraField: Pair<String, String>? = null
    ): String? {
        return try {
            val boundary = "----VarBoundary${System.currentTimeMillis()}"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15000
                readTimeout = 20000
                setRequestProperty("User-Agent", "Mozilla/5.0")
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }

            DataOutputStream(conn.outputStream).use { out ->
                if (extraField != null) {
                    out.writeBytes("--$boundary\r\nContent-Disposition: form-data; name=\"${extraField.first}\"\r\n\r\n${extraField.second}\r\n")
                }
                out.writeBytes("--$boundary\r\nContent-Disposition: form-data; name=\"$fileField\"; filename=\"${file.name}\"\r\nContent-Type: image/png\r\n\r\n")
                out.write(file.readBytes())
                out.writeBytes("\r\n--$boundary--\r\n")
                out.flush()
            }

            if (conn.responseCode == 200) conn.inputStream.bufferedReader().readText().trim() else null
        } catch (_: Exception) {
            null
        }
    }

    private fun createQRCode(text: String): Bitmap {
        val hints = mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
        val bitMatrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 600, 600, hints)
        return BarcodeEncoder().createBitmap(bitMatrix)
    }
}