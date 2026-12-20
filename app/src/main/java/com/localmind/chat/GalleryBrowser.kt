package com.localmind.chat

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun GalleryBrowser(
    tasks: List<GalleryTask>, sourceLabel: String?, refreshing: Boolean, onRefresh: () -> Unit,
    stored: List<StoredModel>, activeId: String?,
    onSelectStored: (StoredModel) -> Unit, onRemove: (StoredModel) -> Unit,
    onUse: (GalleryTask, GalleryModel) -> Unit, onFindFile: (GalleryTask, GalleryModel) -> Unit,
    onOpenGallery: (GalleryTask, GalleryModel?) -> Unit,
    onDownload: (GalleryModel) -> Unit, onModelPage: (GalleryModel) -> Unit, onImport: () -> Unit, onClose: () -> Unit,
) {
    var termux by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var taskId by rememberSaveable { mutableStateOf<String?>(null) }
    var modelName by rememberSaveable { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<StoredModel?>(null) }
    var downloading by remember { mutableStateOf<GalleryModel?>(null) }
    val task = tasks.find { it.id == taskId }
    val model = task?.models?.find { it.name == modelName }
    val context = LocalContext.current
    fun back() {
        when {
            modelName != null -> modelName = null
            taskId != null -> taskId = null
            else -> onClose()
        }
    }

    Dialog(onDismissRequest = ::back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            BackHandler(onBack = ::back)
            Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                val width = Modifier.widthIn(max = 760.dp).fillMaxWidth()
                Row(width.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = ::back) { Text(if (task == null) "К чату" else "Назад") }
                    Text("Библиотека моделей", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                HorizontalDivider()
                if (task == null) {
                    PrimaryTabRow(selectedTabIndex = tab, modifier = width) {
                        Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Edge Gallery") })
                        Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("В LocalMind") })
                    }
                    if (tab == 0) {
                        OutlinedTextField(query, { query = it }, singleLine = true,
                            label = { Text("Найти раздел или модель") }, shape = RoundedCornerShape(20.dp),
                            modifier = width.padding(horizontal = 16.dp, vertical = 8.dp))
                        val needle = query.trim()
                        val groups = tasks.filter { item ->
                            item.title.contains(needle, true) || item.models.any { it.name.contains(needle, true) }
                        }
                        Row(width.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(sourceLabel ?: "Встроенный каталог", Modifier.weight(1f),
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = onRefresh, enabled = !refreshing) { Text(if (refreshing) "Обновление…" else "Обновить список") }
                        }
                        if (groups.isEmpty()) Text("Совпадений нет", Modifier.padding(24.dp))
                        LazyVerticalGrid(columns = GridCells.Adaptive(165.dp), modifier = width.weight(1f),
                            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(groups, key = { it.id }) { group ->
                                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth().clickable { taskId = group.id }) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(group.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text(group.description, style = MaterialTheme.typography.bodySmall)
                                        Text(if (group.models.isEmpty()) "Посмотреть в Gallery" else modelCount(group.models.size), color = MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(modifier = width.weight(1f), contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("Найти или импортировать файл") }
                                TextButton(onClick = { termux = true }) { Text("Перенести из Gallery через Termux") }
                            }
                            if (stored.isEmpty()) item {
                                Text("Здесь появятся модели, которые ты импортируешь или скачаешь в LocalMind.",
                                    Modifier.padding(vertical = 12.dp))
                            }
                            items(stored, key = { it.id }) { saved ->
                                ListItem(headlineContent = { Text(saved.name) }, supportingContent = {
                                    Text(listOfNotNull(saved.format.uppercase(), Formatter.formatFileSize(context, saved.bytes),
                                        "Смысловой поиск".takeIf { saved.purpose == ModelPurpose.SEMANTIC },
                                        "Для Gallery".takeIf { saved.purpose == ModelPurpose.OTHER },
                                        "Выбрана".takeIf { activeId == saved.id }).joinToString(" · "))
                                }, modifier = Modifier.clickable { onSelectStored(saved) }, trailingContent = {
                                    if (activeId != saved.id) TextButton(onClick = { removing = saved }) { Text("Удалить") }
                                })
                            }
                        }
                    }
                } else if (model == null) {
                    LazyColumn(modifier = width.weight(1f), contentPadding = PaddingValues(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Text(task.title, style = MaterialTheme.typography.headlineMedium)
                            Text(task.description, Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        items(task.models, key = { it.name }) { entry ->
                            Surface(modifier = Modifier.fillMaxWidth().clickable { modelName = entry.name },
                                shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(entry.name, style = MaterialTheme.typography.titleMedium)
                                    val detail = listOfNotNull(entry.sizeBytes?.let { Formatter.formatFileSize(context, it) },
                                        entry.contextTokens?.let { "Контекст до " + it + " токенов" }).joinToString(" · ")
                                    if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        item {
                            if (task.models.isEmpty() || task.deviceDependent) Text(
                                "В установленной Gallery список зависит от версии приложения и чипа телефона.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = { onOpenGallery(task, null) }) { Text("Все модели раздела в Gallery") }
                        }
                    }
                } else {
                    val textChat = isGalleryTextChat(task)
                    val semantic = modelPurposeByName(model.fileName) == ModelPurpose.SEMANTIC
                    LazyColumn(modifier = width.weight(1f), contentPadding = PaddingValues(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        item {
                            Text(task.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(model.name, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.headlineMedium)
                            if (model.fileName.isNotBlank()) Text(model.fileName, Modifier.padding(top = 6.dp),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        item {
                            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(18.dp)) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    model.sizeBytes?.let { Text("Размер файла · " + Formatter.formatFileSize(context, it)) }
                                    model.defaultTokens?.let { Text("Контекст по умолчанию в Gallery · " + it + " токенов") }
                                    model.contextTokens?.let {
                                        Text((if (model.localText) "Предел контекста модели" else "Предел входа модели") + " · " + it + " токенов")
                                    }
                                    if (model.contextTokens == null && model.defaultTokens == null) {
                                        Text("Для этой модели Gallery не указывает размер текстового контекста.")
                                    } else if (model.localText) Text("В контекст входят инструкции, история, вопрос и ответ.",
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        item {
                            if (semantic) {
                                Button(onClick = { onFindFile(task, model) }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Смысловой поиск в LocalMind")
                                }
                            } else if (textChat && model.localText) {
                                Text("LocalMind проверит библиотеку и доступные папки. Если файла нет, модель откроется в установленной Gallery.",
                                    style = MaterialTheme.typography.bodyMedium)
                                Button(onClick = { onUse(task, model) }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                                    Text("Открыть модель")
                                }
                            } else {
                                Text("Этот сценарий запускается в Google AI Edge Gallery.", style = MaterialTheme.typography.bodyMedium)
                                Button(onClick = { onOpenGallery(task, model) }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                                    Text("Открыть в Gallery")
                                }
                            }
                        }
                        if (model.localText || semantic) item {
                            if (!semantic) OutlinedButton(onClick = { onFindFile(task, model) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Использовать в чате LocalMind")
                            }
                            TextButton(onClick = { termux = true }) { Text("Перенести через Termux") }
                            if (model.gated) {
                                Text("Для скачивания этой модели Hugging Face требует входа и принятия условий. После скачивания выбери файл в LocalMind.",
                                    Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { onModelPage(model) }) { Text("Открыть на Hugging Face") }
                            } else if (model.downloadUrl != null) {
                                TextButton(onClick = { downloading = model }) { Text("Скачать в LocalMind") }
                            }
                        }
                        if ((textChat && model.localText) || semantic) item {
                            TextButton(onClick = { onOpenGallery(task, model) }) { Text("Открыть в Gallery") }
                        }
                    }
                }
            }
        }
        if (termux) TermuxHelp { termux = false }
        removing?.let { saved ->
            AlertDialog(onDismissRequest = { removing = null }, title = { Text("Удалить копию модели?") },
                text = { Text(saved.name) }, dismissButton = { TextButton(onClick = { removing = null }) { Text("Отмена") } },
                confirmButton = { TextButton(onClick = { removing = null; onRemove(saved) }) { Text("Удалить") } })
        }
        downloading?.let { entry ->
            AlertDialog(onDismissRequest = { downloading = null }, title = { Text("Скачать модель?") },
                text = { Text(listOfNotNull(entry.name, entry.sizeBytes?.let { Formatter.formatFileSize(context, it) })
                    .joinToString(" · ")) }, dismissButton = { TextButton(onClick = { downloading = null }) { Text("Отмена") } },
                confirmButton = { TextButton(onClick = { downloading = null; onDownload(entry) }) { Text("Скачать") } })
        }
    }
}

private fun modelCount(count: Int): String = when {
    count % 100 in 11..14 -> "$count моделей"
    count % 10 == 1 -> "$count модель"
    count % 10 in 2..4 -> "$count модели"
    else -> "$count моделей"
}

private fun isGalleryTextChat(task: GalleryTask): Boolean = task.id == "llm_chat" || task.id == "llm_prompt_lab"
