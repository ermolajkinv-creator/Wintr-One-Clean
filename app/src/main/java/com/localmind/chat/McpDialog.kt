package com.localmind.chat

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private fun initialArguments(schema: JSONObject?): String {
    val properties = schema?.optJSONObject("properties") ?: return "{}"
    val required = schema.optJSONArray("required") ?: return "{}"
    val example = JSONObject()
    for (i in 0 until required.length()) {
        val key = required.getString(i)
        val type = properties.optJSONObject(key)?.optString("type")
        val placeholder: Any = when (type) {
            "string" -> ""
            "object" -> JSONObject()
            "array" -> JSONArray()
            else -> JSONObject.NULL
        }
        example.put(key, placeholder)
    }
    return example.toString(2)
}

@Composable
internal fun McpDialog(onClose: () -> Unit, onInsert: (String) -> Unit) {
    val context = LocalContext.current
    val settings = remember { context.getSharedPreferences("mcp", Context.MODE_PRIVATE) }
    var endpoint by remember { mutableStateOf(settings.getString("endpoint", "").orEmpty()) }
    var token by remember { mutableStateOf("") }
    var client by remember { mutableStateOf<McpClient?>(null) }
    var server by remember { mutableStateOf<McpServer?>(null) }
    var tools by remember { mutableStateOf(true) }
    var page by remember { mutableStateOf(McpPage(emptyList(), null)) }
    var selected by remember { mutableStateOf<McpItem?>(null) }
    var arguments by remember { mutableStateOf("{}") }
    var result by remember { mutableStateOf<McpResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    DisposableEffect(client) {
        val opened = client
        onDispose { opened?.close() }
    }

    fun request(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.localizedMessage?.take(500) ?: "Не удалось выполнить запрос MCP"
            } finally {
                busy = false
            }
        }
    }

    fun loadPage(showTools: Boolean, more: Boolean = false) {
        val connection = client ?: return
        val cursor = if (more) page.nextCursor ?: return else null
        request {
            val nextPage = withContext(Dispatchers.IO) { connection.list(showTools, cursor) }
            tools = showTools
            page = if (more) McpPage((page.items + nextPage.items).distinctBy { it.id }, nextPage.nextCursor) else nextPage
        }
    }

    fun connect() = request {
        val connection = McpClient(endpoint, token)
        client = connection
        try {
            val remote = withContext(Dispatchers.IO) { connection.initialize() }
            val catalog = if (remote.tools || remote.resources)
                withContext(Dispatchers.IO) { connection.list(remote.tools) } else McpPage(emptyList(), null)
            settings.edit().putString("endpoint", endpoint.trim()).apply()
            server = remote
            tools = remote.tools
            page = catalog
        } catch (e: Exception) {
            connection.close()
            client = null
            throw e
        }
    }

    fun submit() {
        val item = selected ?: return
        val connection = client ?: return
        result = null
        request {
            val input = if (item.schema == null || arguments.isBlank()) JSONObject() else try {
                JSONObject(arguments)
            } catch (_: Exception) {
                throw IllegalArgumentException("Аргументы должны быть JSON-объектом, например {\"query\": \"Android\"}.")
            }
            result = withContext(Dispatchers.IO) { connection.run(item, input) }
        }
    }

    val scroll = rememberScrollState()
    LaunchedEffect(selected?.id, server?.name) { scroll.scrollTo(0) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(selected?.title ?: server?.name ?: "Подключить MCP") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val remote = server
                val item = selected
                if (remote == null) {
                    OutlinedTextField(endpoint, { endpoint = it; token = "" }, label = { Text("Адрес MCP-сервера") },
                        placeholder = { Text("https://example.com/mcp") }, modifier = Modifier.fillMaxWidth(),
                        singleLine = true, enabled = !busy)
                    if (endpoint.isBlank()) TextButton(
                        enabled = !busy, onClick = { endpoint = "https://mcp.deepwiki.com/mcp"; token = "" }
                    ) { Text("Подставить адрес DeepWiki") }
                    OutlinedTextField(token, { token = it }, label = { Text("Bearer-токен, если нужен") },
                        supportingText = { Text("Токен хранится до закрытия окна.") },
                        visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                        singleLine = true, enabled = !busy)
                } else if (item == null) {
                    if (remote.tools || remote.resources) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (remote.tools) FilterChip(tools, { loadPage(true) }, enabled = !busy, label = { Text("Инструменты") })
                            if (remote.resources) FilterChip(!tools, { loadPage(false) }, enabled = !busy, label = { Text("Ресурсы") })
                        }
                        if (page.items.isEmpty()) Text("Список пуст.")
                        page.items.forEach { entry ->
                            TextButton(onClick = {
                                selected = entry
                                result = null
                                error = null
                                arguments = initialArguments(entry.schema)
                            }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(entry.title) }
                        }
                        if (page.nextCursor != null) OutlinedButton(onClick = { loadPage(tools, true) }, enabled = !busy) {
                            Text("Загрузить ещё")
                        }
                    } else Text("Сервер не объявил доступных инструментов или ресурсов.")
                    TextButton(onClick = {
                        client?.close()
                        client = null
                        token = ""
                        server = null
                        error = null
                    }, enabled = !busy) { Text("Сменить сервер") }
                } else {
                    if (item.description.isNotBlank()) Text(item.description.take(1200))
                    if (item.schema != null) {
                        var showSchema by remember(item.id) { mutableStateOf(false) }
                        TextButton(onClick = { showSchema = !showSchema }) { Text(if (showSchema) "Скрыть схему" else "Схема аргументов") }
                        if (showSchema) SelectionContainer { Text(item.schema.toString(2).take(8000), style = MaterialTheme.typography.bodySmall) }
                        OutlinedTextField(arguments, { arguments = it; result = null }, enabled = !busy,
                            modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 6, label = { Text("Аргументы JSON") })
                    } else SelectionContainer { Text(item.id, style = MaterialTheme.typography.bodySmall) }
                    Button(onClick = ::submit, enabled = !busy) {
                        Text(if (item.schema != null) "Вызвать инструмент" else "Прочитать ресурс")
                    }
                    result?.let { output ->
                        Text(if (output.error) "Инструмент вернул ошибку" else "Ответ сервера", style = MaterialTheme.typography.titleSmall)
                        if (output.text.isBlank()) Text("Сервер не вернул текст.")
                        else {
                            SelectionContainer { Text(output.text.take(8000)) }
                            if (output.text.length > 8000) Text("Показаны первые 8000 символов.", style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = { onInsert(output.text.take(8000)) }) { Text("Вставить в черновик") }
                        }
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (server == null) TextButton(onClick = ::connect, enabled = !busy && endpoint.isNotBlank()) { Text("Подключить") }
            else if (selected != null) TextButton(enabled = !busy, onClick = {
                selected = null; result = null; error = null
            }) { Text("К списку") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Закрыть") } }
    )
}
