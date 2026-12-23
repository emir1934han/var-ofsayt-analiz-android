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
                verdict TEXT NOT NULL,
                diff_cm INTEGER NOT NULL,
                mode TEXT NOT NULL,
                attack_direction TEXT NOT NULL,
                report_path TEXT NOT NULL DEFAULT '',
                report_url TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS analyses")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_ANALYSES")
        onCreate(db)
    }

    fun insert(analysis: MatchAnalysis): Long {
        val values = ContentValues().apply {
            put("title", analysis.title)
            put("verdict", analysis.verdict)
            put("diff_cm", analysis.diffCm)
            put("mode", analysis.mode)
            put("attack_direction", analysis.attackDirection)
            put("report_path", analysis.reportPath)
            put("report_url", analysis.reportUrl)
            put("created_at", analysis.createdAt)
        }
        return writableDatabase.insert(TABLE_ANALYSES, null, values)
    }

    fun updateReportUrl(id: Int, url: String) {
        val values = ContentValues().apply {
            put("report_url", url)
        }
        writableDatabase.update(TABLE_ANALYSES, values, "id = ?", arrayOf(id.toString()))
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
                        verdict = it.getString(it.getColumnIndexOrThrow("verdict")),
                        diffCm = it.getInt(it.getColumnIndexOrThrow("diff_cm")),
                        mode = it.getString(it.getColumnIndexOrThrow("mode")),
                        attackDirection = it.getString(it.getColumnIndexOrThrow("attack_direction")),
                        reportPath = it.getString(it.getColumnIndexOrThrow("report_path")),
                        reportUrl = it.getString(it.getColumnIndexOrThrow("report_url")),
                        createdAt = it.getLong(it.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        return list
    }

    fun getCount(): Int {
        val cursor = readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_ANALYSES", null)
        cursor.use {
            return if (it.moveToFirst()) it.getInt(0) else 0
        }
    }

    fun deleteById(id: Int) {
        writableDatabase.delete(TABLE_ANALYSES, "id = ?", arrayOf(id.toString()))
    }

    companion object {
        private const val DB_NAME = "var_offside_analyzer.db"
        private const val DB_VERSION = 3
        private const val TABLE_ANALYSES = "var_analyses"
    }
}