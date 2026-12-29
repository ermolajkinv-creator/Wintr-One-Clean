package com.localmind.chat

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException

@Composable
internal fun HuggingFaceBrowser(onClose: () -> Unit, onDownload: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf<HubRepository?>(null) }
    var manual by rememberSaveable { mutableStateOf(false) }
    var format by rememberSaveable { mutableStateOf(HubFormat.LITERT) }
    val term = query.trim()
    val focus = LocalFocusManager.current
    val listState = key(term, format) { rememberLazyListState() }
    var results by remember(term, format) { mutableStateOf(HubPage(emptyList(), null)) }
    var cursor by remember(term, format) { mutableStateOf<URI?>(null) }
    var attempt by remember(term, format) { mutableIntStateOf(0) }
    var loading by remember(term, format) { mutableStateOf(true) }
    var error by remember(term, format) { mutableStateOf<String?>(null) }

    LaunchedEffect(term, format, cursor, attempt) {
        loading = true
        error = null
        try {
            if (cursor == null && term.isNotEmpty()) delay(350)
            val page = HuggingFaceCatalog.search(term, cursor, format)
            results = HubPage((results.repositories + page.repositories).distinctBy { it.id }, page.next)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = catalogError(failure)
        } finally {
            loading = false
        }
    }

    fun back() {
        if (selected != null) selected = null else onClose()
    }
    BackHandler(enabled = !manual) { back() }
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxSize().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = ::back) { Text("Назад") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { manual = true }) { Text("По ссылке") }
                }
                val repo = selected
                if (repo == null) {
                    Text("Каталог Hugging Face", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HubFormat.values().forEach { option ->
                            FilterChip(selected = format == option, onClick = { format = option }, label = { Text(option.label) })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true,
                        label = { Text("Поиск моделей") }, placeholder = { Text("Например, Qwen") },
                        modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }))
                    LazyColumn(state = listState, modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 12.dp)) {
                        if (format == HubFormat.GGUF && term.isEmpty()) {
                            item { Text("Для телефона", style = MaterialTheme.typography.titleMedium) }
                            items(phoneModels, key = { it.first }) { (name, url) ->
                                TextButton(onClick = { onDownload(url) }) { Text(name) }
                            }
                            item { HorizontalDivider() }
                        }
                        items(results.repositories, key = { it.id }) { entry ->
                            Column(Modifier.fillMaxWidth().clickable {
                                focus.clearFocus()
                                selected = entry
                            }.padding(vertical = 12.dp, horizontal = 4.dp)) {
                                Text(entry.id, style = MaterialTheme.typography.titleMedium)
                                Text("Файлов ${format.extension} · ${entry.fileCount}", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            HorizontalDivider()
                        }
                        item {
                            when {
                                loading -> CatalogProgress("Загружаем каталог…")
                                error != null -> CatalogRetry(error.orEmpty()) { attempt++ }
                                results.repositories.isEmpty() -> Text(if (results.next == null)
                                    "Моделей по этому запросу не найдено." else "На этой странице нет подходящих файлов.")
                            }
                            results.next?.let { next ->
                                if (!loading && error == null) TextButton(onClick = { cursor = next }) { Text("Показать ещё") }
                            }
                        }
                    }
                } else key(repo) {
                    RepositoryFiles(repo, onDownload)
                }
            }
        }
    }
    if (manual) HuggingFaceDialog(onDismiss = { manual = false }, onDownload = onDownload)
}

@Composable
private fun RepositoryFiles(repo: HubRepository, onDownload: (String) -> Unit) {
    val context = LocalContext.current
    var files by remember { mutableStateOf<List<HubFile>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var fileQuery by rememberSaveable(repo.id) { mutableStateOf("") }
    LaunchedEffect(repo.id, attempt) {
        error = null
        try {
            files = HuggingFaceCatalog.files(repo)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = catalogError(failure)
        }
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Text(repo.id, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text("Чат работает на CPU. Выберите подходящий файл. После загрузки он станет моделью чата.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            when {
                error != null -> CatalogRetry(error.orEmpty()) { attempt++ }
                files == null -> CatalogProgress("Загружаем список файлов…")
                files?.isEmpty() == true -> Text("В этой версии нет подходящих файлов.")
            }
        }
        if (files.orEmpty().size > 1) item {
            OutlinedTextField(fileQuery, { fileQuery = it }, singleLine = true,
                label = { Text("Найти файл модели") }, placeholder = { Text("Например, Q4_K_M") },
                modifier = Modifier.fillMaxWidth())
        }
        val visible = files.orEmpty().filter { it.path.contains(fileQuery.trim(), ignoreCase = true) }
        if (!files.isNullOrEmpty() && visible.isEmpty()) item {
            TextButton(onClick = { fileQuery = "" }) { Text("Файл не найден · сбросить поиск") }
        }
        items(visible, key = { it.path }) { file ->
            ListItem(
                headlineContent = { Text(file.path, style = MaterialTheme.typography.bodyMedium) },
                supportingContent = { Text(file.bytes?.let { Formatter.formatShortFileSize(context, it) } ?: "Размер не указан") },
                trailingContent = { TextButton(onClick = { onDownload(file.downloadUrl) }) { Text("Скачать") } }
            )
            HorizontalDivider()
        }
    }
}

@Composable
private fun CatalogProgress(message: String) {
    Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(message)
    }
}

@Composable
private fun CatalogRetry(message: String, retry: () -> Unit) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Text(message, color = MaterialTheme.colorScheme.error)
        TextButton(onClick = retry) { Text("Повторить") }
    }
}

private fun catalogError(failure: Exception) = when (failure) {
    is UnknownHostException, is SocketTimeoutException -> "Не удалось связаться с Hugging Face. Проверьте интернет."
    is java.io.IOException -> failure.localizedMessage ?: "Не удалось загрузить данные."
    else -> "Не удалось прочитать ответ Hugging Face."
}

private val phoneModels = listOf(
    "SmolLM2 135M · 88 МБ" to "https://huggingface.co/bartowski/SmolLM2-135M-Instruct-GGUF/resolve/09816acd5d99df7be770d85ea30822623dab342c/SmolLM2-135M-Instruct-Q2_K.gguf",
    "Gemma 3 1B IT · 806 МБ" to "https://huggingface.co/ggml-org/gemma-3-1b-it-GGUF/resolve/f9c28bcd85737ffc5aef028638d3341d49869c27/gemma-3-1b-it-Q4_K_M.gguf",
    "Qwen2.5 1.5B Instruct · 1,12 ГБ" to "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/91cad51170dc346986eccefdc2dd33a9da36ead9/qwen2.5-1.5b-instruct-q4_k_m.gguf"
)
