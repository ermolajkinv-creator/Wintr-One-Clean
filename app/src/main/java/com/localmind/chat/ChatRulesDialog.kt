package com.localmind.chat

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun ChatRulesDialog(
    rules: List<ChatRule>,
    active: ChatRule?,
    onApply: (ChatRule?) -> Unit,
    onSave: (String?, String, String) -> Unit,
    onDelete: (String) -> Unit,
    onClose: () -> Unit
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var id by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var deleting by rememberSaveable { mutableStateOf(false) }

    fun edit(rule: ChatRule?) {
        id = rule?.id
        name = rule?.name.orEmpty()
        body = rule?.text.orEmpty()
        editing = true
    }

    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Удалить правило «$name»?") },
            confirmButton = { TextButton(onClick = {
                id?.let(onDelete)
                deleting = false
                editing = false
            }) { Text("Удалить") } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Отмена") } }
        )
    } else if (editing) {
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(if (id == null) "Новое правило" else "Изменить правило") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Название") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(body, { body = it }, label = { Text("Как должна отвечать модель?") },
                        minLines = 3, maxLines = 7, modifier = Modifier.fillMaxWidth())
                    if (id != null) TextButton(onClick = { deleting = true }) { Text("Удалить правило") }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && body.isNotBlank(),
                    onClick = { onSave(id, name, body) }) { Text("Сохранить и применить") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Назад") } }
        )
    } else {
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text("Правила чата") },
            text = {
                LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (rules.isEmpty()) item { Text("Напиши своё правило. Модель получит его с каждым сообщением в этом чате.") }
                    items(rules, key = { it.id }) { rule ->
                        Column {
                            Row {
                                TextButton(onClick = { onApply(rule) }, modifier = Modifier.weight(1f)) {
                                    Text(if (rule.id == active?.id) "✓ ${rule.name}" else rule.name,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                TextButton(onClick = { edit(rule) }) { Text("Изменить") }
                            }
                            Text(rule.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (active != null) item {
                        TextButton(onClick = { onApply(null) }) { Text("Отключить для этого чата") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { edit(null) }) { Text("Создать правило") } },
            dismissButton = { TextButton(onClick = onClose) { Text("Закрыть") } }
        )
    }
}
