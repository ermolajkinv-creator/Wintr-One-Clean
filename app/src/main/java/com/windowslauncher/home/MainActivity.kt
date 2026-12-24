package com.windowslauncher.home

import android.content.Intent
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.Color as AndroidColor
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LauncherApp(val label: String, val packageName: String, val activityName: String, val icon: Drawable)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(typography = dev.wintr.suite.TerraTypography) { WindowsHome() } }
    }
}

private fun Drawable.toBitmapImage(): androidx.compose.ui.graphics.ImageBitmap {
    val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    setBounds(0, 0, 96, 96)
    draw(canvas)
    return bmp.asImageBitmap()
}

@Composable
fun WindowsHome() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("launcher", 0) }
    var wallpaper by remember { mutableStateOf(prefs.getString("wallpaper", null)) }
    var startOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000L) } }
    var dark by remember { mutableStateOf(prefs.getBoolean("dark", true)) }
    val apps = remember {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        ctx.packageManager.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != ctx.packageName }
            .map { LauncherApp(it.loadLabel(ctx.packageManager).toString(), it.activityInfo.packageName, it.activityInfo.name, it.loadIcon(ctx.packageManager)) }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            wallpaper = uri.toString()
            prefs.edit().putString("wallpaper", uri.toString()).apply()
        }
    }
    val bg = if (dark) Color(0xFF0C1428) else Color(0xFFE2EAF8)
    val panel = if (dark) Color(0xED202C44) else Color(0xF2FFFFFF)
    val ink = if (dark) Color.White else Color(0xFF1A2944)
    val openApp: (LauncherApp) -> Unit = { app ->
        try {
            ctx.startActivity(Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                setClassName(app.packageName, app.activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {}
        startOpen = false
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(bg)) {
        val wide = maxWidth > 600.dp
        if (wallpaper != null) {
            val image = remember(wallpaper) {
                try { ctx.contentResolver.openInputStream(Uri.parse(wallpaper))?.use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }
                catch (_: Exception) { null }
            }
            if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF061326), Color(0xFF184A93), Color(0xFF5B93DC)))))
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(90.dp),
            modifier = Modifier.fillMaxSize().padding(bottom = 72.dp, top = 16.dp, start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(apps.take(if (wide) 28 else 12)) { app ->
                AppIcon(app, ink, { openApp(app) })
            }
        }
        if (startOpen || settingsOpen) {
            Box(Modifier.fillMaxSize().clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { startOpen = false; settingsOpen = false })
        }
        AnimatedVisibility(visible = startOpen, modifier = Modifier.align(Alignment.BottomStart), enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 5 }, exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 5 }) {
            Column(
                Modifier.padding(bottom = 72.dp, start = 12.dp, end = 12.dp)
                    .widthIn(max = 510.dp).fillMaxWidth().heightIn(max = 560.dp)
                    .background(panel, RoundedCornerShape(22.dp)).padding(18.dp)
            ) {
                Text("Пуск", color = ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Поиск приложений") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Text("Все приложения", color = ink, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                LazyVerticalGrid(columns = GridCells.Adaptive(84.dp), modifier = Modifier.weight(1f)) {
                    items(apps.filter { it.label.contains(search, true) }) { app ->
                        AppIcon(app, ink) { openApp(app) }
                    }
                }
                TextButton(onClick = { settingsOpen = true; startOpen = false }) { Text("⚙ Настройки") }
            }
        }
        AnimatedVisibility(visible = settingsOpen, modifier = Modifier.align(Alignment.Center), enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.94f, animationSpec = tween(240)), exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.96f, animationSpec = tween(150))) {
            Column(Modifier.padding(20.dp).widthIn(max = 440.dp).fillMaxWidth()
                .background(panel, RoundedCornerShape(22.dp)).padding(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Настройки", color = ink, fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { settingsOpen = false }) { Text("×", color = ink, fontSize = 28.sp) }
                }
                Spacer(Modifier.height(18.dp))
                Button(onClick = { picker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Выбрать обои из галереи") }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Тёмная тема", color = ink, modifier = Modifier.weight(1f))
                    Switch(checked = dark, onCheckedChange = { dark = it; prefs.edit().putBoolean("dark", it).apply() })
                }
                TextButton(onClick = { wallpaper = null; prefs.edit().remove("wallpaper").apply() }) { Text("Сбросить обои") }
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(64.dp)
                .background(panel).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            TextButton(onClick = { startOpen = !startOpen; settingsOpen = false }) {
                Text("⊞", color = Color(0xFF42A5F5), fontSize = 30.sp, fontWeight = FontWeight.Bold)
            }
            apps.take(if (wide) 7 else 3).forEach { app ->
                Image(bitmap = remember(app.packageName) { app.icon.toBitmapImage() }, contentDescription = app.label,
                    modifier = Modifier.padding(horizontal = 6.dp).size(34.dp).clickable { openApp(app) })
            }
            Spacer(Modifier.weight(1f))
            Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(now), color = ink, fontSize = 13.sp)
            TextButton(onClick = { settingsOpen = true; startOpen = false }) { Text("⚙", color = ink, fontSize = 20.sp) }
        }
    }
}

@Composable
private fun AppIcon(app: LauncherApp, color: Color, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "iconPress")
    Column(Modifier.width(86.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clickable(interactionSource = interaction, indication = null, onClick = onClick).padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Image(bitmap = remember(app.packageName) { app.icon.toBitmapImage() }, contentDescription = app.label,
            modifier = Modifier.size(46.dp))
        Spacer(Modifier.height(5.dp))
        Text(app.label, color = color, fontSize = 11.sp, lineHeight = 13.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
}

