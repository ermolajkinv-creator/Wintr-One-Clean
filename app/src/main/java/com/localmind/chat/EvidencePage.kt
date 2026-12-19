package com.localmind.chat

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.Proxy
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

internal object EvidencePage {
    private const val maxBytes = 200 * 1024
    private val dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> =
            Dns.SYSTEM.lookup(hostname).filter(::isPublicAddress).ifEmpty {
                throw UnknownHostException("Нет публичного адреса")
            }
    }
    private val client by lazy {
        OkHttpClient.Builder().dns(dns).proxy(Proxy.NO_PROXY)
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            .connectTimeout(2, TimeUnit.SECONDS).readTimeout(2500, TimeUnit.MILLISECONDS)
            .callTimeout(3500, TimeUnit.MILLISECONDS).build()
    }

    /** Reject special-purpose ranges in addition to the limited checks on InetAddress. */
    internal fun isPublicAddress(address: InetAddress): Boolean {
        val bytes = address.address.map { it.toInt() and 255 }
        val (a, b, c) = bytes
        if (bytes.size == 4) return !(a == 0 || a == 10 || a == 127 || a >= 224 ||
            a == 100 && b in 64..127 || a == 169 && b == 254 || a == 172 && b in 16..31 ||
            a == 192 && (b == 168 || b == 0 && c in setOf(0, 2) || b == 88 && c == 99) ||
            a == 198 && (b in 18..19 || b == 51 && c == 100) || a == 203 && b == 0 && c == 113)
        // Accept global unicast only. Excludes link-local, ULA, mapped addresses, NAT64 and multicast.
        if (bytes.size != 16 || a !in 0x20..0x3f) return false
        return !(a == 0x20 && (b == 0x02 || b == 0x01 &&
            (c <= 1 || c == 0x0d && bytes[3] == 0xb8)) ||
            a == 0x3f && (b == 0xfe || b == 0xff && c < 0x10))
    }

    internal fun publicUrl(raw: String): HttpUrl? {
        if (raw.length !in 1..4096) return null
        val uri = runCatching { URI(raw) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme !in setOf("http", "https") || uri.userInfo != null || uri.host == null) return null
        val url = raw.toHttpUrlOrNull() ?: return null
        if (url.port != (if (scheme == "https") 443 else 80)) return null
        val host = url.host.trimEnd('.')
        // OkHttp may skip Dns.lookup for IP literals. Only domain names are eligible.
        if ('.' !in host || ':' in host || host.substringAfterLast('.').none(Char::isLetter) ||
            listOf(".local", ".localhost", ".internal", ".arpa", ".onion").any(host::endsWith)) return null
        return url.newBuilder().scheme("https").port(443).fragment(null).build()
    }

    suspend fun read(query: String, candidate: WebSource): WebSource? {
        if (query.isBlank()) return null
        val url = publicUrl(candidate.url) ?: return null
        val request = Request.Builder().url(url).header("Accept", "text/html, application/xhtml+xml")
            .header("User-Agent", "LocalMind/1.9.1 (Android)").build()
        return withTimeoutOrNull(4000) {
            suspendCancellableCoroutine { continuation ->
                val call = client.newCall(request)
                continuation.invokeOnCancellation { call.cancel() }
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) = continuation.resume(null)
                    override fun onResponse(call: Call, response: Response) {
                        val evidence = response.use {
                            try {
                                if (continuation.isActive) passage(it, query, candidate, url) else null
                            } catch (_: IOException) {
                                null
                            } catch (_: IllegalArgumentException) {
                                null
                            }
                        }
                        continuation.resume(evidence)
                    }
                })
            }
        }
    }

    private fun passage(response: Response, query: String, source: WebSource, url: HttpUrl): WebSource? {
        if (response.code != 200) return null
        val body = response.body ?: return null
        val type = body.contentType() ?: return null
        if (!(type.type == "text" && type.subtype == "html" || type.type == "application" && type.subtype == "xhtml+xml")) return null
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        val input = body.byteStream() // OkHttp transparently decodes gzip. The cap applies after decoding.
        while (bytes.size() < maxBytes) {
            val n = input.read(buffer, 0, minOf(buffer.size, maxBytes - bytes.size()))
            if (n <= 0) break
            bytes.write(buffer, 0, n)
        }
        val doc = Jsoup.parse(bytes.toByteArray().inputStream(), type.charset()?.name(), url.toString())
        return extract(query, doc)?.let { source.copy(url = url.toString(), snippet = it) }
    }

    private val word = Regex("""[\p{L}\p{N}]{3,}""")
    private val generic = setOf("как", "что", "это", "или", "чего", "почему", "когда", "можно", "при", "чем",
        "the", "how", "what", "why", "with", "and", "can", "for", "does", "who")
    private fun terms(text: String) = word.findAll(text.lowercase().replace('ё', 'е')).map { it.value }.filterNot { it in generic }

    internal fun extract(query: String, page: Document): String? {
        val heading = listOf(page.selectFirst("h1")?.text().orEmpty(), page.title()).distinct().joinToString(" ").take(420)
        fun supportsQuery(text: String): Boolean = SearchRelevance.rank(query,
            listOf(WebSource(heading, "https://evidence.invalid/", text)), limit = 1).isNotEmpty()
        page.select("script, style, form, iframe, noscript, nav, header, footer, aside, template, [hidden], [aria-hidden=true], [role=navigation], .cookie-banner, .advertisement, .related-posts").remove()
        val main = page.selectFirst("article") ?: page.selectFirst("main, [role=main]") ?: page.body()
        val keys = terms(query).map { if (it.length >= 5) it.take(it.length - 1) else it }.toSet()
        if (keys.isEmpty()) return null
        val structured = main.select("[itemprop~=^(?i:recipeInstructions)$]").toSet()
        val recipeTitleMatches = structured.isNotEmpty() && heading.isNotBlank() && supportsQuery("")
        val paragraphs = main.select("p, ol, li")
        for (element in structured.asSequence() + paragraphs.asSequence()) {
            val text = element.text().trim()
            if (text.length < 45 || text.count(Char::isLetter) < 20) continue
            if (element.select("a").sumOf { it.text().length } > text.length / 2) continue
            val window = text.take(400)
            val fragment = if (text.length > window.length) window.substringBeforeLast(' ', window) else window
            val relevant = recipeTitleMatches && element in structured || terms(fragment).any { w -> keys.any(w::startsWith) }
            if (relevant && supportsQuery(fragment)) return fragment
        }
        return null
    }
}
