package com.example.liquidlauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private data class Layers(val full: ImageBitmap, val blurred: ImageBitmap)

@Composable
internal fun Wallpaper(style: Int, photo: String?, dockBounds: Rect?) {
    val context = LocalContext.current
    val layers by produceState<Layers?>(null, style, photo) {
        value = withContext(Dispatchers.IO) {
            val bitmap = if (style == 3 && photo != null) readPhoto(context, photo) else null
            val full = bitmap ?: artwork(style.coerceIn(0, 2))
            // Filter twice on a small raster so the glass also works on Android 8–11.
            val scale = 96f / maxOf(full.width, full.height)
            var small = Bitmap.createScaledBitmap(full, maxOf(1, (full.width * scale).roundToInt()),
                maxOf(1, (full.height * scale).roundToInt()), true)
            repeat(2) { small = blurPass(small) }
            Layers(full.asImageBitmap(), small.asImageBitmap())
        }
    }
    val images = layers ?: return
    Image(images.full, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    if (dockBounds != null) {
        Box(Modifier.fillMaxSize().drawWithContent {
            val outline = androidx.compose.ui.graphics.Path().apply {
                addRoundRect(RoundRect(dockBounds, CornerRadius(28.dp.toPx())))
            }
            clipPath(outline) { this@drawWithContent.drawContent() }
        }) {
            Image(images.blurred, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

private fun blurPass(source: Bitmap): Bitmap {
    val w = source.width
    val h = source.height
    val input = IntArray(w * h)
    val output = IntArray(w * h)
    source.getPixels(input, 0, w, 0, 0, w, h)
    for (y in 0 until h) for (x in 0 until w) {
        var red = 0
        var green = 0
        var blue = 0
        for (dy in -2..2) for (dx in -2..2) {
            val pixel = input[(y + dy).coerceIn(0, h - 1) * w + (x + dx).coerceIn(0, w - 1)]
            red += android.graphics.Color.red(pixel)
            green += android.graphics.Color.green(pixel)
            blue += android.graphics.Color.blue(pixel)
        }
        output[y * w + x] = android.graphics.Color.rgb(red / 25, green / 25, blue / 25)
    }
    return Bitmap.createBitmap(output, w, h, Bitmap.Config.ARGB_8888)
}

private fun readPhoto(context: Context, path: String): Bitmap? = runCatching {
    val uri = Uri.parse(path)
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    options.inJustDecodeBounds = false
    while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize.coerceAtLeast(1) > 2048) {
        options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
    }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}.getOrNull()

private fun artwork(index: Int): Bitmap {
    val colors = listOf(
        listOf("#141431", "#2F3B85", "#5A75EE", "#AAA3FE", "#623F99", "#242457"),
        listOf("#092D39", "#22636C", "#3D999A", "#A7E3D0", "#227877", "#143D53"),
        listOf("#40233F", "#86425C", "#DB8290", "#FFD2AC", "#B55977", "#532D51")
    )[index].map { android.graphics.Color.parseColor(it) }
    val bitmap = Bitmap.createBitmap(800, 1000, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    fun shade(y: Float, endY: Float, vararg stops: Int) {
        paint.shader = LinearGradient(60f, y, 660f, endY, stops, null, Shader.TileMode.CLAMP)
    }
    shade(0f, 900f, colors[0], colors[1])
    canvas.drawRect(0f, 0f, 800f, 1000f, paint)
    val crest = Path().apply {
        moveTo(0f, 620f)
        cubicTo(270f, 585f, 420f, 235f, 800f, 145f)
        lineTo(800f, 1000f); lineTo(0f, 1000f); close()
    }
    shade(210f, 850f, colors[1], colors[3], colors[2])
    canvas.drawPath(crest, paint)
    val foreground = Path().apply {
        moveTo(0f, 390f)
        cubicTo(220f, 620f, 460f, 855f, 800f, 570f)
        lineTo(800f, 1000f); lineTo(0f, 1000f); close()
    }
    shade(420f, 950f, colors[3], colors[4], colors[5])
    canvas.drawPath(foreground, paint)
    return bitmap
}

