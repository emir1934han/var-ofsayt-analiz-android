package com.example.matchanalyzer.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class VarAnalysis(
    val id: Int = 0,
    val title: String,
    val verdict: String,
    val diffCm: Int,
    val mode: String,
    val attackDirection: String,
    val reportPath: String = "",
    val reportUrl: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun isOffside(): Boolean = verdict.startsWith("OFSAYT")

    fun toQrSummary(): String {
        val dateText = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(createdAt))
        val detail = if (isOffside()) "Hücumcu +$diffCm cm önde" else "Savunma $diffCm cm önde/hizada"
        return """
            VAR Ofsayt Analiz Raporu
            Pozisyon: $title
            Karar: $verdict
            Fark: $detail
            Yöntem: $mode
            Hücum Yönü: $attackDirection
            Tarih: $dateText
        """.trimIndent()
    }
}