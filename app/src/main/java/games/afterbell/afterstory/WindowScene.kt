package games.afterbell.afterstory

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import games.afterbell.sudo.Gallery
import kotlin.math.*

internal fun WindowState.actor() = routes.first { it.id == if (id == "all") "yuna" else id }
internal fun WindowState.spots() = listOf("Спираль", if (id == "all") "Компостер Юны" else actor().name, WindowStory.item(id))

/** Window, film and three inspectable areas. The hit targets follow the artwork on rotation. */
internal class WindowScene(
    context: Context,
    private val art: Gallery,
    private val state: WindowState,
    lead: Route = state.actor(),
    pressure: Int = 0,
    private val inspect: ((Int) -> Unit)? = null
) : FrameLayout(context) {
    private val density = resources.displayMetrics.density
    private val cover = inspect == null
    private val actor = lead.id
    private val overwritten = state.originalTake != null
    private val tension = when {
        overwritten -> 3
        WindowStory.page(state).ending != null -> 0
        pressure < 0 -> 0
        else -> max(pressure, if (state.node == "start" && state.clues == 0) 1 else 2)
    }
    private val lighting = RoomLighting(RoomLight.read(context), tension)
    private val mirror = Path()
    private val closeUp = overwritten && state.id in listOf("mio", "aki", "rin")
    private val room = when {
        closeUp -> state.id + "Fear"
        overwritten -> "server"
        state.id == "yuna" -> "window"
        else -> "window_" + state.id
    }
    private val light = if (tension == 3) 0x00ff253b else when (state.id) {
        "mio" -> 0x0052bdff
        "aki" -> 0x00ff5797
        "rin" -> 0x0010d8ad
        "all" -> 0x00b073ff
        else -> 0x00347dff
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val centers = Array(3) { PointF() }
    private val sky = RectF()
    private val loops = Path()
    private val measure = PathMeasure()
    private val bead = FloatArray(2)
    private var radius = 0f
    private var actorHeight = 0f
    private var actorY = 0f
    private var moving = false
    private var fade: Shader? = null
    private var glow: Shader? = null
    private val trace = Path()
    private var lastTouch = 0L
    private val tick = Path().apply { moveTo(-4f, 0f); lineTo(-1f, 3f); lineTo(5f, -4f) }

    init {
        setWillNotDraw(false)
        if (!cover) state.spots().forEachIndexed { index, label ->
            addView(object : View(context) {
                override fun onTouchEvent(event: MotionEvent): Boolean {
                    if (index != 0) return super.onTouchEvent(event)
                    // Draw on the glass. A tap and a completed stroke both reveal the clue.
                    val x = event.x + left
                    val y = event.y + top
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            trace.rewind()
                            trace.moveTo(x, y)
                            isPressed = true
                        }
                        MotionEvent.ACTION_MOVE -> trace.lineTo(x, y)
                        MotionEvent.ACTION_CANCEL -> isPressed = false
                        MotionEvent.ACTION_UP -> {
                            isPressed = false
                            performClick()
                        }
                    }
                    lastTouch = SystemClock.uptimeMillis()
                    this@WindowScene.invalidate()
                    return true
                }
            }.apply {
                contentDescription = label
                isFocusable = true
                setOnClickListener { inspect?.invoke(index) }
            })
        }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        moving = visibility == VISIBLE && ValueAnimator.areAnimatorsEnabled()
        if (moving) invalidate()
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w < 1 || h < 1) return
        // Crop around the mullion and keep the ledge visible on tall displays.
        val sw = max(w, h * 1.5f)
        val sh = sw / 1.5f
        val cx = w * if (cover) .51f else .30f
        val cy = h * .37f
        val x0 = (cx - sw * .305f).coerceIn(w - sw, 0f)
        val y0 = (cy - sh * .355f).coerceIn(h - sh, 0f)
        if (overwritten) sky.set(0f, 0f, w, h) else sky.set(x0, y0, x0 + sw, y0 + sh)
        centers[0].set(cx, cy)
        centers[1].set(w * if (cover) .795f else .735f, h * .64f)
        centers[2].set(w * .25f, min(h * .83f, y0 + sh * .825f))
        radius = min(w * .197f, h * .267f)
        actorHeight = min(w * if (cover) .85f else 1.21f, h * if (cover) 1.72f else 1.19f)
        actorY = max(h - actorHeight, h * .035f)
        if (!cover) {
            fun target(i: Int, l: Float, t: Float, r: Float, b: Float) {
                getChildAt(i).layout(l.toInt(), t.toInt(), r.toInt(), b.toInt())
            }
            target(0, 0f, 0f, w * .53f, h * .64f)
            target(1, w * .53f, 0f, w, h)
            target(2, 0f, h * .64f, w * .53f, h)
        }
        // An uneven continuous coil, like a pen mark on the pane.
        loops.rewind()
        for (i in 0..196) {
            val f = i / 196f
            val a = 23.8f * f - .6f
            val r = radius * (.26f + .72f * f + .076f * sin(1.7f * a))
            val x = cx + r * cos(a) + .13f * radius * sin(.48f * a)
            val y = cy + r * .88f * sin(a) + .17f * radius * cos(.74f * a)
            if (i == 0) loops.moveTo(x, y) else loops.lineTo(x, y)
        }
        measure.setPath(loops, false)
        lighting.layout(w, h, centers[1].x, actorY + actorHeight * .24f)
        mirror.rewind()
        mirror.addOval(cx - radius, cy - radius, cx + radius, cy + radius, Path.Direction.CW)
        glow = RadialGradient(cx, cy, radius * 1.43f, 0x80000000.toInt() or light, light, Shader.TileMode.CLAMP)
        fade = if (cover) LinearGradient(0f, 0f, w * .69f, 0f,
            intArrayOf(0xff081020.toInt(), 0xdd0a1429.toInt(), 0x00091221),
            floatArrayOf(0f, .43f, 1f), Shader.TileMode.CLAMP)
        else LinearGradient(0f, h * .85f, 0f, h, 0x0008101f, 0xff080f1c.toInt(), Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        if (radius <= 0f) return
        val time = if (moving) SystemClock.uptimeMillis() else 0L
        val phase = (time % 6200L) / 6200f
        art.paint(canvas, room, sky, light = lighting.backdrop)
        lighting.illuminate(canvas)
        // The reflection looks back from the wrong pane. It steps closer when jealousy rises.
        if (!cover && !overwritten && tension >= 2) {
            val cx = centers[0].x
            val cy = centers[0].y
            val size = radius * (if (tension == 3) 4.65f else 3.4f)
            canvas.save()
            canvas.clipPath(mirror)
            canvas.scale(-1f, 1f, cx, cy)
            val dx = if (actor == "aki") size * .078f else 0f
            art.actor(canvas, actor, cx - dx, cy - radius, size, lighting.reflection)
            canvas.restore()
        }
        paint.color = Color.WHITE
        paint.shader = glow
        canvas.drawRect(sky, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = radius * .117f
        paint.color = 0x55000000 or light
        canvas.drawPath(loops, paint)
        paint.strokeWidth = radius * .046f
        paint.color = Color.BLACK or light
        canvas.drawPath(loops, paint)
        paint.strokeWidth = radius * .014f
        paint.color = 0xffb7d6ef.toInt() or light
        canvas.drawPath(loops, paint)
        if (SystemClock.uptimeMillis() - lastTouch < 750) canvas.drawPath(trace, paint)
        paint.style = Paint.Style.FILL
        for (i in 0..12) {
            measure.getPosTan(measure.length * ((phase + 1 - i * .003f) % 1f), bead, null)
            paint.color = Color.argb(255 - i * 19, 215, 254, 255)
            canvas.drawCircle(bead[0], bead[1], radius * .049f, paint)
        }
        // Light reflected from the projector in drifting dust.
        for (i in 1..19) {
            val x = width * ((i * .397f) % 1f)
            val y = height * ((i * .233f + phase) % 1f)
            paint.color = Color.argb((155 * sin(PI * y / height)).toInt(), 255, 227, 159)
            canvas.drawCircle(x, y, density * (.55f + i % 4 * .28f), paint)
        }
        val actorX = centers[1].x - if (actor == "aki") actorHeight * .074f else 0f
        if (!closeUp) art.actor(canvas, actor, actorX, actorY, actorHeight, lighting.subject)
        lighting.shade(canvas)
        if (overwritten) {
            canvas.drawColor(0x39810012)
            paint.color = 0x5204091a
            paint.strokeWidth = density
            var y = 0f
            while (y < height) {
                canvas.drawLine(0f, y, width.toFloat(), y, paint)
                y += 4 * density
            }
        }
        if (!cover) drawObject(canvas)
        paint.color = Color.WHITE
        paint.shader = fade
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
        if (!cover) for (i in 0..2) {
            val found = (state.clues and (1 shl i)) != 0
            val p = centers[i]
            canvas.save()
            canvas.translate(p.x + if (i == 2) radius * .65f else 0f, p.y)
            val scale = min(density, height / 145f)
            canvas.scale(scale, scale)
            paint.color = if (found) 0xff86eedc.toInt() else 0xe5091732.toInt()
            canvas.drawCircle(0f, 0f, 11f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.45f
            paint.color = if (found) 0xff0a3540.toInt() else 0xffffe7b6.toInt()
            if (found) canvas.drawPath(tick, paint) else {
                canvas.drawCircle(0f, 0f, 10.5f, paint)
                canvas.rotate(45f)
                canvas.drawRect(-3.2f, -3.2f, 3.2f, 3.2f, paint)
                paint.color = 0x9cfff0cc.toInt()
                canvas.drawCircle(0f, 0f, 15 + 1.8f * sin(phase * 12.566f), paint)
            }
            paint.style = Paint.Style.FILL
            canvas.restore()
        }
        if (moving) postInvalidateDelayed(if (cover) 66L else 33L)
    }

    private fun drawObject(c: Canvas) {
        c.save()
        val p = centers[2]
        c.translate(p.x, p.y)
        val s = radius / 80f
        c.scale(s, s)
        val brass = 0xffffce87.toInt()
        val ink = 0xff17203a.toInt()
        fun box(x: Int, y: Int, w: Int, h: Int, color: Int) {
            paint.color = color
            c.drawRoundRect(x.toFloat(), y.toFloat(), (x+w).toFloat(), (y+h).toFloat(), 2f, 2f, paint)
        }
        paint.color = 0x99201326.toInt()
        c.drawOval(-44f, 6f, 41f, 18f, paint)
        c.rotate(-8f)
        when (state.id) {
            "yuna" -> {
                box(0, 8, 41, 5, ink)
                for (i in 0..4) box(20+i*4, 9, 2, 2, brass)
                c.translate(0f, -8f)
                c.scale(1f, .77f)
                for (r in 34 downTo 28 step 2) {
                    paint.color = if (r % 4 == 0) brass else ink
                    c.drawCircle(0f, 0f, r.toFloat(), paint)
                }
                paint.color = ink
                c.drawCircle(0f, 0f, 5f, paint)
                repeat(6) { c.drawCircle(0f, 18f, 7f, paint); c.rotate(60f) }
            }
            "mio" -> {
                box(-36, -22, 72, 39, ink)
                box(-31, 5, 65, 8, brass)
                box(-36, -25, 72, 31, 0xff2452a2.toInt())
                box(-20, -14, 33, 2, brass)
                box(11, 6, 6, 15, 0xffed5c55.toInt())
            }
            "aki" -> {
                c.save()
                c.rotate(30f)
                box(7, -61, 2, 42, brass)
                c.restore()
                box(-38, -30, 75, 43, ink)
                box(-34, -26, 67, 35, brass)
                paint.color = ink
                c.drawCircle(-14f, -9f, 14f, paint)
                box(6, -21, 21, 7, ink)
                box(11, -9, 12, 12, ink)
            }
            "rin" -> {
                box(-26, -36, 52, 54, Color.WHITE)
                art.paint(c, "station", RectF(-22f, -32f, 22f, 6f))
            }
            else -> {
                box(-38, -23, 76, 35, brass)
                for (y in -21..9 step 6) box(18, y, 2, 3, ink)
                box(-29, -14, 36, 3, ink)
                box(-29, -5, 27, 2, ink)
            }
        }
        c.restore()
    }
}
