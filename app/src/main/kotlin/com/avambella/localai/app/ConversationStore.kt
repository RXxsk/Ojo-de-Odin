package com.avambella.localai.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.UUID

/** Private SQLite store for multiple conversations and their messages. */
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

    data class Conversation(
        val id: String,
        val title: String,
        val updatedAt: Long,
        val messageCount: Int
    )

    override fun onCreate(db: SQLiteDatabase) {
        createSchema(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) migrateSingleConversation(db)
    }

    @Synchronized
    fun ensureConversation(): String {
        listConversations().firstOrNull()?.let { return it.id }
        return createConversation()
    }

    @Synchronized
    fun createConversation(title: String = "Nueva conversación"): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        writableDatabase.insertOrThrow(
            "conversations",
            null,
            ContentValues().apply {
                put("id", id)
                put("title", title.take(MAX_TITLE_CHARS).ifBlank { "Nueva conversación" })
                put("created_at", now)
                put("updated_at", now)
            }
        )
        return id
    }

    @Synchronized
    fun listConversations(): List<Conversation> {
        val result = mutableListOf<Conversation>()
        readableDatabase.rawQuery(
            """SELECT c.id, c.title, c.updated_at, COUNT(m.id)
               FROM conversations c LEFT JOIN messages m ON m.conversation_id = c.id
               GROUP BY c.id ORDER BY c.updated_at DESC""",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += Conversation(cursor.getString(0), cursor.getString(1), cursor.getLong(2), cursor.getInt(3))
            }
        }
        return result
    }

    @Synchronized
    fun loadMessages(conversationId: String): List<Message> {
        requireConversation(conversationId)
        val result = mutableListOf<Message>()
        readableDatabase.query(
            "messages",
            arrayOf("id", "role", "body", "model_name"),
            "conversation_id = ?",
            arrayOf(conversationId),
            null, null, "created_at ASC, id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += Message(cursor.getLong(0), cursor.getString(1), cursor.getString(2), cursor.getString(3))
            }
        }
        return result
    }

    @Synchronized
    fun replaceMessages(conversationId: String, messages: List<Message>) {
        requireConversation(conversationId)
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("messages", "conversation_id = ?", arrayOf(conversationId))
            val now = System.currentTimeMillis()
            messages.takeLast(MAX_MESSAGES).forEachIndexed { index, message ->
                if (message.text.isNotBlank()) {
                    require(message.role == "user" || message.role == "assistant") { "Invalid message role" }
                    val values = ContentValues().apply {
                        put("id", message.id)
                        put("conversation_id", conversationId)
                        put("role", message.role)
                        put("body", message.text.take(MAX_MESSAGE_CHARS))
                        put("model_name", message.modelName)
                        put("created_at", now + index)
                    }
                    db.insertOrThrow("messages", null, values)
                }
            }
            val firstUserText = messages.firstOrNull { it.role == "user" }?.text
            if (firstUserText != null) {
                db.update(
                    "conversations",
                    ContentValues().apply {
                        put("title", firstUserText.take(MAX_TITLE_CHARS).ifBlank { "Nueva conversación" })
                        put("updated_at", now + messages.size)
                    },
                    "id = ? AND title IN (?, ?)",
                    arrayOf(conversationId, "Nueva conversación", "Conversación anterior")
                )
                db.update(
                    "conversations",
                    ContentValues().apply { put("updated_at", now + messages.size) },
                    "id = ?",
                    arrayOf(conversationId)
                )
            } else {
                db.update(
                    "conversations",
                    ContentValues().apply { put("updated_at", now) },
                    "id = ?",
                    arrayOf(conversationId)
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun renameConversation(conversationId: String, title: String): Boolean {
        requireConversation(conversationId)
        val normalized = title.trim().take(MAX_TITLE_CHARS)
        require(normalized.isNotBlank()) { "Conversation title cannot be empty" }
        return writableDatabase.update(
            "conversations",
            ContentValues().apply {
                put("title", normalized)
                put("updated_at", System.currentTimeMillis())
            },
            "id = ?",
            arrayOf(conversationId)
        ) > 0
    }

    @Synchronized
    fun deleteConversation(conversationId: String): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        return try {
            db.delete("messages", "conversation_id = ?", arrayOf(conversationId))
            val deleted = db.delete("conversations", "id = ?", arrayOf(conversationId)) > 0
            db.setTransactionSuccessful()
            deleted
        } finally {
            db.endTransaction()
        }
    }

    private fun requireConversation(id: String) {
        require(id.isNotBlank() && readableDatabase.query(
            "conversations", arrayOf("id"), "id = ?", arrayOf(id), null, null, null
        ).use { it.moveToFirst() }) { "Conversation not found" }
    }

    private fun createSchema(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE conversations (
                id TEXT PRIMARY KEY NOT NULL,
                title TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )"""
        )
        db.execSQL(
            """CREATE TABLE messages (
                id INTEGER PRIMARY KEY,
                conversation_id TEXT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
                role TEXT NOT NULL CHECK(role IN ('user', 'assistant')),
                body TEXT NOT NULL,
                model_name TEXT,
                created_at INTEGER NOT NULL
            )"""
        )
        db.execSQL("CREATE INDEX idx_messages_conversation_created ON messages(conversation_id, created_at, id)")
    }

    /** Preserve the v1 active transcript as a named conversation during upgrade. */
    private fun migrateSingleConversation(db: SQLiteDatabase) {
        val legacyExists = db.rawQuery(
            "SELECT 1 FROM sqlite_master WHERE type='table' AND name='messages'",
            null
        ).use { it.moveToFirst() }
        if (!legacyExists) {
            createSchema(db)
            return
        }
        db.execSQL("ALTER TABLE messages RENAME TO messages_legacy_v1")
        createSchema(db)
        val id = "legacy-active-conversation"
        val now = System.currentTimeMillis()
        db.insertOrThrow(
            "conversations", null,
            ContentValues().apply {
                put("id", id)
                put("title", "Conversación anterior")
                put("created_at", now)
                put("updated_at", now)
            }
        )
        db.execSQL(
            """INSERT INTO messages(id, conversation_id, role, body, model_name, created_at)
               SELECT id, ?, role, body, model_name, created_at FROM messages_legacy_v1""",
            arrayOf(id)
        )
        db.execSQL("DROP TABLE messages_legacy_v1")
    }

    private companion object {
        const val DATABASE_VERSION = 2
        const val MAX_MESSAGES = 200
        const val MAX_MESSAGE_CHARS = 32_000
        const val MAX_TITLE_CHARS = 72
    }
}
