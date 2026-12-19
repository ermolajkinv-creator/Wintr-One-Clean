package com.localmind.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private enum class PresetPage { Library, Edit, Delete }

@Composable
internal fun TemplatesDialog(
    saved: List<ChatRule>,
    active: ChatMode?,
    onSelect: (ChatMode?) -> Unit,
    onSave: (String?, String, String) -> Unit,
    onDelete: (String) -> Unit,
    onClose: () -> Unit
) {
    var page by rememberSaveable { mutableStateOf(PresetPage.Library) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var category by rememberSaveable { mutableStateOf("Все") }
    var name by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    val modes = remember(saved) { chatModes(saved) }
    val categories = remember { listOf("Все", "Мои") + builtInPresets.map { it.category }.distinct() }
    val own = remember(saved) { saved.associateBy { it.id } }
    val groups = remember { builtInPresets.associate { it.id to it.category } }
    val visible = remember(modes, category) {
        modes.filter { category == "Все" || category == (groups[it.id] ?: "Мои") }
    }

    fun back() {
        when (page) {
            PresetPage.Library -> onClose()
            PresetPage.Delete -> page = PresetPage.Edit
            PresetPage.Edit -> page = PresetPage.Library
        }
    }

    fun select(mode: ChatMode?) {
        onSelect(mode)
        onClose()
    }

    fun edit(rule: ChatRule?) {
        selectedId = rule?.id
        name = rule?.name.orEmpty()
        body = rule?.text.orEmpty()
        page = PresetPage.Edit
    }

    val title = when (page) {
        PresetPage.Library -> "Режимы чата"
        PresetPage.Edit -> if (selectedId == null) "Создать пресет" else "Изменить пресет"
        PresetPage.Delete -> "Удалить пресет?"
    }
    Dialog(onDismissRequest = ::back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().imePadding().padding(12.dp), contentAlignment = Alignment.Center) {
            Surface(modifier = Modifier.widthIn(max = 600.dp).heightIn(max = 640.dp).fillMaxSize(),
                shape = MaterialTheme.shapes.extraLarge, tonalElevation = 4.dp) {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 10.dp, top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = ::back) { Text(if (page == PresetPage.Library) "Закрыть" else "Назад") }
                    }

                    when (page) {
                        PresetPage.Library -> {
                            Text("Режим действует в этом чате до команды /exit.",
                                Modifier.padding(start = 22.dp, end = 22.dp, bottom = 8.dp),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (active != null) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text("Включён ${active.command}", Modifier.weight(1f),
                                        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                    TextButton(onClick = { select(null) },
                                        modifier = Modifier.semantics { contentDescription = "Выключить /exit" }) { Text("Выключить") }
                                }
                            }
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 22.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                categories.forEach { item ->
                                    FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item) })
                                }
                            }
                            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(vertical = 6.dp)) {
                                if (visible.isEmpty()) item {
                                    Text("Ваши пресеты появятся здесь.", Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                                }
                                items(visible, key = { it.id }) { mode ->
                                    val rule = own[mode.id]
                                    Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(
                                            Modifier.weight(1f).clickable { select(mode) }
                                                .semantics { contentDescription = "Включить ${mode.command}" }
                                                .padding(start = 22.dp, end = 10.dp, top = 9.dp, bottom = 9.dp)
                                        ) {
                                            Text(mode.command, style = MaterialTheme.typography.labelMedium,
                                                fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                                            Text(mode.title, style = MaterialTheme.typography.titleMedium, maxLines = 2,
                                                overflow = TextOverflow.Ellipsis)
                                            Text(mode.instruction, style = MaterialTheme.typography.bodySmall, maxLines = 2,
                                                overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (rule != null) TextButton(onClick = { edit(rule) },
                                            modifier = Modifier.semantics { contentDescription = "Изменить пресет ${rule.name}" }) {
                                            Text("Изменить")
                                        }
                                    }
                                }
                            }
                            PresetFooter("Создать свой пресет", true) { edit(null) }
                        }
                        PresetPage.Edit -> {
                            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), isError = name.length > 80,
                                    label = { Text("Название") }, singleLine = true,
                                    supportingText = if (name.length > 80) { { Text("До 80 символов") } } else null)
                                OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth(), isError = body.length > 8000,
                                    label = { Text("Инструкция для режима") }, minLines = 3, maxLines = 7,
                                    supportingText = { Text("${body.length} / 8000") })
                                if (selectedId != null) TextButton(onClick = { page = PresetPage.Delete }) {
                                    Text("Удалить пресет", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            PresetFooter("Сохранить", name.isNotBlank() && name.length <= 80 && body.isNotBlank() && body.length <= 8000) {
                                onSave(selectedId, name, body)
                                category = "Мои"
                                page = PresetPage.Library
                            }
                        }
                        PresetPage.Delete -> {
                            Text("Удалить «$name» из ваших пресетов?", Modifier.weight(1f).padding(horizontal = 22.dp))
                            PresetFooter("Удалить", true) {
                                selectedId?.let(onDelete)
                                page = PresetPage.Library
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetFooter(label: String, enabled: Boolean, action: () -> Unit) {
    Button(onClick = action, enabled = enabled,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp)) { Text(label) }
}
