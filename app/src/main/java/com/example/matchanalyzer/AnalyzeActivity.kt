package com.example.matchanalyzer

import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class AnalyzeActivity : AppCompatActivity() {

    private lateinit var varOverlayView: VarOverlayView
    private lateinit var tvStep: TextView
    private lateinit var layoutVerdict: LinearLayout
    private lateinit var tvVerdictTitle: TextView
    private lateinit var tvVerdictDetail: TextView
    private lateinit var btnDirection: Button

    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                loadBitmapFromUri(uri)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_analyze)

        varOverlayView = findViewById(R.id.varOverlayView)
        tvStep = findViewById(R.id.tvStep)
        layoutVerdict = findViewById(R.id.layoutVerdict)
        tvVerdictTitle = findViewById(R.id.tvVerdictTitle)
        tvVerdictDetail = findViewById(R.id.tvVerdictDetail)
        btnDirection = findViewById(R.id.btnDirection)

        val btnResetZoom = findViewById<Button>(R.id.btnResetZoom)
        btnResetZoom.setOnClickListener {
            varOverlayView.resetZoom()
        }
        val btnPickPhoto = findViewById<Button>(R.id.btnPickPhoto)
        val btnUndo = findViewById<Button>(R.id.btnUndo)
        val btnReset = findViewById<Button>(R.id.btnReset)

        varOverlayView.onStateChanged = { result ->
            tvStep.text = result.stepText
            tvVerdictTitle.text = result.verdictTitle
            tvVerdictDetail.text = result.verdictDetail

            val bgColor = when (result.isOffside) {
                true -> Color.rgb(195, 42, 42)
                false -> Color.rgb(38, 138, 68)
                null -> Color.rgb(58, 64, 77)
            }
            layoutVerdict.setBackgroundColor(bgColor)
        }

        btnPickPhoto.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        btnDirection.setOnClickListener {
            val isRight = varOverlayView.toggleAttackDirection()
            btnDirection.text = if (isRight) "Yön: Sağ" else "Yön: Sol"
        }

        btnUndo.setOnClickListener {
            varOverlayView.undoLastPoint()
        }

        btnReset.setOnClickListener {
            varOverlayView.clearPoints()
        }
    }

    private fun loadBitmapFromUri(uri: Uri) {
        try {
            contentResolver.openInputStream(uri)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream)
                if (bmp != null) {
                    varOverlayView.setMatchBitmap(bmp)
                } else {
                    Toast.makeText(this, "Fotograf okunamadi", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Hata: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}