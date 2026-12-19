package com.example.liquidlauncher

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator

data class LauncherApp(
    val component: ComponentName,
    val name: String,
    val icon: ImageBitmap,
    val removable: Boolean
)

data class AppCatalog(val all: List<LauncherApp>, val dock: List<LauncherApp>)

internal suspend fun loadApps(context: Context): AppCatalog = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val collator = Collator.getInstance()
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val entries = pm.queryIntentActivities(intent, 0).mapNotNull { resolve ->
        val info = resolve.activityInfo
        if (info.packageName == context.packageName || !info.exported) return@mapNotNull null
        val component = ComponentName(info.packageName, info.name)
        val label = runCatching { resolve.loadLabel(pm).toString() }.getOrDefault(info.packageName)
        fun Drawable.bitmap() = toBitmap(128, 128).asImageBitmap()
        val icon = runCatching { resolve.loadIcon(pm).bitmap() }.getOrElse { pm.defaultActivityIcon.bitmap() }
        LauncherApp(component, label, icon, info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM == 0)
    }.distinctBy { it.component }.sortedWith(compareBy<LauncherApp, String>(collator) { it.name }
        .thenBy { it.component.flattenToString() })

    val defaults = listOf(
        Intent(Intent.ACTION_DIAL),
        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org")),
        Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
    ).mapNotNull { action ->
        val pkg = action.resolveActivity(pm)?.packageName
        entries.firstOrNull { it.component.packageName == pkg }
    }
    AppCatalog(entries, (defaults + entries).distinctBy { it.component }.take(8))
}

internal fun Context.openApp(app: LauncherApp, options: Bundle? = null) =
    startSafely(Intent.makeMainActivity(app.component), "Не удалось открыть приложение", options)

internal fun Context.showDetails(app: LauncherApp) =
    startSafely(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app.packageUri()), "Сведения недоступны")

@Suppress("DEPRECATION")
internal fun Context.uninstall(app: LauncherApp) =
    startSafely(Intent(Intent.ACTION_UNINSTALL_PACKAGE, app.packageUri()), "Удаление недоступно")

private fun LauncherApp.packageUri(): Uri = Uri.fromParts("package", component.packageName, null)

private fun Context.startSafely(intent: Intent, failure: String, options: Bundle? = null) {
    try {
        startActivity(intent, options)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, failure, Toast.LENGTH_SHORT).show()
    } catch (_: SecurityException) {
        Toast.makeText(this, failure, Toast.LENGTH_SHORT).show()
    }
}

