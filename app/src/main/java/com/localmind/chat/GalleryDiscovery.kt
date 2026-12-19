package com.localmind.chat

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.MediaStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

// Google distributes the dotted ID. Rebuilding the public Gradle project uses the second ID.
private val galleryPackages = listOf("com.google.ai.edge.gallery", "com.google.aiedge.gallery")
private const val GALLERY_SCHEME = "com.google.ai.edge.gallery"

/** The public Gallery integration is navigation. Gallery retains ownership of its weights. */
internal fun openGalleryTask(
    context: Context, taskId: String?, modelName: String?, prompt: String? = null,
): Boolean {
    val uri = Uri.Builder().scheme(GALLERY_SCHEME)
    when {
        taskId.isNullOrBlank() -> uri.authority("global_model_manager")
        modelName.isNullOrBlank() -> uri.authority(taskId)
        else -> uri.authority("model").appendPath(taskId).appendPath(modelName)
    }
    if (!prompt.isNullOrBlank()) uri.appendQueryParameter("query", prompt)
    val intent = Intent(Intent.ACTION_VIEW, uri.build())
    for (appId in galleryPackages) {
        try {
            context.startActivity(intent.setPackage(appId))
            return true
        } catch (_: ActivityNotFoundException) {
            // Try the other distribution of Gallery.
        } catch (_: SecurityException) {
            // A disabled or restricted profile may reject this activity.
        }
    }
    return false
}

internal data class DiscoveredModel(val uri: Uri, val name: String, val size: Long?, val location: String)

internal data class GalleryFiles(val models: List<DiscoveredModel>, val notices: List<String>)

internal fun isGalleryFileMatch(name: String, size: Long?, targetFileName: String?, expectedBytes: Long?): Boolean {
    if (size == 0L || !(name.endsWith(".gguf", true) || name.endsWith(".litertlm", true))) return false
    if (targetFileName == null) return true
    return name.equals(targetFileName, ignoreCase = true) &&
        (size == null || expectedBytes == null || expectedBytes <= 0L || size == expectedBytes)
}

/** Search only published Download rows readable by this app and a directory explicitly granted by the user. */
internal suspend fun findGalleryFiles(
    resolver: ContentResolver, tree: Uri?, targetFileName: String?, expectedBytes: Long?,
): GalleryFiles = withContext(Dispatchers.IO) {
    val models = linkedMapOf<String, DiscoveredModel>()
    val notices = mutableListOf<String>()
    val job = currentCoroutineContext()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        try {
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val columns = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.RELATIVE_PATH)
            val root = Environment.DIRECTORY_DOWNLOADS + "/"
            val path = MediaStore.MediaColumns.RELATIVE_PATH
            val nameColumn = MediaStore.MediaColumns.DISPLAY_NAME
            val filter = "($path=? OR $path LIKE ?) AND ($nameColumn LIKE ? OR $nameColumn LIKE ?) AND is_pending=0"
            resolver.query(collection, columns, filter, arrayOf(root, root + "LocalMind/%", "%.gguf", "%.litertlm"), null)?.use { rows ->
                while (rows.moveToNext()) {
                    job.ensureActive()
                    val name = rows.getString(1) ?: continue
                    val size = rows.getLong(2).takeUnless { rows.isNull(2) || it < 0 }
                    if (!isGalleryFileMatch(name, size, targetFileName, expectedBytes)) continue
                    val directory = rows.getString(3).orEmpty().trimEnd('/')
                    val uri = ContentUris.withAppendedId(collection, rows.getLong(0))
                    models["primary:$directory/$name"] = DiscoveredModel(uri, name, size, directory)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: RuntimeException) {
            notices += "Чтобы проверить загрузки, выберите папку с моделями."
        }
    }

    if (tree != null) {
        try {
            val rootId = DocumentsContract.getTreeDocumentId(tree)
            val rootUri = DocumentsContract.buildDocumentUriUsingTree(tree, rootId)
            val rootName = resolver.query(rootUri, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)
                ?.use { rows -> if (rows.moveToFirst()) rows.getString(0) else null } ?: "Выбранная папка"
            val pending = ArrayDeque<Pair<String, String>>()
            val visited = mutableSetOf(rootId)
            pending.add(rootId to rootName)
            val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME,
                Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE)
            while (pending.isNotEmpty()) {
                job.ensureActive()
                val (id, location) = pending.removeFirst()
                val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id)
                val cursor = resolver.query(children, columns, null, null, null)
                    ?: error("Папка недоступна")
                cursor.use { rows ->
                    while (rows.moveToNext()) {
                        job.ensureActive()
                        val childId = rows.getString(0) ?: continue
                        val name = rows.getString(1) ?: continue
                        if (rows.getString(2) == Document.MIME_TYPE_DIR) {
                            if (visited.add(childId)) pending.addLast(childId to "$location/$name")
                        } else {
                            val size = rows.getLong(3).takeUnless { rows.isNull(3) || it < 0 }
                            if (!isGalleryFileMatch(name, size, targetFileName, expectedBytes)) continue
                            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, childId)
                            // A model shared by both MediaStore and ExternalStorageProvider is one choice.
                            val key = if (tree.authority == "com.android.externalstorage.documents") childId else uri.toString()
                            models[key] = DiscoveredModel(uri, name, size, location)
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: RuntimeException) {
            notices += "Не удалось прочитать всю выбранную папку. Проверьте доступ или выберите её заново."
        }
    }
    // A provider can publish metadata while denying reads. In that case the automatic
    // path must still be able to hand off a private model to Gallery.
    val usable = if (targetFileName == null) models.values else models.values.filter { model ->
        job.ensureActive()
        try {
            resolver.openAssetFileDescriptor(model.uri, "r")?.use { true } ?: false
        } catch (_: SecurityException) {
            false
        } catch (_: java.io.IOException) {
            false
        }
    }
    GalleryFiles(usable.sortedWith(compareBy({ it.name.lowercase() }, { it.location })), notices)
}
