package com.example.matchanalyzer.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.matchanalyzer.model.MatchAnalysis

class MatchDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_ANALYSES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                max_shot_speed REAL NOT NULL,
                max_player_speed REAL NOT NULL,
                avg_player_speed REAL NOT NULL,
                team_a_count INTEGER NOT NULL,
                team_b_count INTEGER NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_ANALYSES")
        onCreate(db)
    }

    fun insert(analysis: MatchAnalysis): Long {
        val values = ContentValues().apply {
            put("title", analysis.title)
            put("max_shot_speed", analysis.maxShotSpeedKmh)
            put("max_player_speed", analysis.maxPlayerSpeedKmh)
            put("avg_player_speed", analysis.avgPlayerSpeedKmh)
            put("team_a_count", analysis.teamACount)
            put("team_b_count", analysis.teamBCount)
            put("created_at", analysis.createdAt)
        }
        return writableDatabase.insert(TABLE_ANALYSES, null, values)
    }

    fun getAll(): List<MatchAnalysis> {
        val list = mutableListOf<MatchAnalysis>()
        val cursor = readableDatabase.query(
            TABLE_ANALYSES,
            null,
            null,
            null,
            null,
            null,
            "created_at DESC"
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    MatchAnalysis(
                        id = it.getInt(it.getColumnIndexOrThrow("id")),
                        title = it.getString(it.getColumnIndexOrThrow("title")),
                        maxShotSpeedKmh = it.getDouble(it.getColumnIndexOrThrow("max_shot_speed")),
                        maxPlayerSpeedKmh = it.getDouble(it.getColumnIndexOrThrow("max_player_speed")),
                        avgPlayerSpeedKmh = it.getDouble(it.getColumnIndexOrThrow("avg_player_speed")),
                        teamACount = it.getInt(it.getColumnIndexOrThrow("team_a_count")),
                        teamBCount = it.getInt(it.getColumnIndexOrThrow("team_b_count")),
                        createdAt = it.getLong(it.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        return list
    }

    fun deleteById(id: Int) {
        writableDatabase.delete(TABLE_ANALYSES, "id = ?", arrayOf(id.toString()))
    }

    companion object {
        private const val DB_NAME = "match_analyzer.db"
        private const val DB_VERSION = 1
        private const val TABLE_ANALYSES = "analyses"
    }
}