package com.example.app.data

import android.content.ContentValues
import com.example.app.database.DatabaseHelper
import com.example.app.model.FeedbackItem

class FeedbackRepository(
    private val dbHelper: DatabaseHelper
) {
    fun addFeedback(item: FeedbackItem): Long {
        val db = dbHelper.writableDatabase
        return db.insert(
            DatabaseHelper.TABLE_FEEDBACKS,
            null,
            ContentValues().apply {
                if (item.userId != null && item.userId > 0L) put("user_id", item.userId) else putNull("user_id")
                put("username_snapshot", item.username)
                put("category", item.category)
                put("rating", item.rating.coerceIn(1, 5))
                put("message", item.message)
                put("created_at", item.timestamp.ifBlank { DatabaseHelper.nowIso() })
            }
        )
    }

    fun getAllFeedback(): List<FeedbackItem> {
        val db = dbHelper.readableDatabase
        val cursor = db.rawQuery(
            """
            SELECT feedback_id, user_id, username_snapshot, category, rating, message, created_at
            FROM ${DatabaseHelper.TABLE_FEEDBACKS}
            ORDER BY feedback_id DESC
            """.trimIndent(),
            null
        )
        val list = mutableListOf<FeedbackItem>()
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    FeedbackItem(
                        id = it.getLong(0),
                        userId = if (it.isNull(1)) null else it.getLong(1),
                        username = it.getString(2),
                        category = it.getString(3),
                        rating = it.getInt(4),
                        message = it.getString(5),
                        timestamp = it.getString(6)
                    )
                )
            }
        }
        return list
    }
}
