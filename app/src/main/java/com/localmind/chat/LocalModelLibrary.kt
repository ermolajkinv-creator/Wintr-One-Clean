package com.localmind.chat

import android.content.SharedPreferences
import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONException
import org.json.JSONObject
import java.io.File

internal data class StoredModel(
    val id: String,
    val name: String,
    val format: String,
    val bytes: Long,
    val galleryContextTokens: Int? = null,
    val purpose: ModelPurpose = ModelPurpose.CHAT
)

/**
 * The modelId/format pair is shared with the inference service and with 1.8.
 * Once the user switches models, each known file also has a library entry.
 */
internal class LocalModelLibrary(private val prefs: SharedPreferences, private val dir: File) {
    private companion object {
        const val PREFIX = "storedModel."
        val idPattern = Regex("[a-zA-Z0-9_-]{1,80}")
        val formats = setOf("gguf", "litertlm")
    }

    private fun modelFile(id: String, format: String): File? =
        if (idPattern.matches(id) && format in formats) File(dir, "$id.$format") else null

    private fun present(id: String, name: String, format: String, tokens: Int?, purpose: ModelPurpose? = null): StoredModel? {
        val file = modelFile(id, format) ?: return null
        if (!file.isFile || file.length() == 0L) return null
        return StoredModel(id, name.ifBlank { file.name }, format, file.length(), tokens?.takeIf { it > 0 }, purpose ?: modelPurpose(file, name, format))
    }

    private fun legacyActive(): StoredModel? {
        val id = prefs.getString("modelId", null) ?: return null
        val format = prefs.getString("format", null) ?: "litertlm"
        val record = prefs.getString(PREFIX + id, null)
        if (record != null) decode(id, record)?.let { return it }
        return present(id, prefs.getString("modelName", null).orEmpty(), format, prefs.getInt("galleryContextTokens", 0))
    }

    private fun decode(id: String, record: String): StoredModel? = try {
        val json = JSONObject(record)
        present(id, json.getString("name"), json.getString("format"), json.optInt("contextTokens"),
            ModelPurpose.entries.find { it.name == json.optString("purpose") })
    } catch (_: JSONException) {
        null
    }

    private fun SharedPreferences.Editor.record(model: StoredModel) {
        val value = JSONObject().put("name", model.name).put("format", model.format).put("purpose", model.purpose.name)
        model.galleryContextTokens?.let { value.put("contextTokens", it) }
        putString(PREFIX + model.id, value.toString())
    }

    fun list(): List<StoredModel> = synchronized(prefs) {
        val byId = mutableMapOf<String, StoredModel>()
        prefs.all.forEach { (key, value) ->
            if (key.startsWith(PREFIX) && value is String) {
                val model = decode(key.removePrefix(PREFIX), value)
                if (model != null) byId[model.id] = model
            }
        }
        val active = legacyActive()
        if (active != null) byId[active.id] = active
        byId.values.sortedWith(compareBy<StoredModel> { it.id != active?.id }.thenBy { it.name.lowercase() }.thenBy { it.id })
    }

    fun selectedSemantic(): StoredModel? = synchronized(prefs) {
        val id = prefs.getString("semanticModelId", null)
        val candidates = list().filter { it.purpose == ModelPurpose.SEMANTIC }
        candidates.firstOrNull { it.id == id } ?: candidates.firstOrNull()
    }

    /** Early versions selected every imported file for chat, including Gallery embedding models. */
    fun migrateLegacySelection() = synchronized(prefs) {
        if (prefs.getBoolean("modelPurposesMigrated", false)) return@synchronized
        val all = list()
        val previous = legacyActive()
        val editor = prefs.edit()
        all.forEach { editor.record(it) }
        if (previous != null && previous.purpose != ModelPurpose.CHAT) {
            if (previous.purpose == ModelPurpose.SEMANTIC) editor.putString("semanticModelId", previous.id)
            val replacement = all.singleOrNull { it.purpose == ModelPurpose.CHAT }
            if (replacement != null) editor.chatSelection(replacement)
            else listOf("modelId", "format", "modelName", "galleryContextTokens").forEach { editor.remove(it) }
        }
        editor.putBoolean("modelPurposesMigrated", true).apply()
    }

    suspend fun matchesFile(model: StoredModel, resolver: ContentResolver, uri: Uri): Boolean {
        val existing = modelFile(model.id, model.format) ?: return false
        val stream = resolver.openInputStream(uri) ?: return false
        stream.buffered().use { incoming ->
            existing.inputStream().buffered().use { stored ->
                val a = ByteArray(65536)
                val b = ByteArray(a.size)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = incoming.read(a)
                    if (n < 0) return stored.read() == -1
                    var offset = 0
                    while (offset < n) {
                        val count = stored.read(b, offset, n - offset)
                        if (count < 0) return false
                        offset += count
                    }
                    if (n == a.size) {
                        if (!a.contentEquals(b)) return false
                    } else if ((0 until n).any { a[it] != b[it] }) return false
                }
            }
        }
    }

    fun addFromBatch(part: File, name: String): StoredModel = synchronized(prefs) {
        val id = part.nameWithoutExtension
        val format = name.substringAfterLast('.').lowercase()
        val destination = requireNotNull(modelFile(id, format))
        require(part.parentFile == dir && part.extension == "part" && !destination.exists())
        val key = PREFIX + id
        check(!prefs.contains(key) && part.renameTo(destination)) { "Не удалось сохранить файл" }
        try {
            val model = requireNotNull(present(id, name, format, GalleryCatalog.byFileName(name)?.defaultTokens))
            require(model.purpose != ModelPurpose.OTHER) { "Эта модель работает только в Gallery" }
            val editor = prefs.edit()
            editor.record(model)
            if (!editor.commit()) {
                prefs.edit().remove(key).commit()
                error("Не удалось обновить библиотеку")
            }
            model
        } catch (failure: Throwable) {
            destination.delete()
            throw failure
        }
    }

    fun install(model: StoredModel): StoredModel = synchronized(prefs) {
        val installed = requireNotNull(present(model.id, model.name, model.format, model.galleryContextTokens)) {
            "Файл модели отсутствует или пуст"
        }
        select(installed)
        installed
    }

    fun activate(id: String): StoredModel = synchronized(prefs) {
        val model = requireNotNull(list().find { it.id == id }) { "Файл модели больше недоступен" }
        select(model)
        model
    }

    private fun SharedPreferences.Editor.chatSelection(model: StoredModel) {
        putString("modelId", model.id).putString("format", model.format)
            .putString("modelName", model.name)
        if (model.galleryContextTokens == null) remove("galleryContextTokens")
        else putInt("galleryContextTokens", model.galleryContextTokens)
    }

    private fun select(model: StoredModel) {
        require(model.purpose != ModelPurpose.OTHER) {
            "Для этого файла LocalMind не предоставляет движок. Откройте его в исходном приложении или выберите EmbeddingGemma-2 740M из каталога."
        }
        val previous = legacyActive()
        val before = prefs.all
        val editor = prefs.edit()
        if (previous != null && previous.id != model.id) editor.record(previous)
        editor.record(model)
        if (model.purpose == ModelPurpose.SEMANTIC) editor.putString("semanticModelId", model.id)
        else {
            editor.chatSelection(model)
            editor.putString("mode", Mode.FILE.name)
        }
        if (!editor.commit()) {
            // Android updates its in-process map before the disk write. Restore the keys
            // involved in this selection before the importer discards the new file.
            val keys = mutableSetOf("semanticModelId", "modelId", "format", "modelName", "mode", "galleryContextTokens", PREFIX + model.id)
            previous?.let { keys.add(PREFIX + it.id) }
            val restore = prefs.edit()
            for (key in keys) {
                when (val value = before[key]) {
                    is String -> restore.putString(key, value)
                    is Int -> restore.putInt(key, value)
                    else -> restore.remove(key)
                }
            }
            restore.commit()
            error("Не удалось сохранить выбор модели")
        }
    }

    fun remove(id: String) {
        synchronized(prefs) {
            require(id != prefs.getString("modelId", null)) { "Сначала выберите другую модель" }
            val key = PREFIX + id
            val record = prefs.getString(key, null) ?: return
            val model = decode(id, record)
            if (model != null) {
                val file = checkNotNull(modelFile(id, model.format))
                check(file.delete() || !file.exists()) { "Не удалось удалить файл модели" }
            }
            val editor = prefs.edit().remove(key)
            if (prefs.getString("semanticModelId", null) == id) editor.remove("semanticModelId")
            check(editor.commit()) { "Не удалось обновить библиотеку" }
        }
    }
}
