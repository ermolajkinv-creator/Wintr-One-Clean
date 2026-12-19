package com.localmind.chat

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Parcelable
import android.provider.OpenableColumns
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File

@Suppress("DEPRECATION")
internal fun sharedModelUri(intent: Intent?): Uri? {
    val uri = when (intent?.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> (intent.getParcelableExtra<Parcelable>(Intent.EXTRA_STREAM) as? Uri)
            ?: intent.clipData?.takeIf { it.itemCount == 1 }?.getItemAt(0)?.uri
        else -> null
    }
    return uri?.takeIf { it.scheme == ContentResolver.SCHEME_CONTENT && !it.authority.isNullOrBlank() }
}

/** Copy under the transient URI grant. The storage provider may be local or streamed. */
internal suspend fun importModelDocument(
    resolver: ContentResolver,
    uri: Uri,
    destination: File,
    progress: suspend (Long, Long?) -> Unit,
): String {
    val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
    val cursorOrNull = try {
        resolver.query(uri, columns, null, null, null)
    } catch (_: UnsupportedOperationException) {
        null  // Some share providers only implement openFile.
    } catch (_: IllegalArgumentException) {
        null  // Metadata is optional; the file signature still has to match.
    }
    val (label, size) = cursorOrNull?.use { cursor ->
        if (!cursor.moveToFirst()) return@use null
        val labelIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
        val bytes = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else null
        val label = if (labelIndex >= 0) cursor.getString(labelIndex) else null
        label to bytes?.takeIf { it >= 0 }
    } ?: (null to null)
    if (size != null) {
        require(size <= destination.parentFile!!.usableSpace) { "Недостаточно места для копии модели" }
    }
    val context = currentCoroutineContext()
    val input = checkNotNull(resolver.openInputStream(uri)) { "Не удалось открыть выбранный файл" }
    return input.buffered().use { stream ->
        stream.mark(8)
        val head = ByteArray(8)
        var read = 0
        while (read < head.size) {
            val count = stream.read(head, read, head.size - read)
            if (count < 0) break
            read += count
        }
        stream.reset()
        val name = modelDocumentName(label, head.copyOf(read))
        var lastUpdate = 0L
        val copied = copyLocalModel(stream, destination, name) { total ->
            context.ensureActive()
            val now = android.os.SystemClock.elapsedRealtime()
            if (now - lastUpdate >= 400) {
                progress(total, size)
                lastUpdate = now
            }
        }
        check(size == null || copied == size) { "Модель скопирована не полностью" }
        name
    }
}

internal fun modelDocumentName(label: String?, head: ByteArray): String {
    val name = label?.substringAfterLast('/')?.substringAfterLast('\\')?.trim()?.takeIf { it.isNotBlank() }
    require(name?.endsWith(".task", ignoreCase = true) != true) {
        "Формат MediaPipe .task не поддерживается. Выберите модель .litertlm или .gguf."
    }
    val format = when {
        head.contentEquals("LITERTLM".toByteArray(Charsets.US_ASCII)) -> "litertlm"
        head.size >= 4 && String(head, 0, 4, Charsets.US_ASCII) == "GGUF" -> "gguf"
        else -> throw IllegalArgumentException("Выберите полный файл модели .litertlm или .gguf")
    }
    val knownExtension = name?.substringAfterLast('.', "")?.lowercase()
    if (name != null && knownExtension in setOf("gguf", "litertlm")) {
        require(format == knownExtension) { "Формат файла не совпадает с расширением модели" }
        return name
    }
    return "${name ?: "model"}.$format"
}

@Composable
internal fun SharedModelDialog(busy: Boolean, onImport: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Импортировать переданную модель?") },
        text = { Text("LocalMind проверит файл, сохранит его в библиотеке и откроет подходящий инструмент.") },
        confirmButton = { TextButton(onClick = onImport, enabled = !busy) { Text("Импортировать") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}
