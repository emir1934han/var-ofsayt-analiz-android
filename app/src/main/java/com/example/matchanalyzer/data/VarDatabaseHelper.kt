package com.example.matchanalyzer.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.matchanalyzer.model.VarAnalysis

class VarDatabaseHelper(context: Context) :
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

    fun insert(analysis: VarAnalysis): Long {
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
        val values = ContentValues().apply { put("report_url", url) }
        writableDatabase.update(TABLE_ANALYSES, values, "id = ?", arrayOf(id.toString()))
    }

    fun getAll(): List<VarAnalysis> {
        val list = mutableListOf<VarAnalysis>()
        readableDatabase.query(TABLE_ANALYSES, null, null, null, null, null, "created_at DESC").use { c ->
            while (c.moveToNext()) {
                list.add(
                    VarAnalysis(
                        id = c.getInt(c.getColumnIndexOrThrow("id")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        verdict = c.getString(c.getColumnIndexOrThrow("verdict")),
                        diffCm = c.getInt(c.getColumnIndexOrThrow("diff_cm")),
                        mode = c.getString(c.getColumnIndexOrThrow("mode")),
                        attackDirection = c.getString(c.getColumnIndexOrThrow("attack_direction")),
                        reportPath = c.getString(c.getColumnIndexOrThrow("report_path")),
                        reportUrl = c.getString(c.getColumnIndexOrThrow("report_url")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        return list
    }

    fun getCount(): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_ANALYSES", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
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