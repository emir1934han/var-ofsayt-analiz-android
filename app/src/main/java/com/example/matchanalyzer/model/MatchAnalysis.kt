package com.example.matchanalyzer.model

data class MatchAnalysis(
    val id: Int = 0,
    val title: String,
    val maxShotSpeedKmh: Double,
    val maxPlayerSpeedKmh: Double,
    val teamACount: Int,
    val teamBCount: Int,
    val createdAt: Long = System.currentTimeMillis()
)