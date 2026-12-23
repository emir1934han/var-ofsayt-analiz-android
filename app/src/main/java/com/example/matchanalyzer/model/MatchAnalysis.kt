package com.example.matchanalyzer.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MatchAnalysis(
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
        return buildString {
            appendLine("VAR Ofsayt Analiz Raporu")
            appendLine("Pozisyon: $title")
            appendLine("Karar: $verdict")
            appendLine("Fark: $detail")
            appendLine("Yöntem: $mode")
            appendLine("Hücum Yönü: $attackDirection")
            append("Tarih: $dateText")
        }
    }
}