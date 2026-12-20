package com.localmind.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContentResolver
import android.widget.Toast
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.util.UUID

@Composable
internal fun TermuxHelp(close: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Перенос из Edge Gallery") },
        text = { Text("На Android 11+ включи Wi-Fi и беспроводную отладку. Открой Termux и настройки рядом.\n\nВставь команду в Termux. Она установит android-tools, если нужно, и попросит порт сопряжения, код и порт подключения.\n\nДоступные GGUF и LiteRT-LM будут скопированы в Загрузки → LocalMind. Затем выбери эту папку в импорте. Понадобится место и для копий, и для библиотеки.", Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = {
            try {
                val script = context.assets.open("localmind/gallery-termux.sh").bufferedReader().use { it.readText().trim() }
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("LocalMind • Termux", script))
                Toast.makeText(context, "Команда скопирована", Toast.LENGTH_SHORT).show()
                close()
            } catch (_: Exception) {
                Toast.makeText(context, "Не удалось скопировать команду", Toast.LENGTH_SHORT).show()
            }
        }) { Text("Скопировать команду") } },
        dismissButton = { TextButton(onClick = close) { Text("Закрыть") } }
    )
}

// Called on Dispatchers.IO. Only URIs from the explicitly selected tree are eligible.
// Commit one file at a time, keeping both the current chat and the active model intact.
internal suspend fun importGalleryBatch(
    resolver: ContentResolver, library: LocalModelLibrary, dir: File, items: List<DiscoveredModel>,
    progress: suspend (String) -> Unit
): String {
    val saved = library.list().toMutableList()
    var added = 0
    var duplicates = 0
    val failures = mutableListOf<String>()
    for ((index, item) in items.withIndex()) {
        currentCoroutineContext().ensureActive()
        val part = File(dir, UUID.randomUUID().toString() + ".part")
        val prefix = "${index+1}/${items.size} · ${item.name}"
        try {
            progress(prefix)
            if (saved.any { it.name == item.name && it.bytes == item.size &&
                    library.matchesFile(it, resolver, item.uri) }) {
                duplicates++
                continue
            }
            val name = importModelDocument(resolver, item.uri, part) { bytes, _ ->
                progress("$prefix · ${bytes / 1_000_000} МБ")
            }
            currentCoroutineContext().ensureActive()
            saved.add(library.addFromBatch(part, name))
            added++
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            failures.add("${item.name} — ${failure.message ?: "ошибка чтения"}")
        } finally {
            part.delete()
        }
    }
    return "Добавлено $added · Уже есть $duplicates · Ошибок ${failures.size}" +
        (failures.firstOrNull()?.let { "\n$it" } ?: "")
}
