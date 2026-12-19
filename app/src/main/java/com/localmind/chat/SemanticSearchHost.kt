package com.localmind.chat

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun SemanticSearchHost(
    model: StoredModel?,
    preferGpu: Boolean,
    onChooseModel: () -> Unit,
    onClose: () -> Unit
) {
    key(model?.id, preferGpu) {
        SemanticCollection(model, preferGpu, onChooseModel, onClose)
    }
}

@Composable
private fun SemanticCollection(
    model: StoredModel?,
    preferGpu: Boolean,
    onChooseModel: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val file = remember(model) { model?.let { File(context.filesDir, "models/${it.id}.${it.format}") } }
    val engine = remember(file, preferGpu) { file?.let { SemanticEmbedder(it, File(context.cacheDir, "semantic"), preferGpu) } }
    var workspace by remember { mutableStateOf<SemanticWorkspace?>(null) }
    var items by remember { mutableStateOf(emptyList<SemanticItem>()) }
    var hits by remember { mutableStateOf<List<SemanticHit>?>(null) }
    var resultQuery by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(if (model == null) null else "Открываю коллекцию…") }
    var error by remember { mutableStateOf<String?>(null) }
    var notesSaved by remember { mutableIntStateOf(0) }
    var operation by remember { mutableStateOf<Job?>(null) }

    fun clearResults() {
        hits = null
        resultQuery = null
    }

    fun failure(e: Exception): String = e.localizedMessage?.takeIf { it.isNotBlank() }
        ?: "Не удалось выполнить операцию. Попробуйте ещё раз."

    fun run(label: String, action: suspend SemanticWorkspace.() -> Unit) {
        val current = workspace ?: return
        if (status != null) return
        status = label
        error = null
        operation = scope.launch {
            try {
                current.action()
            } catch (cancelled: CancellationException) {
                if (scope.isActive) withContext(NonCancellable) {
                    try {
                        items = current.list()
                    } catch (e: Exception) {
                        error = failure(e)
                    }
                }
                throw cancelled
            } catch (e: Exception) {
                error = failure(e)
            } finally {
                status = null
            }
        }
    }

    LaunchedEffect(engine) {
        if (engine == null || model == null || file == null) return@LaunchedEffect
        try {
            ChatInference.get(context).withSemanticWorkspace {
                try {
                    val collection = withContext(Dispatchers.IO) {
                        engine.inspect()
                        SemanticWorkspace(context, semanticSpaceKey(file, model.id), engine)
                    }
                    items = collection.list()
                    workspace = collection
                    status = null
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable + Dispatchers.IO) { engine.close() }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            error = failure(e)
            status = null
        }
    }

    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) run("Добавляю файлы…") {
            clearResults()
            val failures = mutableListOf<String>()
            uris.distinct().forEachIndexed { index, uri ->
                status = "Добавляю файл ${index + 1} из ${uris.size}…"
                try {
                    addFile(uri)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    failures.add("Файл ${index + 1} — ${failure(e)}")
                }
            }
            items = list()
            error = failures.takeIf { it.isNotEmpty() }?.joinToString("\n")
        }
    }

    SemanticSearchScreen(
        modelName = model?.name?.takeIf { workspace != null || status != null },
        materials = items, results = hits, resultQuery = resultQuery,
        busy = status != null, status = status, error = error,
        onChooseModel = onChooseModel,
        onAddNote = { note -> run("Добавляю заметку…") {
            addNote(note)
            notesSaved++
            clearResults()
            items = list()
        } },
        onPickFiles = {
            val types = mutableListOf("text/*", "application/octet-stream")
            if (workspace?.supportsImages == true) types.add("image/*")
            try {
                files.launch(types.toTypedArray())
            } catch (_: ActivityNotFoundException) {
                error = "На устройстве нет приложения для выбора файлов."
            }
        },
        onRemove = { id -> run("Удаляю материал…") {
            remove(id)
            clearResults()
            items = list()
        } },
        onSearch = { query -> run("Ищу совпадения…") {
            clearResults()
            hits = search(query)
            resultQuery = query.trim()
        } },
        onClose = onClose,
        notesSaved = notesSaved,
        supportsImages = workspace?.supportsImages ?: true,
        onCancelOperation = if (operation?.isActive == true && status != null) ({
            status = "Завершаю текущую операцию…"
            operation?.cancel()
        }) else null,
        loadThumbnail = { id -> workspace?.thumbnail(id) }
    )
}
