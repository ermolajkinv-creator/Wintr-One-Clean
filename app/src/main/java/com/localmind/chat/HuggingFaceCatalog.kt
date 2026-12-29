package com.localmind.chat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.Serializable
import java.net.URI
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection

internal enum class HubFormat(val label: String, val tag: String, val extension: String) {
    LITERT("LiteRT-LM", "litert-lm", ".litertlm"),
    GGUF("GGUF", "gguf", ".gguf");

    fun accepts(path: String): Boolean {
        if (!path.endsWith(extension, ignoreCase = true)) return false
        if (this == LITERT) return true
        val name = path.substringAfterLast('/').lowercase()
        return !name.startsWith("mmproj") && !name.startsWith("imatrix") && !name.startsWith("mtp-") &&
            !name.matches(Regex(".*-[0-9]{5}-of-[0-9]{5}\\.gguf"))
    }
}

internal data class HubRepository(val id: String, val revision: String, val fileCount: Int, val format: HubFormat = HubFormat.LITERT) : Serializable
internal data class HubPage(val repositories: List<HubRepository>, val next: URI?)
internal data class HubFile(val path: String, val bytes: Long?, val downloadUrl: String)

internal object HuggingFaceCatalog {
    private const val HOST = "huggingface.co"
    private const val MODELS = "/api/models"
    private val nextLink = Regex("""<([^>]+)>\s*;\s*rel="next"\s*(?:,|$)""")
    private val repoPart = Regex("[A-Za-z0-9_-][A-Za-z0-9._-]*")
    private val commit = Regex("[a-fA-F0-9]{40}")

    suspend fun search(query: String, next: URI?, format: HubFormat): HubPage = withContext(Dispatchers.IO) {
        val uri = next ?: URI("https://$HOST$MODELS?filter=${format.tag}&gated=false&sort=downloads&limit=24" +
            "&expand=siblings&expand=gated&expand=sha&search=" + URLEncoder.encode(query, "UTF-8"))
        require(isListUri(uri))
        val (body, link) = request(uri)
        parsePage(JSONArray(body), link, format)
    }

    suspend fun files(repo: HubRepository): List<HubFile> = withContext(Dispatchers.IO) {
        val uri = URI("https", HOST, "$MODELS/${repo.id}/revision/${repo.revision}", "blobs=true", null)
        val (body, _) = request(uri)
        parseFiles(repo, JSONObject(body))
    }

    internal fun parsePage(array: JSONArray, link: String?, format: HubFormat = HubFormat.LITERT): HubPage {
        val repositories = buildList {
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                val id = item.getString("id")
                val revision = item.optString("sha")
                if (!validRepository(id) || !commit.matches(revision) ||
                    item.optString("gated", "false") != "false" || item.optBoolean("private")) continue
                val count = modelFiles(item, format).size
                if (count > 0) add(HubRepository(id, revision, count, format))
            }
        }
        val next = link?.let { nextLink.find(it)?.groupValues?.get(1) }
            ?.let { runCatching { URI(it) }.getOrNull() }?.takeIf(::isListUri)
        return HubPage(repositories, next)
    }

    internal fun parseFiles(repo: HubRepository, details: JSONObject): List<HubFile> {
        require(validRepository(repo.id) && commit.matches(repo.revision))
        return modelFiles(details, repo.format).map { file ->
            val path = file.getString("rfilename")
            val uri = URI("https", HOST, "/${repo.id}/resolve/${repo.revision}/$path", null, null)
            val size = file.optLong("size", -1)
            HubFile(path, size.takeIf { it >= 0 }, uri.toASCIIString())
        }
    }

    private fun validRepository(id: String): Boolean {
        val parts = id.split('/')
        return parts.size in 1..2 && parts.all(repoPart::matches)
    }

    private fun modelFiles(item: JSONObject, format: HubFormat): List<JSONObject> {
        val siblings = item.optJSONArray("siblings") ?: return emptyList()
        return buildList {
            for (i in 0 until siblings.length()) {
                val entry = siblings.getJSONObject(i)
                val path = entry.optString("rfilename")
                if (format.accepts(path) &&
                    path.split('/').none { it.isEmpty() || it == "." || it == ".." }) add(entry)
            }
        }
    }

    private fun isListUri(uri: URI) = uri.scheme == "https" && uri.host == HOST &&
        uri.userInfo == null && uri.port == -1 && uri.rawPath == MODELS && uri.fragment == null

    private fun request(uri: URI): Pair<String, String?> {
        val connection = uri.toURL().openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 12_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "LocalMind/Android")
            when (val code = connection.responseCode) {
                200 -> return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() } to
                    connection.getHeaderField("Link")
                401, 403 -> throw IOException("Для этой модели нужен доступ на Hugging Face.")
                404 -> throw IOException("Эта версия модели больше недоступна.")
                429 -> throw IOException("Hugging Face получил слишком много запросов. Попробуйте чуть позже.")
                else -> throw IOException("Hugging Face вернул HTTP $code.")
            }
        } finally {
            connection.disconnect()
        }
    }
}
