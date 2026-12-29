package com.localmind.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.net.URI
import java.text.DateFormat
import java.util.Date

@Composable
internal fun HistoryPanel(chats: List<ChatEntry>, current: String, enabled: Boolean, onOpen: (String) -> Unit,
                          onRename: (String, String) -> Unit, onDelete: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val date = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    val visible = remember(chats, query) { chats.filter { it.title.contains(query.trim(), ignoreCase = true) } }
    LazyColumn(Modifier.widthIn(max = 720.dp).fillMaxSize(), contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { OutlinedTextField(query, { query = it }, singleLine = true, label = { Text("Поиск по названию") }, modifier = Modifier.fillMaxWidth()) }
        if (visible.isEmpty()) item {
            Text(if (chats.isEmpty()) "Здесь появятся ваши диалоги после первого сообщения." else "Чаты с таким названием не найдены.",
                Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(visible, key = { it.id }) { chat ->
            Surface(shape = MaterialTheme.shapes.large,
                color = if (chat.id == current) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable(enabled) { onOpen(chat.id) }.padding(12.dp)) {
                        Text(chat.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text(date.format(Date(chat.updated)), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { editing = chat.id; title = chat.title; deleting = false }, enabled = enabled) { Text("Изменить") }
                }
            }
        }
    }
    editing?.let { id ->
        AlertDialog(onDismissRequest = { editing = null }, title = { Text(if (deleting) "Удалить этот чат?" else "Название чата") },
            text = { if (deleting) Text(title) else Column {
                OutlinedTextField(title, { title = it.take(100) }, singleLine = true)
                TextButton(onClick = { deleting = true }) { Text("Удалить чат", color = MaterialTheme.colorScheme.error) }
            } },
            confirmButton = { TextButton(enabled = deleting || title.isNotBlank(), onClick = {
                if (deleting) onDelete(id) else onRename(id, title); editing = null
            }) { Text(if (deleting) "Удалить" else "Сохранить") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Отмена") } })
    }
}

@Composable
internal fun MemoryDialog(memory: String, enabled: Boolean, onSave: (String, Boolean) -> Unit, onClose: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(memory) }
    var use by rememberSaveable { mutableStateOf(enabled || memory.isBlank()) }
    AlertDialog(onDismissRequest = onClose, title = { Text("Память обо мне") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Запишите, что модель должна учитывать в ваших чатах. Эти заметки хранятся на устройстве.")
            OutlinedTextField(text, { text = it.take(1200) }, label = { Text("Мои заметки") },
                placeholder = { Text("Например, я изучаю Kotlin и предпочитаю короткие примеры.") },
                minLines = 3, maxLines = 6, supportingText = { Text("${text.length} / 1200") })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Учитывать в ответах", Modifier.weight(1f))
                Switch(use, onCheckedChange = { use = it })
            }
            if (text.isNotEmpty()) TextButton(onClick = { text = "" }) { Text("Очистить заметки") }
        }
    }, confirmButton = { TextButton(onClick = { onSave(text, use); onClose() }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Отмена") } })
}

@Composable
internal fun SearchServerDialog(current: String, onSave: (String) -> Unit, onClose: () -> Unit) {
    var url by rememberSaveable { mutableStateOf(current) }
    val valid = url.isBlank() || runCatching {
        val uri = URI(url.trim())
        uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.query == null && uri.fragment == null
    }.getOrDefault(false)
    AlertDialog(onDismissRequest = onClose, title = { Text("Поиск в интернете") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Для веб-поиска используются DuckDuckGo, Mwmbl и Википедия. Для прогноза по городу LocalMind запрашивает Open-Meteo. Для сообщений об ошибках может проверить GitHub Issues. Если в выдаче только заголовки, приложение может прочитать открытые страницы. История чата и личные заметки остаются на устройстве.")
            OutlinedTextField(url, { url = it }, label = { Text("Свой сервер SearXNG") },
                placeholder = { Text("https://search.example.org") }, singleLine = true, isError = !valid,
                supportingText = { Text(if (valid) "Если указать сервер, все поисковые запросы пойдут только через него. Включите на нём формат JSON." else "Укажите адрес HTTPS без логина и параметров.") })
            Text("В LocalMind нет квоты запросов. Доступность зависит от выбранного сервера.", style = MaterialTheme.typography.bodySmall)
        }
    }, confirmButton = { TextButton(enabled = valid, onClick = { onSave(url.trim()); onClose() }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Отмена") } })
}
