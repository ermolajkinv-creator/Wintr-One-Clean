package games.afterbell.afterstory

import android.content.Context
import android.graphics.*
import kotlin.math.max

/** Keep text, controls and touch targets independent of the lighting of the illustration. */
internal enum class RoomLight(val title: String, val direction: String) {
    NIGHT("Ночь", "В комнате синий свет из окна."),
    LAMP("Лампа", "Горит тёплая лампа. Теперь видны мелкие детали."),
    DARK("Тьма", "Свет погас. Видны спираль и отражение в стекле.");

    val next get() = entries[(ordinal + 1) % entries.size]
    fun advance(context: Context) {
        context.getSharedPreferences("sudo_window", 0).edit().putString("light", next.name).apply()
    }
    companion object {
        fun read(context: Context): RoomLight {
            val value = context.getSharedPreferences("sudo_window", 0).getString("light", null)
            return entries.firstOrNull { it.name == value } ?: NIGHT
        }
    }
}

/** Per-scene filters. No intermediate full-size bitmaps or framebuffer copies. */
internal class RoomLighting(val mode: RoomLight, val pressure: Int) {
    private fun grade(r: Float, g: Float, b: Float, lift: Float = 0f) =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(floatArrayOf(
                r,0f,0f,0f,lift, 0f,g,0f,0f,lift, 0f,0f,b,0f,lift, 0f,0f,0f,1f,0f))
        }
    private val t = pressure.coerceIn(0, 3) / 3f
    val backdrop = when (mode) {
        RoomLight.LAMP -> grade(1.14f,1.08f,1f,12f)
        RoomLight.NIGHT -> grade(.84f + .1f*t,.88f - .3f*t,1.04f - .23f*t)
        RoomLight.DARK -> grade(.31f + .12f*t,.33f - .13f*t,.54f - .19f*t,-5f)
    }
    val subject = when (mode) {
        RoomLight.LAMP -> grade(1.06f,1.02f,.97f,8f)
        RoomLight.NIGHT -> grade(1f,1f - .1f*t,1.03f - .09f*t)
        RoomLight.DARK -> grade(.68f + .12f*t,.63f - .19f*t,.79f - .22f*t)
    }
    val reflection = grade(.82f,.86f,1.06f).apply { alpha = 28 + (68 * t).toInt() }
    private val lamp = Paint()
    private val vignette = Paint()
    private val spill = Paint()

    fun layout(w: Float, h: Float, x: Float, y: Float) {
        val span = max(w, h).coerceAtLeast(1f)
        lamp.shader = RadialGradient(x, y, span * .59f, when (mode) {
            RoomLight.LAMP -> 0x6fffbe65
            RoomLight.NIGHT -> 0x286aafff
            RoomLight.DARK -> 0x336d95ff
        }, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        vignette.shader = RadialGradient(x, y, span * .89f,
            intArrayOf(0, 0, when (mode) {
                RoomLight.LAMP -> 0x1e1e0821
                RoomLight.NIGHT -> 0x61040517
                RoomLight.DARK -> 0xc502010f.toInt()
            }), floatArrayOf(0f,.26f,1f), Shader.TileMode.CLAMP)
        spill.shader = LinearGradient(0f,h,0f,h*.34f,
            Color.argb((110*t).toInt(), 195, 4, 33), Color.TRANSPARENT, Shader.TileMode.CLAMP)
    }
    fun illuminate(canvas: Canvas) = canvas.drawPaint(lamp)
    fun shade(canvas: Canvas) {
        canvas.drawPaint(vignette)
        if (pressure >= 2) canvas.drawPaint(spill)
    }
}
