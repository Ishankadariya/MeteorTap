package com.avinaya.meteortap

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class ScoreEntry(
    val name: String,
    val score: Int,
    val difficulty: Int,
    val cheated: Boolean
)

/** Small SQLite database that stores every finished game for the leaderboard. */
class ScoreDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE $TABLE (" +
                "$COL_ID INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "$COL_NAME TEXT NOT NULL, " +
                "$COL_SCORE INTEGER NOT NULL, " +
                "$COL_DIFFICULTY INTEGER NOT NULL, " +
                "$COL_CHEATED INTEGER NOT NULL, " +
                "$COL_PLAYED_AT INTEGER NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE")
        onCreate(db)
    }

    fun addScore(name: String, score: Int, difficulty: Int, cheated: Boolean) {
        val values = ContentValues().apply {
            put(COL_NAME, name)
            put(COL_SCORE, score)
            put(COL_DIFFICULTY, difficulty)
            put(COL_CHEATED, if (cheated) 1 else 0)
            put(COL_PLAYED_AT, System.currentTimeMillis())
        }
        writableDatabase.insert(TABLE, null, values)
    }

    /** Top scores, optionally only for one difficulty (null = all difficulties). */
    fun topScores(difficulty: Int?, limit: Int = 25): List<ScoreEntry> {
        val selection = if (difficulty == null) null else "$COL_DIFFICULTY = ?"
        val args = if (difficulty == null) null else arrayOf(difficulty.toString())
        val result = mutableListOf<ScoreEntry>()
        readableDatabase.query(
            TABLE,
            arrayOf(COL_NAME, COL_SCORE, COL_DIFFICULTY, COL_CHEATED),
            selection, args, null, null,
            "$COL_SCORE DESC, $COL_PLAYED_AT ASC",
            limit.toString()
        ).use { c ->
            while (c.moveToNext()) {
                result.add(
                    ScoreEntry(
                        name = c.getString(0),
                        score = c.getInt(1),
                        difficulty = c.getInt(2),
                        cheated = c.getInt(3) == 1
                    )
                )
            }
        }
        return result
    }

    /** Best honest (non-cheat) score for a difficulty, or 0 if none. */
    fun bestScore(difficulty: Int): Int {
        readableDatabase.rawQuery(
            "SELECT MAX($COL_SCORE) FROM $TABLE WHERE $COL_DIFFICULTY = ? AND $COL_CHEATED = 0",
            arrayOf(difficulty.toString())
        ).use { c ->
            return if (c.moveToFirst() && !c.isNull(0)) c.getInt(0) else 0
        }
    }

    fun clear() {
        writableDatabase.delete(TABLE, null, null)
    }

    companion object {
        private const val DB_NAME = "meteor_scores.db"
        private const val DB_VERSION = 1
        private const val TABLE = "scores"
        private const val COL_ID = "_id"
        private const val COL_NAME = "name"
        private const val COL_SCORE = "score"
        private const val COL_DIFFICULTY = "difficulty"
        private const val COL_CHEATED = "cheated"
        private const val COL_PLAYED_AT = "played_at"
    }
}
