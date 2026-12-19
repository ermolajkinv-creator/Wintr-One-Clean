package com.localmind.chat

import org.json.JSONException
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.text.BreakIterator
import java.util.Locale
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

internal object WikimediaSearch {
    private const val snippetLimit = 400
    private val spaces = Regex("""[\p{Z}\s\p{Cc}\p{Cf}]+""")
    private val cyrillic = Regex("""\p{IsCyrillic}""")

    private val authorship = Regex(
        """^(?:(?:подскажи(?:те)?|скажи(?:те)?|пожалуйста|please(?: tell me)?)[, ]+)?(?:кто (?:написал|создал|изобр[её]л|основал|снял)|who (?:wrote|created|invented|founded|directed))\s+""",
        RegexOption.IGNORE_CASE
    )

    /** Wikipedia's indexed passages and the text of the top article are complementary, e.g. for factual questions. */
    suspend fun search(query: String, read: suspend (URI) -> String): List<WebSource> {
        val language = if (cyrillic.containsMatchIn(query)) "ru" else "en"
        val domain = "$language.wikipedia.org"
        val original = query.trim()
        val name = authorship.find(original)?.let { original.substring(it.range.last + 1).trimEnd('?', '!', ' ') }?.takeIf { it.isNotBlank() }
        val topic = name ?: original
        val search = URI("https://$domain/w/rest.php/v1/search/page?limit=12&q=" + URLEncoder.encode(topic, "UTF-8"))
        val pages = JSONObject(read(search)).getJSONArray("pages")
        val results = linkedMapOf<Long, WebSource>()
        for (i in 0 until minOf(pages.length(), 12)) {
            val page = pages.optJSONObject(i) ?: continue
            val id = page.optLong("id")
            val title = clean(page.textOrEmpty("title")).take(160)
            if (id <= 0 || title.isBlank()) continue
            val excerpt = clean(Jsoup.parseBodyFragment(page.textOrEmpty("excerpt").take(4096)).text())
            val description = clean(page.textOrEmpty("description"))
            results[id] = WebSource(title, "https://$domain/?curid=$id", (excerpt.ifBlank { description }).take(snippetLimit))
        }
        if (results.isEmpty()) return emptyList()
        // The film or game with the same name can credit a different author than the named work.
        val exact = name?.let { subject -> results.filterValues { titleKey(it.title) == titleKey(subject) } }
        val selected = if (exact.isNullOrEmpty()) results else exact
        // Full-article extracts are limited to one page per request by MediaWiki. The first
        // 1,200 characters can include an explanation or specifications beyond a short lead.
        val extracts = coroutineScope {
            selected.keys.take(2).map { id ->
                async { id to articleText(id, domain, read) }
            }.awaitAll().toMap()
        }
        return selected.mapNotNull { (id, source) ->
            selectPassage(query, source, clean(extracts[id].orEmpty()), Locale.forLanguageTag(language))
        }
    }

    private suspend fun articleText(id: Long, domain: String, read: suspend (URI) -> String): String? {
        val url = URI("https://$domain/w/api.php?action=query&format=json&prop=extracts&explaintext=1&exchars=1200&pageids=$id")
        return try {
            withTimeoutOrNull(2200) {
                JSONObject(read(url)).getJSONObject("query").getJSONObject("pages")
                    .optJSONObject(id.toString())?.textOrEmpty("extract")?.take(1800)
            }
        } catch (_: IOException) {
            null
        } catch (_: JSONException) {
            null
        }
    }

    private fun titleKey(text: String) = clean(text).trim('"', '«', '»', '“', '”').lowercase(Locale.ROOT)

    private fun JSONObject.textOrEmpty(key: String) = if (isNull(key)) "" else optString(key)

    private fun clean(text: String) = text.replace("\u0301", "").replace(spaces, " ").trim()

    private fun selectPassage(query: String, source: WebSource, lead: String, locale: Locale): WebSource? {
        if (lead.isEmpty()) return source.takeIf { it.snippet.isNotBlank() }
        val sentences = BreakIterator.getSentenceInstance(locale).apply { setText(lead) }
        val options = mutableListOf<WebSource>()
        // A matched section heading and its opening sentence often contain exactly the explanation.
        for (heading in Regex("""={2,} [^=]+? ={2,} """).findAll(lead)) {
            options.add(source.copy(snippet = (heading.value.trim('=', ' ') + ". " + lead.substring(heading.range.last + 1)).take(snippetLimit)))
        }
        var start = sentences.first()
        while (start < lead.length && start != BreakIterator.DONE) {
            // Keep the passage continuous. Adjacent words from disconnected paragraphs are not a quote.
            val remaining = lead.substring(start)
            val end = if (remaining.length <= snippetLimit) remaining.length else
                remaining.lastIndexOf(' ', snippetLimit).takeIf { it > 0 } ?: snippetLimit
            options.add(source.copy(snippet = remaining.take(end).trimEnd()))
            start = sentences.next()
        }
        val original = source.takeIf { it.snippet.isNotBlank() }
        if (original != null) options.add(original)
        return SearchRelevance.rank(query, options, 1).firstOrNull() ?: original ?: options.firstOrNull()
    }
}
