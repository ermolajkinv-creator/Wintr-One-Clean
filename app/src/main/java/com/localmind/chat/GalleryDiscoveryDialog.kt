package com.localmind.chat

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun GalleryDiscoveryDialog(
    onImport: (Uri) -> Unit,
    onPickFile: () -> Unit,
    onCatalog: () -> Unit,
    onBatch: (List<DiscoveredModel>) -> Unit,
    onDismiss: () -> Unit,
    targetFileName: String? = null,
    expectedBytes: Long? = null,
    onMissingModel: (() -> Unit)? = null,
    missingActionLabel: String = "Скачать модель",
    onNoMatch: (() -> Boolean)? = null,
) {
    var termux by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val resolver = context.contentResolver
    val prefs = remember { context.getSharedPreferences("gallery_import", Context.MODE_PRIVATE) }
    var folder by rememberSaveable { mutableStateOf(prefs.getString("tree", null)) }
    var revision by rememberSaveable { mutableIntStateOf(0) }
    var performedInitialScan by rememberSaveable(targetFileName) { mutableStateOf(false) }
    var files by remember(targetFileName, expectedBytes, revision) { mutableStateOf<GalleryFiles?>(null) }
    var permissionNotice by rememberSaveable { mutableStateOf<String?>(null) }
    val import by rememberUpdatedState(onImport)
    val noMatch by rememberUpdatedState(onNoMatch)
    val close by rememberUpdatedState(onDismiss)
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) {
            val previous = prefs.getString("tree", null)
            permissionNotice = null
            try {
                resolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                prefs.edit().putString("tree", tree.toString()).apply()
                if (previous != null && previous != tree.toString()) {
                    try {
                        resolver.releasePersistableUriPermission(Uri.parse(previous), Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } catch (_: SecurityException) {
                        // The old permission may already have been revoked.
                    }
                }
            } catch (_: SecurityException) {
                permissionNotice = "После перезапуска эту папку потребуется выбрать снова."
            }
            files = null
            folder = tree.toString()
            revision++
        }
    }

    LaunchedEffect(targetFileName, expectedBytes, revision) {
        files = null
        val found = findGalleryFiles(resolver, folder?.let(Uri::parse), targetFileName, expectedBytes)
        val firstScan = !performedInitialScan
        performedInitialScan = true
        files = found
        val only = found.models.singleOrNull()
        if (targetFileName != null && only != null) {
            import(only.uri)
        } else if (targetFileName != null && firstScan && found.models.isEmpty() && noMatch?.invoke() == true) {
            close()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Модели на устройстве") },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (targetFileName != null) item { Text(targetFileName, style = MaterialTheme.typography.titleSmall) }
                item {
                    OutlinedButton(onClick = { pickFolder.launch(folder?.let(Uri::parse)) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Выбрать папку")
                    }
                }
                item {
                    OutlinedButton(
                        onClick = {
                            pickFolder.launch(DocumentsContract.buildDocumentUri("com.localmind.chat.gpu.models", "library"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Из отдельного LocalMind") }
                    Text("В меню файлов выбери LocalMind GPU → Модели и разреши доступ. Нужен LocalMind GPU 1.13 или новее. Оригиналы останутся в приложении.",
                        style = MaterialTheme.typography.bodySmall)
                }
                val result = files
                if (result == null) {
                    item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                } else {
                    if (targetFileName == null && folder != null) {
                        val inFolder = result.models.filter { DocumentsContract.isTreeUri(it.uri) }
                        if (inFolder.isNotEmpty()) item {
                            val size = Formatter.formatFileSize(context, inFolder.sumOf { it.size ?: 0L })
                            Text("Только из выбранной папки · " + if (inFolder.all { it.size != null }) size else "размер неизвестен")
                            androidx.compose.material3.Button(onClick = { onBatch(inFolder) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Импортировать все · ${inFolder.size}")
                            }
                        }
                    }
                    if (result.models.isEmpty()) item {
                        Text(if (targetFileName != null) "Копия этой модели не найдена в доступных папках."
                            else "В доступных папках пока нет моделей GGUF или LiteRT-LM.")
                    } else {
                        item { Text("Выберите модель для импорта в LocalMind.") }
                        items(result.models, key = { it.uri.toString() }) { model ->
                            OutlinedButton(onClick = { import(model.uri) }, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(model.name)
                                    val size = model.size?.let { Formatter.formatFileSize(context, it) }
                                    Text(listOfNotNull(model.location, size).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    item {
                        Text("Можно открыть папку с моделями один раз. В следующий раз LocalMind проверит её сам.",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    items(result.notices) { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    permissionNotice?.let { notice -> item { Text(notice, style = MaterialTheme.typography.bodySmall) } }
                    item { TextButton(onClick = onPickFile) { Text("Выбрать файл") } }
                    item { TextButton(onClick = { termux = true }) { Text("Команда для Termux") } }
                    if (onMissingModel != null && result.models.isEmpty()) {
                        item { TextButton(onClick = onMissingModel) { Text(missingActionLabel) } }
                    }
                    item {
                        Text("Если модель скачана внутри Google AI Edge Gallery, её можно запустить в Gallery через каталог.",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    item { TextButton(onClick = onCatalog) { Text("Каталог Gallery") } }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
    )
    if (termux) TermuxHelp { termux = false }
}
