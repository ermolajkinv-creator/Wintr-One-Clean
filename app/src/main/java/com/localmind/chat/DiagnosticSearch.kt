package com.localmind.chat

import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder

/** Public issue reports are a last resort for an identifiable diagnostic. Only cite an actual match. */
internal object DiagnosticSearch {
    private val code = Regex("""\b(?:(?i:ERR_[A-Z0-9_]+|0x[0-9A-F]{6,16}|E(?:CONNRESET|CONNREFUSED|NOENT|ACCES))|[A-Za-z][A-Za-z0-9_.]*(?:Exception|Error))\b""")
    private val quoted = Regex("""["«“]([^"»”]{5,150})["»”]""")
    private val diagnostic = Regex("""couldn't|cannot|could not|failed to|unable to|not found|permission denied|exception|error|ошибк|отказано в доступе|не удалось""", RegexOption.IGNORE_CASE)
    private val startsWithFailure = Regex("""^(?:couldn't|cannot|could not|failed to|unable to|permission denied|не удалось)\s""", RegexOption.IGNORE_CASE)
    private val platform = Regex("""\b(?:Android|Windows|Linux|macOS|Ubuntu|iOS)\b""", RegexOption.IGNORE_CASE)
    private val technical = Regex("""\b(?:system|android|linux|windows|file|driver|disk|network|kernel|module|library|database|server|connection|permission|package|boot|install|application|систем[а-я]*|файл[а-я]*|драйвер[а-я]*|приложени[а-я]*|сервер[а-я]*)\b""", RegexOption.IGNORE_CASE)
    private val issueUrl = Regex("""https://github\.com/[A-Za-z0-9_-]+/[A-Za-z0-9_.-]+/issues/[1-9]\d*""")
    private val markdownLink = Regex("""\[([^\]\n]{1,250})\]\(https?://[^\s)]{1,1000}\)""")
    private val whitespace = Regex("""[\p{Z}\s\p{Cc}\p{Cf}]+""")

    private fun plain(text: String): String = markdownLink.replace(text, "$1")
        .replace("`", "").replace('’', '\'').replace(whitespace, " ").trim()

    suspend fun search(query: String, read: suspend (URI) -> String): List<WebSource> {
        val text = plain(query)
        val hasTechnicalContext = technical.containsMatchIn(text) || platform.containsMatchIn(text)
        val phrase = quoted.findAll(text).map { it.groupValues[1] }
            .firstOrNull { diagnostic.containsMatchIn(it) && it.contains(' ') && hasTechnicalContext }
        val anchor = phrase ?: code.find(text)?.value
            ?: text.takeIf { hasTechnicalContext && it.length in 8..150 && startsWithFailure.containsMatchIn(it) }?.trimEnd('.', '?', '!')
            ?: return emptyList()
        val os = platform.find(text)?.value?.takeUnless { anchor.contains(it, ignoreCase = true) }
        val keywords = listOfNotNull("\"$anchor\"", os, "in:title,body", "is:issue").joinToString(" ")
        val url = URI("https://api.github.com/search/issues?q=" + URLEncoder.encode(keywords, "UTF-8") + "&per_page=6")
        val items = JSONObject(read(url)).getJSONArray("items")
        return buildList {
            for (i in 0 until minOf(items.length(), 6)) {
                val issue = items.optJSONObject(i) ?: continue
                val link = issue.optString("html_url")
                if (!issueUrl.matches(link)) continue
                val title = plain(issue.optString("title")).take(160)
                if (title.isBlank()) continue
                val body = plain(issue.optString("body").take(65_536))
                val index = body.indexOf(anchor, ignoreCase = true)
                val excerpt = if (index >= 0) {
                    val start = (index - 60).coerceAtLeast(0)
                    body.substring(start, minOf(body.length, start + 400))
                } else {
                    if (!title.contains(anchor, ignoreCase = true)) continue
                    title
                }
                add(WebSource(title, link, excerpt))
            }
        }
    }
}
