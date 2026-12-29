package com.localmind.chat

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.*

internal class WritingActions(
    val ready: Boolean,
    val read: suspend () -> List<Revision>,
    val save: suspend (String) -> Revision,
    val transform: suspend (String, String) -> String,
    val insert: (String) -> Unit
)

internal data class CanvasStart(val initial: String? = null, val practice: Boolean = false)

@Composable
internal fun WritingStudio(
    start: CanvasStart, actions: WritingActions, draft: String,
    close: () -> Unit, goToChat: () -> Unit
) {
    val resolver = LocalContext.current.contentResolver
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var versions by remember { mutableStateOf(emptyList<Revision>()) }
    var text by remember { mutableStateOf(start.initial.orEmpty()) }
    var preview by remember { mutableStateOf<String?>(null) }
    var showOriginal by remember { mutableStateOf(false) }
    var previous by remember { mutableStateOf<String?>(null) }
    var prompt by remember { mutableStateOf("") }
    var dialog by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf("") }
    var info by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var job by remember { mutableStateOf<Job?>(null) }
    var allowStop by remember { mutableStateOf(false) }
    var study by remember { mutableStateOf(start.practice) }
    val cards = remember(text) { cardPairs(text) }
    val dirty = text != versions.firstOrNull()?.text.orEmpty()
    val busy = loading || job != null
    val proposed = preview
    fun replace(value: String) {
        previous = text
        text = value
        preview = null
        showOriginal = false
        dialog = ""
        problem = ""
        info = ""
    }
    fun work(title: String, cancellable: Boolean = false, block: suspend () -> Unit) {
        if (loading || job != null) return
        focus.clearFocus()
        info = title
        problem = ""
        allowStop = cancellable
        val task = scope.launch(start = CoroutineStart.LAZY) {
            try {
                block()
                if (info == title) info = ""
            } catch (e: CancellationException) {
                info = "Остановлено. Исходный текст сохранён на холсте."
                throw e
            } catch (e: Exception) {
                info = ""
                problem = e.message?.take(220) ?: "Не удалось выполнить действие."
            } catch (_: LinkageError) {
                info = ""; problem = "Движок модели недоступен."
            } catch (_: OutOfMemoryError) {
                info = ""; problem = "Мало памяти. Попробуй модель поменьше."
            } finally { job = null; allowStop = false }
        }
        job = task
        task.start()
    }
    fun suggest(value: String) {
        require(value.isNotBlank()) { "Получен пустой текст. Попробуй ещё раз." }
        require(value.length <= CANVAS_LIMIT) { "Результат превышает лимит холста." }
        showOriginal = false
        preview = value
    }
    fun edit(tool: EditTool) {
        dialog = ""
        val source = text
        val instruction = tool.instruction(prompt)
        work("LocalMind готовит вариант…", true) {
            val result = actions.transform(source, instruction)
            currentCoroutineContext().ensureActive()
            suggest(result)
            if (tool == EditTool.CARDS && cardPairs(result).isEmpty()) {
                problem = "Модель нарушила формат. Можно исправить вручную, по одной паре «вопрос :: ответ» на строку."
            }
        }
    }
    fun leave() {
        when {
            allowStop -> job?.cancel()
            busy -> Unit
            study -> study = false
            proposed != null -> { preview = null; problem = ""; showOriginal = false }
            dirty -> dialog = "leave"
            else -> close()
        }
    }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) work("Читаю файл…") {
            val incoming = withContext(Dispatchers.IO) {
                requireNotNull(resolver.openInputStream(uri)) { "Не удалось открыть файл." }.use(::readDocument)
            }
            if (text.isEmpty()) replace(incoming) else suggest(incoming)
        }
    }
    val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) work("Записываю файл…") {
            val body = text
            withContext(Dispatchers.IO) {
                requireNotNull(resolver.openOutputStream(uri, "wt")) { "Не удалось записать файл." }
                    .bufferedWriter(Charsets.UTF_8).use { it.write(body) }
            }
            info = "Файл сохранён"
        }
    }
    LaunchedEffect(Unit) {
        try {
            versions = actions.read()
            if (start.initial == null) text = versions.firstOrNull()?.text.orEmpty()
            if (start.practice && cardPairs(text).isEmpty()) { study = false; dialog = "cards" }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { problem = "Не удалось прочитать версии этого холста." }
        finally { loading = false }
    }
    BackHandler { leave() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
            if (study && cards.isNotEmpty()) {
                StudySession(cards) { study = false }
                return@Box
            }
            Column(Modifier.widthIn(max = 840.dp).fillMaxSize().padding(horizontal = 14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ChatGlyphButton(ChatIcon.Close, "Закрыть холст", ::leave, !busy || allowStop)
                    Column(Modifier.weight(1f)) {
                        Text("Холст", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleLarge)
                        Text(when {
                            loading -> "Загрузка…"
                            proposed != null -> "Сравнение"
                            dirty -> "Есть изменения"
                            versions.isEmpty() -> "В этом чате"
                            else -> "Сохранено в чате"
                        }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (allowStop) TextButton(onClick = { job?.cancel() }) { Text("Стоп") }
                    else if (proposed == null) {
                        TextButton(onClick = { dialog = "versions" }, enabled = !busy && versions.isNotEmpty()) { Text("Версии") }
                        ChatGlyphButton(ChatIcon.Save, "Сохранить версию", {
                            work("Сохраняю…") {
                                val saved = actions.save(text)
                                versions = (listOf(saved) + versions).take(CANVAS_VERSIONS)
                                info = "Версия сохранена"
                            }
                        }, dirty && !busy && text.isNotBlank() && text.length <= CANVAS_LIMIT)
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (proposed == null) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = { importFile.launch(arrayOf("text/*", "application/json", "application/xml", "application/octet-stream")) },
                            enabled = !busy, label = { Text("Открыть файл") })
                        AssistChip(onClick = { exportFile.launch("LocalMind.txt") }, enabled = !busy && text.isNotBlank(), label = { Text("Экспорт TXT") })
                        AssistChip(onClick = { previous?.let { replace(it) } }, enabled = !busy && previous != null, label = { Text("Вернуть текст") })
                        AssistChip(onClick = { replace("") }, enabled = !busy && text.isNotEmpty(), label = { Text("Очистить") })
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(showOriginal, { showOriginal = true }, label = { Text("Исходник") })
                        FilterChip(!showOriginal, { showOriginal = false }, label = { Text("Новый вариант") })
                    }
                }
                val value = if (proposed == null || showOriginal) text else proposed
                OutlinedTextField(value, {
                    if (it.length <= CANVAS_LIMIT) { text = it; info = ""; problem = "" }
                    else problem = "Лимит холста — $CANVAS_LIMIT символов."
                }, Modifier.fillMaxWidth().weight(1f), readOnly = busy || proposed != null,
                    shape = RoundedCornerShape(18.dp),
                    placeholder = { Text("Вставь текст или открой файл UTF-8. Для карточек пиши по одной паре на строку.\n\nКогда крестили Русь? :: В 988 году") })
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(problem.ifBlank { info.ifBlank {
                        when {
                            proposed != null -> "Проверь текст перед заменой"
                            text.length > EDITOR_LIMIT -> "Для правок ИИ оставь до $EDITOR_LIMIT символов"
                            !actions.ready -> "Для правок с ИИ выбери модель в чате"
                            else -> "Без веб-поиска и памяти чата"
                        }
                    } }, Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis,
                        color = if (problem.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall)
                    Text("  " + value.length, style = MaterialTheme.typography.labelMedium)
                }
                if (proposed != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        OutlinedButton(onClick = { preview = null; showOriginal = false; problem = "" }) { Text("Отклонить") }
                        Button(onClick = { replace(proposed) }) { Text("Применить") }
                    }
                } else {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { focus.clearFocus(); dialog = "tools" },
                            enabled = actions.ready && !busy && text.isNotBlank() && text.length <= EDITOR_LIMIT) { Text("Правки ИИ") }
                        FilledTonalButton(onClick = {
                            focus.clearFocus()
                            if (cards.isEmpty()) dialog = "cards" else study = true
                        }, enabled = !busy) { Text(if (cards.isEmpty()) "Карточки" else "Учить · " + cards.size) }
                        OutlinedButton(onClick = {
                            val merged = listOf(draft.trimEnd(), text).filter { it.isNotBlank() }.joinToString("\n\n")
                            if (merged.length > EDITOR_LIMIT) problem = "Вместе с черновиком можно до $EDITOR_LIMIT символов."
                            else { actions.insert(merged); goToChat() }
                        }, enabled = !busy && text.isNotBlank()) { Text("В черновик") }
                    }
                }
            }
        }
    }
    if (dialog == "versions") {
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Последние версии") },
            text = { Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                versions.forEachIndexed { index, v ->
                    TextButton(onClick = { dialog = ""; suggest(v.text) }) {
                        Column(Modifier.fillMaxWidth()) {
                            Text((if (index == 0) "Последняя · " else "") + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(v.time)))
                            Text(v.text, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            } }, confirmButton = { TextButton({ dialog = "" }) { Text("Закрыть") } })
    }
    if (dialog == "leave") AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Выйти без сохранения?") },
        text = { Text("Изменения на холсте будут потеряны. Сохранённые версии останутся в этом чате.") },
        confirmButton = { TextButton(close) { Text("Выйти") } },
        dismissButton = { TextButton({ dialog = "" }) { Text("Остаться") } })
    if (dialog == "tools" || dialog == "cards") {
        val practice = dialog == "cards"
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text(if (practice) "Учебные карточки" else "Правки ИИ") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                if (practice) {
                    Text("На каждой строке напиши вопрос, два двоеточия и ответ. Например, «Кто основал династию? :: Рюрик». Или попроси модель сделать карточки из конспекта.")
                    TextButton(onClick = { dialog = ""; if (text.isEmpty()) { replace(historySample); study = true } else suggest(historySample) }) {
                        Text("Пример · История России, §§ 1–8")
                    }
                }
                EditTool.entries.filter { it != EditTool.CUSTOM && (!practice || it == EditTool.CARDS) }.forEach { tool ->
                    TextButton(onClick = { edit(tool) }, enabled = actions.ready && text.isNotBlank() && text.length <= EDITOR_LIMIT) {
                        Text(if (practice) "Создать из текста с ИИ" else tool.label)
                    }
                }
                if (!practice) TextButton(onClick = { dialog = "custom" }) { Text("Своя инструкция…") }
                else if (!actions.ready) Text("Для генерации выбери модель в чате. Готовые пары работают без неё.")
                else if (text.length > EDITOR_LIMIT) Text("Для генерации оставь до $EDITOR_LIMIT символов.")
            } }, confirmButton = { TextButton({ dialog = "" }) { Text("Закрыть") } })
    }
    if (dialog == "custom") AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Своя инструкция") },
        text = { OutlinedTextField(prompt, { prompt = it.take(500) }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Например, сделай из текста план выступления") }, minLines = 2, maxLines = 4) },
        dismissButton = { TextButton({ dialog = "" }) { Text("Отмена") } },
        confirmButton = { Button(onClick = { edit(EditTool.CUSTOM) }, enabled = prompt.isNotBlank()) { Text("Выполнить") } })
}

@Composable
private fun StudySession(cards: List<StudyCard>, close: () -> Unit) {
    var deck by remember(cards) { mutableStateOf(cards) }
    var missed by remember(cards) { mutableStateOf(emptyList<StudyCard>()) }
    var position by remember(cards) { mutableIntStateOf(0) }
    var revealed by remember(position, deck) { mutableStateOf(false) }
    val finished = position == deck.size
    val card = deck.getOrNull(position)
    Column(Modifier.widthIn(max = 620.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Карточки", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(close) { Text("На холст") }
        }
        LinearProgressIndicator(progress = { position.toFloat() / deck.size }, modifier = Modifier.fillMaxWidth())
        if (card != null) {
            Text("Карточка " + (position + 1) + " из " + deck.size, style = MaterialTheme.typography.labelLarge)
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Text(card.front, style = MaterialTheme.typography.headlineSmall)
                    if (revealed) {
                        HorizontalDivider()
                        SelectionContainer { Text(card.back, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
                    }
                }
            }
            if (!revealed) Button({ revealed = true }, Modifier.fillMaxWidth()) { Text("Показать ответ") }
            else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({ missed = missed + card; position++ }, Modifier.weight(1f)) { Text("Повторить") }
                Button({ position++ }, Modifier.weight(1f)) { Text("Знаю") }
            }
        } else if (finished) {
            Text("Знаю " + (deck.size - missed.size) + " из " + deck.size, style = MaterialTheme.typography.headlineMedium)
            if (missed.isNotEmpty()) Button({ deck = missed; missed = emptyList(); position = 0 }) { Text("Повторить трудные · " + missed.size) }
            OutlinedButton({ deck = cards.shuffled(); missed = emptyList(); position = 0 }) { Text("Перемешать и начать заново") }
        }
    }
}
