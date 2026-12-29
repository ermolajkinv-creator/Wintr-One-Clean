package com.localmind.chat

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.PriorityQueue
import kotlin.math.sqrt

internal data class SemanticItem(val id: Long, val title: String, val kind: String, val preview: String)
internal data class SemanticHit(val item: SemanticItem, val snippet: String, val score: Float)
internal data class IndexedPassage(val text: String, val vector: ByteArray)

internal fun normalizedEmbedding(vector: FloatArray): FloatArray {
    val length = sqrt(vector.sumOf { it.toDouble() * it })
    require(length.isFinite() && length > 0) { "Модель вернула пустой или некорректный вектор." }
    return FloatArray(vector.size) { (vector[it] / length).toFloat() }
}

internal fun packedEmbedding(vector: FloatArray): ByteArray {
    val data = ByteBuffer.allocate(vector.size * Float.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
    data.asFloatBuffer().put(normalizedEmbedding(vector))
    return data.array()
}

/** Both operands have unit length, so their dot product is cosine similarity. */
internal fun embeddingSimilarity(query: FloatArray, packed: ByteArray): Float {
    check(packed.size == query.size * Float.SIZE_BYTES) { "Размер векторов изменился. Добавьте материал заново." }
    val buffer = ByteBuffer.wrap(packed).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
    var dot = 0.0
    for (q in query) dot += q.toDouble() * buffer.get()
    return dot.toFloat().coerceIn(-1f, 1f)
}

internal class SemanticIndex private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "semantic_materials.db", null, 1) {

    companion object {
        @Volatile private var instance: SemanticIndex? = null
        fun get(context: Context): SemanticIndex = instance ?: synchronized(this) {
            instance ?: SemanticIndex(context).also { instance = it }
        }
        private val ranking = compareByDescending<SemanticHit> { it.score }.thenByDescending { it.item.id }
    }

    override fun onConfigure(db: SQLiteDatabase) { db.setForeignKeyConstraintsEnabled(true) }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE materials(id INTEGER PRIMARY KEY, model TEXT NOT NULL, source TEXT NOT NULL,
            title TEXT NOT NULL, kind TEXT NOT NULL, preview TEXT NOT NULL, thumbnail BLOB, UNIQUE(model,source))""")
        db.execSQL("""CREATE TABLE passages(id INTEGER PRIMARY KEY, material_id INTEGER NOT NULL
            REFERENCES materials(id) ON DELETE CASCADE, text TEXT NOT NULL, vector BLOB NOT NULL)""")
        db.execSQL("CREATE INDEX passages_by_material ON passages(material_id)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    private fun android.database.Cursor.item() = SemanticItem(getLong(0), getString(1), getString(2), getString(3))
    fun list(model: String): List<SemanticItem> = readableDatabase.rawQuery(
        "SELECT id,title,kind,preview FROM materials WHERE model=? ORDER BY id DESC", arrayOf(model)
    ).use { rows -> buildList { while (rows.moveToNext()) add(rows.item()) } }

    fun thumbnail(model: String, id: Long): ByteArray? = readableDatabase.rawQuery(
        "SELECT thumbnail FROM materials WHERE model=? AND id=?", arrayOf(model, id.toString())
    ).use { if (it.moveToFirst() && !it.isNull(0)) it.getBlob(0) else null }

    fun put(model: String, source: String, title: String, kind: String, preview: String,
            thumbnail: ByteArray?, passages: List<IndexedPassage>): SemanticItem {
        require(passages.isNotEmpty())
        val db = writableDatabase
        db.beginTransaction()
        try {
            val existing = db.rawQuery("SELECT id FROM materials WHERE model=? AND source=?", arrayOf(model, source))
                .use { if (it.moveToFirst()) it.getLong(0) else null }
            val values = ContentValues().apply {
                put("model", model)
                put("source", source)
                put("title", title)
                put("kind", kind)
                put("preview", preview)
                put("thumbnail", thumbnail)
            }
            val id = if (existing == null) db.insertOrThrow("materials", null, values) else {
                val args = arrayOf(existing.toString())
                db.update("materials", values, "id=?", args)
                db.delete("passages", "material_id=?", args)
                existing
            }
            for (p in passages) db.insertOrThrow("passages", null, ContentValues().apply {
                put("material_id", id)
                put("text", p.text)
                put("vector", p.vector)
            })
            db.setTransactionSuccessful()
            return SemanticItem(id, title, kind, preview)
        } finally { db.endTransaction() }
    }

    fun remove(model: String, id: Long) {
        writableDatabase.delete("materials", "model=? AND id=?", arrayOf(model, id.toString()))
    }

    fun search(model: String, vector: FloatArray, checkCancelled: () -> Unit): List<SemanticHit> {
        val query = normalizedEmbedding(vector)
        val top = PriorityQueue(ranking.reversed())
        fun retain(hit: SemanticHit?) {
            if (hit == null) return
            top.offer(hit)
            if (top.size > 20) top.poll()
        }
        readableDatabase.rawQuery("""SELECT m.id,m.title,m.kind,m.preview,p.text,p.vector FROM materials m
            JOIN passages p ON p.material_id=m.id WHERE m.model=? ORDER BY m.id,p.id""", arrayOf(model)).use { rows ->
            var best: SemanticHit? = null
            while (rows.moveToNext()) {
                checkCancelled()
                if (rows.getLong(0) != best?.item?.id) {
                    retain(best)
                    best = null
                }
                val score = embeddingSimilarity(query, rows.getBlob(5))
                if (best == null || score > best.score) best = SemanticHit(rows.item(), rows.getString(4), score)
            }
            retain(best)
        }
        return top.sortedWith(ranking)
    }
}
