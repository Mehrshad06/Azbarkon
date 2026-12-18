package com.arsalandalvand.azbarkon

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream

internal object Backup {
    private const val LIMIT = 16 * 1024 * 1024
    private val fields = linkedMapOf(
        "tags" to "id title parentId",
        "beyts" to "id beyt1 beyt2 startT endT startD endD weekDays repeat sh kind",
        "notes" to "id title description date",
        "beyt_tags" to "beytId tagId",
        "note_tags" to "noteId tagId",
        "reviews" to "beytId box due attempts correct meaning"
    ).mapValues { it.value.split(' ') }
    private val numbers = setOf("id", "parentId", "beytId", "tagId", "noteId", "kind", "box", "due", "attempts", "correct")

    suspend fun export(db: AppDatabase): ByteArray = db.withTransaction {
        val document = JSONObject().put("format", "azbarkon-1")
        fields.forEach { (table, columns) ->
            val rows = JSONArray()
            db.openHelper.readableDatabase.query("SELECT ${columns.joinToString()} FROM $table").use { cursor ->
                while (cursor.moveToNext()) {
                    val row = JSONObject()
                    columns.forEachIndexed { index, name ->
                        row.put(name, when {
                            cursor.isNull(index) -> JSONObject.NULL
                            name in numbers -> cursor.getLong(index)
                            else -> cursor.getString(index)
                        })
                    }
                    rows.put(row)
                }
            }
            document.put(table, rows)
        }
        document.toString().toByteArray().also { require(it.size <= LIMIT) }
    }

    fun read(stream: InputStream): JSONObject {
        val bytes = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            require(bytes.size() + count <= LIMIT)
            bytes.write(buffer, 0, count)
        }
        val doc = JSONObject(bytes.toString("UTF-8"))
        require(doc.getString("format") == "azbarkon-1")
        fields.forEach { (table, columns) ->
            val rows = doc.getJSONArray(table)
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                for (name in columns) {
                    val v = row.get(name)
                    when {
                        name == "parentId" && v == JSONObject.NULL -> Unit
                        name in numbers -> {
                            require(v is Int || v is Long)
                            val n = row.getLong(name)
                            require(n >= 0 && (name == "tagId" || name == "parentId" || n <= Int.MAX_VALUE))
                            if (name == "box") require(n <= 5)
                            if (name == "kind") require(n in 1L..5L)
                            if (name == "due") require(n < 4_000_000)
                        }
                        else -> require(v is String)
                    }
                }
                if (table == "reviews") require(row.getInt("correct") <= row.getInt("attempts"))
            }
        }
        return doc
    }

    suspend fun restore(db: AppDatabase, doc: JSONObject) = db.withTransaction {
        val sql = db.openHelper.writableDatabase
        fields.keys.reversed().forEach { sql.execSQL("DELETE FROM $it") }
        fields.forEach { (table, columns) ->
            val rows = doc.getJSONArray(table)
            val parents = mutableMapOf<Long, Long>()
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val values = ContentValues()
                columns.forEach { name ->
                    when {
                        name == "parentId" -> {
                            values.putNull(name)
                            if (!row.isNull(name)) parents[row.getLong("id")] = row.getLong(name)
                        }
                        name in numbers -> values.put(name, row.getLong(name))
                        else -> values.put(name, row.getString(name))
                    }
                }
                check(sql.insert(table, SQLiteDatabase.CONFLICT_ABORT, values) != -1L)
            }
            parents.forEach { (id, parent) ->
                var node: Long? = parent
                var depth = 0
                while (node != null) {
                    require(node != id && ++depth <= 100)
                    node = parents[node]
                }
                sql.execSQL("UPDATE tags SET parentId = ? WHERE id = ?", arrayOf<Any>(parent, id))
            }
        }
        sql.query("PRAGMA foreign_key_check").use { check(!it.moveToFirst()) }
    }
}
