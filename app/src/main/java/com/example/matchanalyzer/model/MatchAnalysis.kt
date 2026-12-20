package com.example.matchanalyzer.model

import java.util.Locale

data class MatchAnalysis(
    val id: Int = 0,
    val title: String,
    val maxShotSpeedKmh: Double,
    val maxPlayerSpeedKmh: Double,
    val avgPlayerSpeedKmh: Double = 0.0,
    val teamACount: Int,
    val teamBCount: Int,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toQrSummary(): String {
        return buildString {
            appendLine("MatchAnalyzer Raporu")
            appendLine("Pozisyon: $title")
            appendLine(String.format(Locale.US, "Max Sut Hizi: %.1f km/s", maxShotSpeedKmh))
            appendLine(String.format(Locale.US, "Max Oyuncu Hizi: %.1f km/s", maxPlayerSpeedKmh))
            appendLine(String.format(Locale.US, "Ort. Oyuncu Hizi: %.1f km/s", avgPlayerSpeedKmh))
            append("Takim Dagilimi: A=$teamACount | B=$teamBCount")
        }
    }
}