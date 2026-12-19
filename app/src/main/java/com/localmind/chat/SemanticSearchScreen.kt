package com.localmind.chat

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun SemanticSearchScreen(
    modelName: String?,
    materials: List<SemanticItem>,
    results: List<SemanticHit>?,
    resultQuery: String?,
    busy: Boolean,
    status: String?,
    error: String?,
    onChooseModel: () -> Unit,
    onAddNote: (String) -> Unit,
    onPickFiles: () -> Unit,
    onRemove: (Long) -> Unit,
    onSearch: (String) -> Unit,
    onClose: () -> Unit,
    loadThumbnail: suspend (Long) -> ByteArray? = { null },
    notesSaved: Int = 0,
    supportsImages: Boolean = true,
    onCancelOperation: (() -> Unit)? = null
) {
    var library by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(modelName) { mutableStateOf(resultQuery.orEmpty()) }
    var noteOpen by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf("") }
    var submittedAt by rememberSaveable { mutableStateOf<Int?>(null) }
    var detail by remember(modelName) { mutableStateOf<Pair<SemanticItem, String>?>(null) }
    var deleting by remember(modelName) { mutableStateOf<SemanticItem?>(null) }
    val ready = modelName != null && !busy
    val currentHits = results?.takeIf { resultQuery?.trim() == query.trim() }
    val materialTypes = if (supportsImages) "заметку, текстовый файл или фото" else "заметку или текстовый файл"
    LaunchedEffect(notesSaved, submittedAt) {
        if (submittedAt != null && submittedAt != notesSaved) {
            noteOpen = false
            note = ""
            submittedAt = null
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            BoxWithConstraints(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
                val wide = maxWidth >= 760.dp
                Column(Modifier.widthIn(max = 1120.dp).fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Поиск по смыслу", style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.semantics { heading() })
                            if (modelName != null) Text(modelName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                        if (busy && onCancelOperation != null) {
                            TextButton(onClick = onCancelOperation) { Text("Остановить") }
                        } else if (modelName != null) {
                            TextButton(onClick = onChooseModel, enabled = !busy) { Text("Модель") }
                        }
                        ChatGlyphButton(ChatIcon.Close, "Закрыть поиск по смыслу", onClose)
                    }
                    HorizontalDivider()
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (!status.isNullOrBlank() || !error.isNullOrBlank()) {
                        val failure = !error.isNullOrBlank()
                        Text(if (failure) error.orEmpty() else status.orEmpty(),
                            Modifier.heightIn(max = 96.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 6.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (failure) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (modelName == null) {
                        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp)) {
                            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.extraLarge) {
                                Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(24.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("Подключите EmbeddingGemma", style = MaterialTheme.typography.headlineSmall)
                                    Text(if (supportsImages) "Ищите по своим заметкам, текстовым файлам и фотографиям прямо на устройстве."
                                        else "Ищите по своим заметкам и текстовым файлам прямо на устройстве.")
                                    Button(onClick = onChooseModel, enabled = !busy) { Text("Выбрать модель") }
                                }
                            }
                        }
                    } else {
                        if (!wide) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = !library, onClick = { library = false }, label = { Text("Поиск") })
                                FilterChip(selected = library, onClick = { library = true }, label = { Text("Материалы · ${materials.size}") })
                            }
                        }
                        Row(Modifier.fillMaxSize()) {
                            if (wide || library) {
                                SemanticLibrary(materials, ready, wide, materialTypes, { noteOpen = true }, onPickFiles,
                                    onOpen = { detail = it to it.preview }, onDelete = { deleting = it },
                                    loadThumbnail = loadThumbnail,
                                    modifier = if (wide) Modifier.weight(.42f) else Modifier.fillMaxWidth())
                            }
                            if (wide) VerticalDivider()
                            if (wide || !library) {
                                SemanticQueryPane(query, { query = it }, ready && materials.isNotEmpty(), ready,
                                    materials.isEmpty(), wide, materialTypes, currentHits, onSearch, onFile = onPickFiles,
                                    onNote = { noteOpen = true }, onOpen = { detail = it.item to it.snippet },
                                    loadThumbnail = loadThumbnail,
                                    modifier = if (wide) Modifier.weight(.58f) else Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
        }
        if (noteOpen) {
            AlertDialog(onDismissRequest = { if (!busy) { noteOpen = false; submittedAt = null } },
                title = { Text("Новая заметка") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        OutlinedTextField(note, { note = it.take(SEMANTIC_NOTE_LIMIT + 1) }, singleLine = false, minLines = 3, maxLines = 6,
                            enabled = !busy, label = { Text("Текст заметки") }, modifier = Modifier.fillMaxWidth(),
                            isError = note.length > SEMANTIC_NOTE_LIMIT, supportingText = { Text("${note.length} / 24 000") })
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (!error.isNullOrBlank()) Text(error, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error)
                    }
                },
                confirmButton = { TextButton(enabled = ready && note.isNotBlank() && note.length <= SEMANTIC_NOTE_LIMIT, onClick = {
                    submittedAt = notesSaved
                    onAddNote(note.trim())
                }) { Text("Добавить") } },
                dismissButton = {
                    if (busy && onCancelOperation != null) {
                        TextButton(onClick = onCancelOperation) { Text("Остановить") }
                    } else {
                        TextButton(enabled = !busy, onClick = { noteOpen = false; submittedAt = null }) { Text("Закрыть") }
                    }
                })
        }
        detail?.let { (item, excerpt) ->
            AlertDialog(onDismissRequest = { detail = null }, title = { Text(item.title, maxLines = 3, overflow = TextOverflow.Ellipsis) },
                text = {
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (item.kind == "image") SemanticThumbnail(item.id, loadThumbnail, Modifier.fillMaxWidth().height(160.dp), crop = false)
                        val text = excerpt.ifBlank { item.preview }
                        if (text.isNotBlank()) SelectionContainer { Text(text) }
                    }
                }, confirmButton = { TextButton(onClick = { detail = null }) { Text("Закрыть") } })
        }
        deleting?.let { item ->
            AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Убрать из поиска?") },
                text = { Text(item.title) },
                confirmButton = { TextButton(onClick = { deleting = null; onRemove(item.id) }) { Text("Убрать") } },
                dismissButton = { TextButton(onClick = { deleting = null }) { Text("Отмена") } })
        }
    }
}

@Composable
private fun SemanticLibrary(
    items: List<SemanticItem>, enabled: Boolean, wide: Boolean, materialTypes: String,
    onNote: () -> Unit, onFile: () -> Unit, onOpen: (SemanticItem) -> Unit, onDelete: (SemanticItem) -> Unit,
    loadThumbnail: suspend (Long) -> ByteArray?, modifier: Modifier
) {
    LazyColumn(modifier.fillMaxHeight(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (wide) item { Text("Материалы · ${items.size}", style = MaterialTheme.typography.titleMedium) }
        item { MaterialActions(enabled, onNote, onFile) }
        if (items.isEmpty()) item {
            Text("Добавьте $materialTypes. Поиск будет работать по этой коллекции.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(items, key = { it.id }) { source ->
            SemanticEntry(source, source.preview, onOpen = { onOpen(source) }, onDelete = { onDelete(source) },
                deleteEnabled = enabled, loadThumbnail = loadThumbnail)
        }
    }
}

@Composable
private fun MaterialActions(enabled: Boolean, onNote: () -> Unit, onFile: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = onNote, enabled = enabled) { Text("Заметка") }
        OutlinedButton(onClick = onFile, enabled = enabled) { Text("Из файла") }
    }
}

@Composable
private fun SemanticQueryPane(
    query: String, onQuery: (String) -> Unit, canSearch: Boolean, ready: Boolean, empty: Boolean,
    wide: Boolean, materialTypes: String, hits: List<SemanticHit>?, onSearch: (String) -> Unit, onFile: () -> Unit, onNote: () -> Unit,
    onOpen: (SemanticHit) -> Unit, loadThumbnail: suspend (Long) -> ByteArray?, modifier: Modifier
) {
    val focus = LocalFocusManager.current
    val valid = canSearch && query.isNotBlank() && query.length <= SEMANTIC_QUERY_LIMIT
    fun submit() {
        if (valid) { focus.clearFocus(); onSearch(query.trim()) }
    }
    LazyColumn(modifier.fillMaxHeight(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Что хотите найти?", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(query, { onQuery(it.take(SEMANTIC_QUERY_LIMIT + 1)) }, modifier = Modifier.fillMaxWidth(),
                        singleLine = true, label = { Text("Поисковый запрос") },
                        placeholder = { Text("Например, кот на подоконнике") }, isError = query.length > SEMANTIC_QUERY_LIMIT,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submit() }))
                    if (query.length > SEMANTIC_QUERY_LIMIT) Text("До 1000 символов", color = MaterialTheme.colorScheme.error)
                    Button(onClick = ::submit, enabled = valid, modifier = Modifier.align(Alignment.End)) { Text("Найти") }
                }
            }
        }
        if (empty && !wide) item {
            Text("Коллекция пока пуста", style = MaterialTheme.typography.titleMedium)
            Text("Добавьте $materialTypes для первого поиска.",
                Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            MaterialActions(ready, onNote, onFile)
        } else if (hits != null) {
            item {
                Text(if (hits.isEmpty()) "Совпадений нет" else "По близости к запросу",
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            items(hits, key = { it.item.id }) { hit ->
                SemanticEntry(hit.item, hit.snippet, onOpen = { onOpen(hit) }, loadThumbnail = loadThumbnail)
            }
        }
    }
}

@Composable
private fun SemanticEntry(
    item: SemanticItem, snippet: String, onOpen: () -> Unit, onDelete: (() -> Unit)? = null,
    deleteEnabled: Boolean = true, loadThumbnail: suspend (Long) -> ByteArray?
) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clickable(onClick = onOpen).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (item.kind == "image") SemanticThumbnail(item.id, loadThumbnail, Modifier.size(56.dp))
                Column(Modifier.weight(1f)) {
                    Text(when (item.kind) { "image" -> "Фото"; "note" -> "Заметка"; else -> "Документ" },
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                    if (snippet.isNotBlank() && snippet != item.title) Text(snippet, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (onDelete != null) ChatGlyphButton(ChatIcon.Close, "Убрать ${item.title} из поиска", onDelete, deleteEnabled)
        }
    }
}

@Composable
private fun SemanticThumbnail(id: Long, load: suspend (Long) -> ByteArray?, modifier: Modifier, crop: Boolean = true) {
    val latestLoad by rememberUpdatedState(load)
    val image by produceState<ImageBitmap?>(null, id) {
        value = try {
            withContext(Dispatchers.IO) { latestLoad(id)?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
    image?.let { Image(it, null, modifier.clip(RoundedCornerShape(10.dp)), contentScale = if (crop) ContentScale.Crop else ContentScale.Fit) }
}
