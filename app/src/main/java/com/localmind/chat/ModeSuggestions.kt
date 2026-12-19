package com.localmind.chat

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun SlashModeSuggestions(
    draft: String,
    modes: List<ChatMode>,
    active: ChatMode?,
    onSelect: (ChatMode?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!draft.startsWith('/') || draft.length > 96 ||
        draft.drop(1).any { !it.isLetterOrDigit() && it != '-' && it != '_' }) return
    val exit = active != null && "/exit".startsWith(draft, ignoreCase = true)
    val matches = modes.filter { it.command.startsWith(draft, ignoreCase = true) }
    if (!exit && matches.isEmpty()) return
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (exit) AssistChip(onClick = { onSelect(null) }, label = { Text("/exit · Выключить") },
            modifier = Modifier.semantics { contentDescription = "Выключить /exit" })
        matches.forEach { mode ->
            AssistChip(onClick = { onSelect(mode) }, label = { Text("${mode.command} · ${mode.title}") },
                modifier = Modifier.semantics { contentDescription = "Включить ${mode.command}" })
        }
    }
}
