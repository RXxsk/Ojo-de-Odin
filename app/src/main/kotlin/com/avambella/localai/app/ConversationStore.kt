package com.avambella.localai.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Small, private SQLite store for the active conversation transcript. */
class ConversationStore(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    "odin_conversations.db",
    null,
    DATABASE_VERSION
) {
    data class Message(
        val id: Long,
        val role: String,
        val text: String,
        val modelName: String?
    )

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE messages (
                id INTEGER PRIMARY KEY,
                role TEXT NOT NULL CHECK(role IN ('user', 'assistant')),
                body TEXT NOT NULL,
                model_name TEXT,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Future migrations must be additive to preserve user conversations.
    }

    @Synchronized
    fun loadMessages(): List<Message> {
        val result = mutableListOf<Message>()
        readableDatabase.query(
            "messages",
            arrayOf("id", "role", "body", "model_name"),
            null, null, null, null, "created_at ASC, id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += Message(
                    id = cursor.getLong(0),
                    role = cursor.getString(1),
                    text = cursor.getString(2),
                    modelName = cursor.getString(3)
                )
            }
        }
        return result
    }

    @Synchronized
    fun replaceMessages(messages: List<Message>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("messages", null, null)
            val now = System.currentTimeMillis()
            messages.takeLast(MAX_MESSAGES).forEachIndexed { index, message ->
                if (message.text.isNotBlank()) {
                    val values = ContentValues().apply {
                        put("id", message.id)
                        put("role", message.role)
                        put("body", message.text.take(MAX_MESSAGE_CHARS))
                        put("model_name", message.modelName)
                        put("created_at", now + index)
                    }
                    db.insertOrThrow("messages", null, values)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private companion object {
        const val DATABASE_VERSION = 1
        const val MAX_MESSAGES = 200
        const val MAX_MESSAGE_CHARS = 32_000
    }
}
