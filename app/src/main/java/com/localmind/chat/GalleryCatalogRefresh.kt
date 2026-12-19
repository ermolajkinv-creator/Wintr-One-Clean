package com.localmind.chat

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import javax.net.ssl.HttpsURLConnection

private const val maxCatalogBytes = 1_048_576
private const val fallbackVersion = "1.0.24"
private val galleryVersionPattern = Regex("[0-9]{1,3}(?:\\.[0-9]{1,3}){2}")
private val repositoryPattern = Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")

@Suppress("DEPRECATION")
private fun catalogVersion(context: Context): String {
    for (appId in listOf("com.google.ai.edge.gallery", "com.google.aiedge.gallery")) {
        try {
            val name = context.packageManager.getPackageInfo(appId, 0).versionName.orEmpty()
            galleryVersionPattern.find(name)?.value?.let { return it }
        } catch (_: PackageManager.NameNotFoundException) {
            // The official and source-built app have different package names.
        }
    }
    return fallbackVersion
}
private val deviceSoc: String get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL.orEmpty() else ""
private fun catalogPrefs(context: Context) = context.getSharedPreferences("gallery_allowlist", Context.MODE_PRIVATE)

internal fun cachedGalleryCatalog(context: Context): List<GalleryTask>? {
    val prefs = catalogPrefs(context)
    if (prefs.getString("version", null) != catalogVersion(context)) return null
    val json = prefs.getString("json", null) ?: return null
    return runCatching { parseGalleryCatalog(json, Build.MODEL.orEmpty(), deviceSoc) }.getOrNull()
}

internal fun galleryCatalogSource(context: Context): String? {
    val prefs = catalogPrefs(context)
    return prefs.getString("source", null)?.takeIf { prefs.getString("version", null) == catalogVersion(context) }
}

/** A user-initiated read of two fixed public Google catalog locations for the installed version. */
internal suspend fun refreshGalleryCatalog(context: Context): List<GalleryTask> = withContext(Dispatchers.IO) {
    val version = catalogVersion(context)
    val file = version.replace('.', '_') + ".json"
    val sources = listOf(
        "Google AI Edge Gallery $version" to "https://dl.google.com/google-ai-edge-gallery/Android/allowlists/$file",
        "Открытый каталог Google $version" to "https://raw.githubusercontent.com/google-ai-edge/gallery/main/model_allowlists/$file",
    )
    var lastFailure: Exception? = null
    for ((label, url) in sources) {
        try {
            val json = readGalleryCatalog(url)
            val tasks = parseGalleryCatalog(json, Build.MODEL.orEmpty(), deviceSoc)
            currentCoroutineContext().ensureActive()
            catalogPrefs(context).edit().putString("version", version).putString("json", json).putString("source", label).apply()
            return@withContext tasks
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            lastFailure = error
        }
    }
    throw IOException("Не удалось получить открытый каталог Gallery $version. Сохранённый список остаётся доступен.", lastFailure)
}

private suspend fun readGalleryCatalog(url: String): String {
    val conn = URI(url).toURL().openConnection() as HttpsURLConnection
    try {
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 4000
        conn.readTimeout = 4000
        val deadline = System.nanoTime() + 8_000_000_000L
        conn.setRequestProperty("Accept", "application/json")
        if (conn.responseCode != 200) throw IOException("HTTP " + conn.responseCode)
        if (conn.contentLengthLong > maxCatalogBytes) throw IOException("Каталог слишком большой")
        conn.inputStream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                currentCoroutineContext().ensureActive()
                if (System.nanoTime() > deadline) throw IOException("Истекло время загрузки каталога")
                val count = input.read(buffer)
                if (count < 0) break
                if (output.size() + count > maxCatalogBytes) throw IOException("Каталог слишком большой")
                output.write(buffer, 0, count)
            }
            return output.toString("UTF-8")
        }
    } finally { conn.disconnect() }
}

private data class RemoteGalleryModel(val model: GalleryModel, val tasks: Set<String>)

internal fun parseGalleryCatalog(json: String, device: String, soc: String): List<GalleryTask> {
    require(json.length <= maxCatalogBytes)
    val root = JSONObject(trimTrailingCommas(json))
    val entries = root.getJSONArray("models")
    require(entries.length() in 1..512)
    val models = (0 until entries.length()).mapNotNull { i ->
        entries.optJSONObject(i)?.let { remoteModel(it, root, device, soc) }
    }
    val taskIds = GalleryCatalog.tasks.map { it.id }.toSet()
    require(models.any { item -> item.tasks.any { it in taskIds } }) { "В каталоге нет поддерживаемых разделов" }
    return GalleryCatalog.tasks.map { task ->
        val relevant = models.filter { item ->
            task.id in item.tasks || when (task.id) {
                // Both activities additionally register modelNames in the public Android task definition.
                "llm_xr_language_teacher" -> item.model.name in setOf("Gemma-4-E2B-it", "Gemma-4-E4B-it", "Gemma-4-E2B-it TPU",
                    "Gemma 4 E2B (Gemini Nano via AICore)", "Gemma 4 E4B (Gemini Nano via AICore)")
                "decision_lab" -> item.model.name in setOf("EmbeddingGemma-2", "EmbeddingGemma-2 NPU", "EmbeddingGemma-2 TPU")
                else -> false
            }
        }.map { it.model }.distinctBy { it.name }
        // The public source distribution omits the MedGemma demo packaged in the official Android release.
        val preserveDemo = task.id == "llm_medgemma_studio" && (0 until entries.length()).none {
            task.id in entries.optJSONObject(it)?.optJSONArray("taskTypes").strings()
        }
        task.copy(models = if (preserveDemo) task.models else relevant)
    }
}

private fun remoteModel(row: JSONObject, root: JSONObject, device: String, soc: String): RemoteGalleryModel? {
    val name = row.string("name")?.takeIf { it.length <= 160 } ?: return null
    if (row.optBoolean("disabled") || row.string("modelType")?.lowercase() in setOf("tts", "asr")) return null
    val runtime = row.string("runtimeType")
    val required = row.string("deviceRequirement") ?: "aicore_llm".takeIf { runtime.equals("aicore", true) }
    if (required != null) {
        val rules = root.optJSONObject("deviceRequirements")?.optJSONObject(required)
            ?: root.optJSONObject("aicoreRequirements").takeIf { required == "aicore_llm" }
        val groups = rules?.optJSONArray("allowedDeviceGroups")
        val enabled = groups != null && (0 until groups.length()).any { i ->
            val group = groups.optJSONObject(i)
            group?.optJSONArray("deviceModels").strings().any { it.equals(device, true) } ||
                group?.optJSONArray("socModels").strings().any { it.equals(soc, true) }
        }
        if (!enabled) return null
    }
    val config = row.optJSONObject("defaultConfig")
    val accelerators = config?.string("accelerators").orEmpty().lowercase().split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val npuOnly = accelerators.isNotEmpty() && accelerators.all { it in setOf("npu", "tpu") }
    val variants = row.optJSONObject("socToModelFiles")
    val variant = variants?.keys()?.asSequence()?.firstOrNull { it.equals(soc, true) }?.let(variants::optJSONObject)
    if (variants != null && variant == null && npuOnly) return null
    val file = variant?.string("modelFile") ?: row.string("modelFile") ?: return null
    val repository = row.string("modelId").orEmpty()
    val revision = variant?.string("commitHash") ?: row.string("commitHash")
    val rawUrl = variant?.string("url") ?: row.string("url") ?: if (repositoryPattern.matches(repository) &&
        revision != null && file.split('/').none { it.isBlank() || it == "." || it == ".." }) {
        URI("https", "huggingface.co", "/$repository/resolve/$revision/$file", null).toASCIIString()
    } else null
    val url = rawUrl?.takeIf { runCatching { URI(it) }.getOrNull()?.let { uri ->
        uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null
    } == true }
    val filename = file.substringAfterLast('/')
    val known = GalleryCatalog.models.find { it.name == name && it.fileName == filename }
    val ids = row.optJSONArray("taskTypes").strings().toSet()
    val textMode = !npuOnly && !runtime.equals("aicore", true) && filename.endsWith(".litertlm", true) && ids.any {
        it in setOf("llm_chat", "llm_prompt_lab", "llm_medgemma_studio", "llm_tiny_garden", "llm_mobile_actions")
    }
    return RemoteGalleryModel(GalleryModel(name, filename, url,
        config?.optInt("maxContextLength")?.takeIf { it > 0 } ?: known?.contextTokens,
        config?.optInt("maxTokens")?.takeIf { it > 0 },
        localText = textMode && known?.localText != false,
        sizeBytes = (variant ?: row).optLong("sizeInBytes").takeIf { it > 0 },
        gated = known?.gated == true && url?.startsWith("https://huggingface.co/") == true,
    ), ids)
}

private fun JSONObject.string(key: String) = opt(key)?.takeIf { it is String }?.toString()?.takeIf { it.isNotBlank() }
private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else
    (0 until length()).mapNotNull { (opt(it) as? String)?.trim()?.takeIf(String::isNotEmpty) }

// Google's released 1.0.24 list contains trailing commas. Leave commas, quotes and escapes in string values intact.
private fun trimTrailingCommas(json: String): String = buildString(json.length) {
    var quoted = false
    var escaped = false
    for ((index, c) in json.withIndex()) {
        if (c == ',' && !quoted) {
            var next = index + 1
            while (next < json.length && json[next].isWhitespace()) next++
            if (next < json.length && json[next] in "]}") continue
        }
        append(c)
        when {
            escaped -> escaped = false
            quoted && c == '\\' -> escaped = true
            c == '"' -> quoted = !quoted
        }
    }
}
