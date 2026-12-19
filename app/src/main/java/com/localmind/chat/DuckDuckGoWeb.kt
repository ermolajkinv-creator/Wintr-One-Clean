package com.localmind.chat

import org.jsoup.Jsoup
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/** User-initiated searches in DuckDuckGo's static HTML interface. Only the result page is requested. */
internal object DuckDuckGoWeb {
    private val endpoint = URI("https://html.duckduckgo.com/html/")
    private val redirectHosts = setOf("duckduckgo.com", "www.duckduckgo.com", "html.duckduckgo.com")
    private val whitespace = Regex("""[\p{Z}\s\p{Cc}\p{Cf}]+""")

    suspend fun search(query: String, read: suspend (URI) -> String): List<WebSource> {
        val url = URI("$endpoint?q=" + URLEncoder.encode(query, "UTF-8"))
        return parse(read(url))
    }

    internal fun parse(html: String): List<WebSource> {
        val page = Jsoup.parse(html)
        if (page.selectFirst("#challenge-form, .anomaly-modal, form[action*=anomaly]") != null) {
            throw IOException("DuckDuckGo запросил проверку браузера.")
        }
        if (page.selectFirst(".no-results, .no-results__message") != null) return emptyList()
        val rows = page.select(".result")
        if (rows.isEmpty()) throw IOException("DuckDuckGo вернул страницу без списка результатов.")
        val found = mutableListOf<WebSource>()
        val urls = mutableSetOf<String>()
        for (row in rows) {
            if (row.hasClass("result--ad") || row.selectFirst(".result__badge--ad") != null) continue
            val link = row.selectFirst("a.result__a[href]") ?: continue
            val url = destination(link.attr("href")) ?: continue
            val title = link.text().clean(160)
            val snippet = row.selectFirst(".result__snippet")?.text()?.clean(400).orEmpty()
            if (title.isNotEmpty() && snippet.isNotEmpty() && urls.add(url)) {
                found.add(WebSource(title, url, snippet))
                if (found.size >= 24) break
            }
        }
        return found
    }

    private fun String.clean(limit: Int) = replace(whitespace, " ").trim().take(limit).trimEnd()

    /** Unwrap the public result redirect locally, without following it or fetching destination pages. */
    private fun destination(href: String): String? {
        if (href.length !in 1..8192) return null
        return try {
            val link = endpoint.resolve(href)
            val target = if (link.host?.lowercase() in redirectHosts) {
                if (link.path.trimEnd('/') != "/l") return null
                val encoded = link.rawQuery.orEmpty().split('&').firstOrNull { it.startsWith("uddg=") } ?: return null
                URI(URLDecoder.decode(encoded.substringAfter('='), "UTF-8"))
            } else link
            target.toString().takeIf {
                it.length <= 4096 && target.scheme?.lowercase() in setOf("https", "http") &&
                    !target.host.isNullOrBlank() && target.host.lowercase() !in redirectHosts &&
                    target.userInfo == null && (target.port == -1 || target.port in 1..65535)
            }
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: java.net.URISyntaxException) {
            null
        }
    }
}
