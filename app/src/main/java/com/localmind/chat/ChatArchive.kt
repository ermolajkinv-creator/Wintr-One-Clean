package com.localmind.chat

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal data class ChatEntry(val id: String, val title: String, val updated: Long)
internal data class SavedChat(val ruleId: String?, val messages: List<Turn>, val modeId: String? = null)

/** One row per exchange keeps the question and its response together, including after process death. */
internal class ChatArchive private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "conversations.db", null, 3) {

    companion object {
        @Volatile private var instance: ChatArchive? = null
        fun get(context: Context): ChatArchive = instance ?: synchronized(this) {
            instance ?: ChatArchive(context).also { instance = it }
        }
    }

    override fun onConfigure(db: SQLiteDatabase) { db.setForeignKeyConstraintsEnabled(true) }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE chats(id TEXT PRIMARY KEY, title TEXT NOT NULL, updated INTEGER NOT NULL, rule TEXT, mode TEXT)")
        db.execSQL("""CREATE TABLE exchanges(id INTEGER PRIMARY KEY AUTOINCREMENT, chat TEXT NOT NULL REFERENCES chats(id) ON DELETE CASCADE,
            question TEXT NOT NULL, answer TEXT NOT NULL, accepted INTEGER NOT NULL, detail TEXT NOT NULL, sources TEXT NOT NULL)""")
        db.execSQL("CREATE INDEX exchanges_by_chat ON exchanges(chat,id)")
        createCanvas(db)
    }

    private fun createCanvas(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE revisions(id INTEGER PRIMARY KEY AUTOINCREMENT,
            chat TEXT NOT NULL REFERENCES chats(id) ON DELETE CASCADE, saved INTEGER NOT NULL, body TEXT NOT NULL)""")
        db.execSQL("CREATE INDEX revisions_by_chat ON revisions(chat,id)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE chats ADD COLUMN mode TEXT")
        if (oldVersion < 3) createCanvas(db)
    }

    suspend fun list(): List<ChatEntry> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT id,title,updated FROM chats ORDER BY updated DESC,rowid DESC", null).use { rows ->
            buildList { while (rows.moveToNext()) add(ChatEntry(rows.getString(0), rows.getString(1), rows.getLong(2))) }
        }
    }

    suspend fun read(id: String): SavedChat? = withContext(Dispatchers.IO) {
        val db = readableDatabase
        val (rule, mode) = db.rawQuery("SELECT rule,mode FROM chats WHERE id=?", arrayOf(id)).use {
            if (!it.moveToFirst()) return@withContext null
            it.getString(0) to it.getString(1)
        }
        db.rawQuery("SELECT question,answer,accepted,detail,sources FROM exchanges WHERE chat=? ORDER BY id", arrayOf(id)).use { rows ->
            val messages = buildList {
                while (rows.moveToNext()) {
                    add(Turn(true, rows.getString(0)))
                    val links = JSONArray(rows.getString(4))
                    val sources = List(links.length()) { i ->
                        val entry = links.getJSONObject(i)
                        WebSource(title = entry.getString("title"), url = entry.getString("url"), snippet = "")
                    }
                    add(Turn(false, rows.getString(1), rows.getString(3), sources, rows.getInt(2) != 0))
                }
            }
            SavedChat(rule, messages, mode)
        }
    }

    suspend fun begin(chat: String, prompt: String, ruleId: String?): Long = withContext(Dispatchers.IO) {
        val db = writableDatabase
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            db.execSQL("INSERT OR IGNORE INTO chats(id,title,updated,rule) VALUES(?,?,?,?)",
                arrayOf<Any?>(chat, prompt.lineSequence().first().take(72), now, ruleId))
            // A mode can create an empty chat. Name it from its first actual question, preserving manual renames.
            db.execSQL("""UPDATE chats SET title=? WHERE id=? AND title=?
                AND NOT EXISTS (SELECT 1 FROM exchanges WHERE chat=?)""",
                arrayOf(prompt.lineSequence().first().take(72), chat, "Новый диалог", chat))
            db.execSQL("UPDATE chats SET updated=?,rule=? WHERE id=?", arrayOf<Any?>(now, ruleId, chat))
            val exchange = db.insertOrThrow("exchanges", null, ContentValues().apply {
                put("chat", chat); put("question", prompt); put("answer", "Ответ был прерван")
                put("accepted", 0); put("detail", ""); put("sources", "[]")
            })
            db.setTransactionSuccessful()
            exchange
        } finally { db.endTransaction() }
    }

    private fun answerFields(answer: Turn): ContentValues {
        val sources = JSONArray()
        answer.sources.forEach { sources.put(JSONObject().put("title", it.title).put("url", it.url)) }
        return ContentValues().apply {
            put("answer", answer.text); put("accepted", if (answer.accepted) 1 else 0)
            put("detail", answer.detail); put("sources", sources.toString())
        }
    }

    suspend fun finish(chat: String, exchange: Long, answer: Turn) = withContext(Dispatchers.IO) {
        writableDatabase.update("exchanges", answerFields(answer), "chat=? AND id=?", arrayOf(chat, exchange.toString()))
    }

    suspend fun fork(id: String, title: String, state: SavedChat) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.execSQL("INSERT INTO chats(id,title,updated,rule,mode) VALUES(?,?,?,?,?)",
                arrayOf<Any?>(id, title.take(100), System.currentTimeMillis(), state.ruleId, state.modeId))
            for (i in state.messages.indices step 2) {
                db.insertOrThrow("exchanges", null, answerFields(state.messages[i + 1]).apply {
                    put("question", state.messages[i].text)
                    put("chat", id)
                })
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    suspend fun revisions(id: String): List<Revision> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT saved,body FROM revisions WHERE chat=? ORDER BY id DESC LIMIT $CANVAS_VERSIONS", arrayOf(id)).use { rows ->
            buildList { while (rows.moveToNext()) add(Revision(rows.getLong(0), rows.getString(1))) }
        }
    }

    suspend fun saveCanvas(id: String, text: String, rule: String?, mode: String?) = withContext(Dispatchers.IO) {
        require(text.isNotBlank() && text.length <= CANVAS_LIMIT)
        val now = System.currentTimeMillis()
        val db = writableDatabase
        db.beginTransaction()
        try {
            val title = "Холст · " + text.trimStart().lineSequence().first().take(62)
            db.execSQL("INSERT OR IGNORE INTO chats(id,title,updated,rule,mode) VALUES(?,?,?,?,?)",
                arrayOf<Any?>(id, title, now, rule, mode))
            db.execSQL("INSERT INTO revisions(chat,saved,body) VALUES(?,?,?)", arrayOf<Any>(id, now, text))
            db.execSQL("""DELETE FROM revisions WHERE chat=? AND id NOT IN
                (SELECT id FROM revisions WHERE chat=? ORDER BY id DESC LIMIT $CANVAS_VERSIONS)""", arrayOf(id,id))
            db.execSQL("UPDATE chats SET updated=? WHERE id=?",arrayOf<Any>(now,id))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        Revision(now, text)
    }

    suspend fun rename(id: String, title: String) = withContext(Dispatchers.IO) {
        writableDatabase.execSQL("UPDATE chats SET title=? WHERE id=?", arrayOf(title.trim().take(100), id))
    }
    suspend fun remove(id: String) = withContext(Dispatchers.IO) {
        writableDatabase.delete("chats", "id=?", arrayOf(id))
    }
    suspend fun setMode(id: String, modeId: String?, ruleId: String?) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val now = System.currentTimeMillis()
            db.execSQL("INSERT OR IGNORE INTO chats(id,title,updated,rule,mode) VALUES(?,?,?,?,?)",
                arrayOf<Any?>(id, "Новый диалог", now, ruleId, modeId))
            db.execSQL("UPDATE chats SET mode=?,updated=? WHERE id=?", arrayOf<Any?>(modeId, now, id))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    suspend fun forgetMode(modeId: String) = withContext(Dispatchers.IO) {
        writableDatabase.execSQL("UPDATE chats SET mode=NULL WHERE mode=?", arrayOf(modeId))
    }

    suspend fun setRule(id: String, ruleId: String?) = withContext(Dispatchers.IO) {
        writableDatabase.execSQL("UPDATE chats SET rule=? WHERE id=?", arrayOf(ruleId, id))
    }
}

internal fun recentHistory(messages: List<Turn>): List<Turn> {
    val recent = ArrayDeque<Turn>(6)
    // Skip a dangling question or an interrupted reply. Copy at most three exchanges.
    var index = (messages.size / 2) * 2 - 1
    while (index >= 1 && recent.size < 6) {
        val question = messages[index - 1]
        val answer = messages[index]
        if (question.user && !answer.user && answer.accepted) {
            recent.addFirst(Turn(false, answer.text))
            recent.addFirst(Turn(true, question.text))
        }
        index -= 2
    }
    return recent.toList()
}
