package com.localmind.chat

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.roundToInt

internal interface SemanticEncoder {
    val supportsImages: Boolean
    suspend fun embedQuery(text: String): FloatArray
    suspend fun embedDocument(text: String): FloatArray
    suspend fun embedImage(bitmap: Bitmap): FloatArray
}

internal const val SEMANTIC_NOTE_LIMIT = 24_000
internal const val SEMANTIC_QUERY_LIMIT = 1_000
private const val DOCUMENT_BYTES = 256 * 1024
// The encoder uses the 2,048-token graph. Even byte fallback leaves space for task prefixes.
private const val INPUT_BYTES = 1800
private const val IMAGE_EDGE = 768

/** Overlap keeps a phrase searchable if it crosses a passage boundary. */
internal fun semanticPassages(text: String): List<String> = buildList {
    var start = 0
    while (start < text.length) {
        var end = start
        var bytes = 0
        while (end < text.length) {
            val cp = text.codePointAt(end)
            bytes += when { cp < 128 -> 1; cp < 2048 -> 2; cp < 65536 -> 3; else -> 4 }
            val next = end + Character.charCount(cp)
            if (bytes > INPUT_BYTES || next - start > 1200) break
            end = next
        }
        if (end < text.length) {
            val lower = start + (end - start) * 2 / 3
            var p = end
            while (p > lower && !text[p - 1].isWhitespace()) p--
            if (p > lower) end = p
            if (text[end].isLowSurrogate() && text[end - 1].isHighSurrogate()) end--
        }
        val piece = text.substring(start, end).trim()
        if (piece.isNotEmpty()) add(piece)
        if (end == text.length) break
        start = end - 120
        if (text[start].isLowSurrogate() && text[start - 1].isHighSurrogate()) start--
    }
}

private fun preview(text: String, limit: Int): String {
    val head = text.take(limit).trimEnd { it.isWhitespace() || it.isHighSurrogate() }
    return head.replace(Regex("\\s+"), " ") + if (text.length > limit) "…" else ""
}

internal class SemanticWorkspace(context: Context, private val modelKey: String, private val encoder: SemanticEncoder) {
    private val database = SemanticIndex.get(context)
    private val resolver = context.applicationContext.contentResolver
    private val operations = Mutex()
    val supportsImages: Boolean get() = encoder.supportsImages

    init { require(modelKey.isNotBlank()) }

    suspend fun list(): List<SemanticItem> = withContext(Dispatchers.IO) { database.list(modelKey) }
    suspend fun thumbnail(id: Long): ByteArray? = withContext(Dispatchers.IO) { database.thumbnail(modelKey, id) }
    suspend fun remove(id: Long) = withContext(Dispatchers.IO) { operations.withLock { database.remove(modelKey, id) } }

    suspend fun addNote(text: String): SemanticItem = withContext(Dispatchers.IO) {
        operations.withLock {
            val body = text.trim()
            require(body.isNotBlank()) { "Введите текст заметки." }
            require(body.length <= SEMANTIC_NOTE_LIMIT) { "В заметке можно сохранить до 24 000 символов." }
            val hash = MessageDigest.getInstance("SHA-256").digest(body.toByteArray()).joinToString("") { "%02x".format(it) }
            indexText("note:$hash", preview(body.lineSequence().first(), 72), "note", body)
        }
    }

    suspend fun addFile(uri: Uri): SemanticItem = withContext(Dispatchers.IO) {
        operations.withLock {
            require(uri.scheme == ContentResolver.SCHEME_CONTENT) { "Выберите файл через системное окно Android." }
            val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
            }?.trim()?.takeIf(String::isNotBlank)?.let { preview(it, 200) } ?: "Файл"
            val mime = resolver.getType(uri)?.lowercase().orEmpty()
            val extension = name.substringAfterLast('.', "").lowercase()
            when {
                mime.startsWith("image/") || extension in setOf("jpg","jpeg","png","webp","heic","heif","avif","bmp","gif") -> {
                    require(supportsImages) { "Эта модель индексирует только текст." }
                    val bitmap = readBitmap(uri)
                    try {
                        val embedding = packedEmbedding(encoder.embedImage(bitmap))
                        val thumbnail = makeThumbnail(bitmap)
                        currentCoroutineContext().ensureActive()
                        database.put(modelKey, uri.toString(), name, "image", "", thumbnail,
                            listOf(IndexedPassage("", embedding)))
                    } finally { bitmap.recycle() }
                }
                mime in setOf("text/plain", "text/markdown", "text/x-markdown") || extension in setOf("md", "txt", "markdown") ->
                    indexText(uri.toString(), name, "text", readDocument(uri))
                else -> throw IllegalArgumentException("Выберите текстовый файл TXT, Markdown или поддерживаемое изображение.")
            }
        }
    }

    suspend fun search(query: String): List<SemanticHit> = withContext(Dispatchers.IO) {
        operations.withLock {
            val clean = query.trim()
            require(clean.isNotBlank()) { "Введите поисковый запрос." }
            require(clean.length <= SEMANTIC_QUERY_LIMIT) { "Сократите запрос до 1 000 символов." }
            require(clean.toByteArray().size <= INPUT_BYTES) { "Сократите запрос: предел этой модели — 1 800 байт текста." }
            val context = currentCoroutineContext()
            val vector = encoder.embedQuery(clean)
            context.ensureActive()
            database.search(modelKey, vector) { context.ensureActive() }
        }
    }

    private suspend fun indexText(source: String, title: String, kind: String, text: String): SemanticItem {
        require(text.isNotBlank()) { "В файле нет текста для поиска." }
        val context = currentCoroutineContext()
        val passages = semanticPassages(text).map { part ->
            context.ensureActive()
            IndexedPassage(part, packedEmbedding(encoder.embedDocument(part)))
        }
        context.ensureActive()
        return database.put(modelKey, source, title, kind, preview(text, 160), null, passages)
    }

    private suspend fun readDocument(uri: Uri): String {
        val raw = resolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= DOCUMENT_BYTES) { "Текстовый файл больше 256 КиБ. Разделите его на части." }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: throw IOException("Не удалось открыть выбранный файл.")
        val decoded = try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(raw)).toString().removePrefix("\uFEFF").trim()
        } catch (_: CharacterCodingException) {
            throw IllegalArgumentException("Сохраните текстовый файл в кодировке UTF-8.")
        }
        require('\u0000' !in decoded) { "Файл не похож на текст в кодировке UTF-8." }
        return decoded
    }

    private fun readBitmap(uri: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val ratio = (IMAGE_EDGE.toDouble() / max(info.size.width, info.size.height)).coerceAtMost(1.0)
                decoder.setTargetSize(max(1, (info.size.width * ratio).roundToInt()), max(1, (info.size.height * ratio).roundToInt()))
            }
        }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        require(options.outWidth > 0 && options.outHeight > 0) { "Android не смог прочитать изображение." }
        options.inJustDecodeBounds = false
        options.inPreferredConfig = Bitmap.Config.ARGB_8888
        options.inSampleSize = 1
        while (max(options.outWidth, options.outHeight) / options.inSampleSize > IMAGE_EDGE) options.inSampleSize *= 2
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Не удалось открыть изображение.")
        return try {
            val exif = try { resolver.openInputStream(uri)?.use { ExifInterface(it) } } catch (_: IOException) { null }
            val orientation = exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            val rotation = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_180, ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180
                ExifInterface.ORIENTATION_ROTATE_90, ExifInterface.ORIENTATION_TRANSVERSE -> 90
                ExifInterface.ORIENTATION_ROTATE_270, ExifInterface.ORIENTATION_TRANSPOSE -> 270
                else -> 0
            }
            val flip = orientation in listOf(ExifInterface.ORIENTATION_FLIP_HORIZONTAL, ExifInterface.ORIENTATION_FLIP_VERTICAL,
                ExifInterface.ORIENTATION_TRANSVERSE, ExifInterface.ORIENTATION_TRANSPOSE)
            if (rotation == 0 && !flip) bitmap else {
                val transform = Matrix().apply {
                    if (flip) postScale(-1f, 1f)
                    postRotate(rotation.toFloat())
                }
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true).also {
                    if (it !== bitmap) bitmap.recycle()
                }
            }
        } catch (e: Exception) {
            bitmap.recycle()
            throw e
        }
    }

    private fun makeThumbnail(bitmap: Bitmap): ByteArray {
        val ratio = (160.0 / max(bitmap.width, bitmap.height)).coerceAtMost(1.0)
        val thumb = Bitmap.createScaledBitmap(bitmap, max(1, (bitmap.width * ratio).roundToInt()),
            max(1, (bitmap.height * ratio).roundToInt()), true)
        return try {
            ByteArrayOutputStream().use {
                check(thumb.compress(Bitmap.CompressFormat.JPEG, 82, it)) { "Не удалось создать миниатюру." }
                it.toByteArray()
            }
        } finally { if (thumb !== bitmap) thumb.recycle() }
    }
}
