package com.localmind.chat

import org.json.JSONObject
import java.io.BufferedReader
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

internal data class McpItem(val id: String, val title: String, val description: String, val schema: JSONObject?)
internal data class McpPage(val items: List<McpItem>, val nextCursor: String?)
internal data class McpServer(val name: String, val tools: Boolean, val resources: Boolean)
internal data class McpResult(val text: String, val error: Boolean)

/** A single Streamable HTTP session. The caller serializes requests on a worker thread. */
internal class McpClient(address: String, private val token: String = "") {
    private val endpoint: URL
    private val active = AtomicReference<HttpURLConnection?>()
    private val closed = AtomicBoolean()
    private val nextId = AtomicInteger()
    @Volatile private var session: String? = null
    @Volatile private var version: String? = null
    private val supported = listOf("2025-11-25", "2025-06-18", "2025-03-26")

    init {
        val uri = URI(address.trim())
        val loopback = uri.host.equals("localhost", true) || uri.host == "127.0.0.1"
        require(uri.host != null && uri.userInfo == null && uri.fragment == null &&
            (uri.scheme.equals("https", true) || (loopback && uri.scheme.equals("http", true)))) {
            "Введите HTTPS-адрес MCP. Для localhost или 127.0.0.1 можно использовать HTTP."
        }
        require(token.none { it.isISOControl() }) { "Проверьте формат токена" }
        endpoint = uri.toURL()
    }

    fun initialize(): McpServer {
        val result = call("initialize", JSONObject()
            .put("protocolVersion", supported.first())
            .put("capabilities", JSONObject())
            .put("clientInfo", JSONObject().put("name", "LocalMind").put("version", "1.9.0")))
        val negotiated = result.getString("protocolVersion")
        if (negotiated !in supported) throw IOException("Версия MCP сервера пока не поддерживается.")
        version = negotiated
        exchange(JSONObject().put("jsonrpc", "2.0").put("method", "notifications/initialized"), null)
        val capabilities = result.getJSONObject("capabilities")
        val info = result.getJSONObject("serverInfo")
        return McpServer(info.optString("title").ifBlank { info.getString("name") },
            capabilities.has("tools"), capabilities.has("resources"))
    }

    fun list(tools: Boolean, cursor: String? = null): McpPage {
        val kind = if (tools) "tools" else "resources"
        val result = call("$kind/list", cursor?.let { JSONObject().put("cursor", it) })
        val entries = result.getJSONArray(kind)
        val items = (0 until entries.length()).map { position ->
            val entry = entries.getJSONObject(position)
            val name = entry.getString("name")
            val title = entry.optString("title").ifBlank { name }
            val key = if (tools) name else entry.getString("uri")
            McpItem(key, title, entry.optString("description"), if (tools) entry.getJSONObject("inputSchema") else null)
        }
        return McpPage(items, result.optString("nextCursor").takeIf { it.isNotBlank() && it != "null" })
    }

    fun run(item: McpItem, arguments: JSONObject): McpResult {
        val tool = item.schema != null
        val result = if (tool) call("tools/call", JSONObject().put("name", item.id).put("arguments", arguments))
            else call("resources/read", JSONObject().put("uri", item.id))
        val contents = result.optJSONArray(if (tool) "content" else "contents")
        val text = buildList {
            if (contents != null) for (i in 0 until contents.length()) {
                val block = contents.optJSONObject(i) ?: continue
                val value = block.optString("text").ifBlank {
                    block.optJSONObject("resource")?.optString("text").orEmpty()
                }
                if (value.isNotBlank()) add(value)
            }
            if (isEmpty()) result.optJSONObject("structuredContent")?.let { add(it.toString(2)) }
        }.joinToString("\n\n")
        return McpResult(text, result.optBoolean("isError"))
    }

    private fun call(method: String, params: JSONObject? = null): JSONObject {
        val id = nextId.incrementAndGet()
        val message = JSONObject().put("jsonrpc", "2.0").put("id", id).put("method", method)
        if (params != null) message.put("params", params)
        val reply = exchange(message, id) ?: throw IOException("Сервер не вернул ответ MCP")
        reply.optJSONObject("error")?.let { throw IOException(it.optString("message", "Ошибка MCP").take(500)) }
        return reply.getJSONObject("result")
    }

    private fun connection(method: String): HttpURLConnection =
        (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            instanceFollowRedirects = false
            connectTimeout = 12_000
            readTimeout = 40_000
            setRequestProperty("Accept", "application/json, text/event-stream")
            version?.let { setRequestProperty("MCP-Protocol-Version", it) }
            session?.let { setRequestProperty("Mcp-Session-Id", it) }
            if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer $token")
        }

    private fun exchange(message: JSONObject, id: Int?): JSONObject? {
        val http = connection("POST")
        active.set(http)
        try {
            if (closed.get()) throw IOException("Соединение с MCP закрыто")
            http.doOutput = true
            http.setRequestProperty("Content-Type", "application/json")
            val bytes = message.toString().toByteArray(Charsets.UTF_8)
            http.setFixedLengthStreamingMode(bytes.size)
            http.outputStream.use { it.write(bytes) }
            val status = http.responseCode
            if (status !in 200..299) throw IOException(when (status) {
                401, 403 -> "MCP-сервер отклонил доступ (HTTP $status). Проверьте токен и права."
                404 -> "MCP вернул HTTP 404. Проверьте адрес или подключитесь заново."
                429 -> "MCP-сервер временно ограничил частоту запросов (HTTP 429)."
                else -> "MCP-сервер вернул HTTP $status. Проверьте адрес Streamable HTTP."
            })
            if (message.optString("method") == "initialize") {
                val sid = http.getHeaderField("Mcp-Session-Id")
                if (sid != null && (sid.isEmpty() || sid.any { it.code !in 33..126 })) {
                    throw IOException("Некорректный идентификатор сеанса MCP")
                }
                session = sid
            }
            if (id == null) return null
            return BoundedMcpStream(http.inputStream).bufferedReader(Charsets.UTF_8).use { reader ->
                val reply = when (http.contentType.orEmpty().substringBefore(';').trim().lowercase()) {
                    "application/json" -> JSONObject(reader.readText())
                    "text/event-stream" -> readEvent(reader, id)
                    else -> throw IOException("Сервер вернул неизвестный формат. Нужен MCP Streamable HTTP.")
                }
                if (reply.optString("jsonrpc") != "2.0" || reply.opt("id") != id) {
                    throw IOException("Ответ MCP не соответствует запросу")
                }
                reply
            }
        } finally {
            active.compareAndSet(http, null)
            http.disconnect()
        }
    }

    private fun readEvent(reader: BufferedReader, id: Int): JSONObject {
        val data = mutableListOf<String>()
        while (true) {
            val line = reader.readLine()
            if (line.isNullOrEmpty()) {
                if (data.isNotEmpty()) {
                    val body = data.joinToString("\n")
                    data.clear()
                    if (body.isNotBlank()) {
                        val event = JSONObject(body)
                        if (event.opt("id") == id && !event.has("method")) return event
                    }
                }
                if (line == null) throw IOException("Поток MCP завершился до ответа сервера")
            } else if (line.startsWith("data:")) {
                data += line.substring(5).removePrefix(" ")
            }
        }
    }

    fun close() {
        if (!closed.compareAndSet(false, true)) return
        active.getAndSet(null)?.disconnect()
        if (session != null) {
            kotlin.concurrent.thread(name = "LocalMind-MCP-close", isDaemon = true) {
                runCatching {
                    val http = connection("DELETE")
                    try { http.responseCode } finally { http.disconnect() }
                }
            }
        }
    }
}

/** Limits bytes before line/JSON decoding, including events that never contain a newline. */
private class BoundedMcpStream(input: InputStream) : FilterInputStream(input) {
    private var remaining = 2 * 1024 * 1024
    private val start = System.nanoTime()
    private fun count(n: Int): Int {
        if (n > 0) remaining -= n
        if (remaining < 0) throw IOException("Ответ MCP больше 2 МБ")
        if (System.nanoTime() - start > TimeUnit.SECONDS.toNanos(90)) throw IOException("Время ожидания MCP истекло")
        return n
    }
    override fun read(): Int {
        val value = super.read()
        count(if (value < 0) 0 else 1)
        return value
    }
    override fun read(bytes: ByteArray, offset: Int, length: Int): Int =
        count(super.read(bytes, offset, minOf(length, remaining + 1)))
}
