@file:Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
package games.afterbell.afterstory

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import games.afterbell.sudo.Gallery
import games.afterbell.sudo.hue
import games.afterbell.sudo.white
import games.afterbell.sudo.muted
import games.afterbell.sudo.mint
import kotlin.math.*

private const val FULL = ViewGroup.LayoutParams.MATCH_PARENT
private const val AUTO = ViewGroup.LayoutParams.WRAP_CONTENT
private const val NIGHT = 0xff080f1c.toInt()
private const val PANEL = 0xff17253d.toInt()
private const val GOLD = 0xffffce80.toInt()

/** Keep the current run and the lifetime discoveries separate. Replaying never relocks the group. */
internal class WindowBook(context: Context) {
    private val book = context.getSharedPreferences("sudo_window", Context.MODE_PRIVATE)
    val ids = listOf("yuna", "mio", "aki", "rin")
    fun read(id: String) = WindowStory.restore(book.getString(id, null))?.takeIf { it.id == id }
    fun endings(id: String) = book.getStringSet("seen.$id", emptySet()).orEmpty()
    val completed get() = ids.filter { endings(it).isNotEmpty() }.toSet()
    val found get() = ids.sumOf { (book.getInt("clues.$it", 0) and 7).countOneBits() }
    val unlocked get() = WindowStory.unlocked(completed, found)
    val total get() = (ids + "all").sumOf { endings(it).size }

    fun resume(requested: String? = null): WindowState {
        val id = (requested ?: book.getString("last", null))
            ?.takeIf { it in ids || (it == "all" && unlocked) } ?: "yuna"
        return read(id) ?: WindowState(id)
    }

    fun remember(s: WindowState) {
        val edit = book.edit().putString("last", s.id).putString(s.id, s.pack())
            .putInt("clues." + s.id, book.getInt("clues." + s.id, 0) or s.clues)
        WindowStory.page(s).ending?.let { edit.putStringSet("seen." + s.id, endings(s.id) + it) }
        edit.apply()
    }

    // Only the authored parts of this girl's visit are passed to her chat.
    fun memory(id: String): String {
        val s = read(id) ?: return ""
        val page = WindowStory.page(s)
        if (s.node == "start" && s.clues == 0) return ""
        return buildString {
            append("\nВы вместе были у окна в школе. Если друг об этом вспомнит, учитывай увиденное.")
            for (i in 0..2) if (s.clues and (1 shl i) != 0) append(" " + WindowStory.clue(s, i))
            if (page.ending != null) append(" В конце встречи — " + page.text)
        }
    }
}

class WindowActivity : Activity() {
    private val book by lazy { WindowBook(this) }
    private val art by lazy { Gallery(this) }
    private val regular by lazy { Typeface.createFromAsset(assets, "sudo/art/FiraSans-Regular.ttf") }
    private val bold by lazy { Typeface.createFromAsset(assets, "sudo/art/FiraSans-Bold.ttf") }
    private lateinit var state: WindowState
    private lateinit var root: LinearLayout
    private var sheet = ""
    private val config get() = resources.configuration
    private fun dp(i: Int) = (i * resources.displayMetrics.density).roundToInt()
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun LinearLayout.put(v: View, w: Int = FULL, h: Int = AUTO, weight: Float = 0f) {
        addView(v, LinearLayout.LayoutParams(w, h, weight))
    }
    private fun LinearLayout.space(n: Int = 8) = put(Space(this@WindowActivity), dp(n), dp(n))
    private fun line(value: String, size: Int, ink: Int = white, strong: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(ink)
            typeface = if (strong) bold else regular
            includeFontPadding = false
            setLineSpacing(dp(2).toFloat(), 1f)
        }

    private fun button(value: String, ink: Int = white, fill: Int = PANEL, click: () -> Unit) =
        line(value, 16, ink, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(7), dp(10), dp(7), dp(10))
            minHeight = dp(48)
            isFocusable = true
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(fill)
            }
            setOnClickListener { click() }
        }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        window.statusBarColor = NIGHT
        window.navigationBarColor = NIGHT
        root = column().apply { setBackgroundColor(NIGHT); fitsSystemWindows = true }
        setContentView(root)
        state = book.resume(if (saved == null) intent.getStringExtra("id") else saved.getString("id"))
        sheet = saved?.getString("sheet").orEmpty()
        show(state, sheet)
    }
    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        render()
    }
    override fun onSaveInstanceState(out: Bundle) {
        out.putString("id", state.id)
        out.putString("sheet", sheet)
        super.onSaveInstanceState(out)
    }
    override fun onBackPressed() {
        if (sheet.isNotEmpty()) show(state) else finish()
    }
    private fun show(next: WindowState, overlay: String = "") {
        state = next
        sheet = overlay
        book.remember(next)
        render()
    }

    private fun render() {
        root.removeAllViews()
        if (sheet == "stories") {
            stories()
            return
        }
        val count = state.clues.countOneBits()
        val bar = row().apply { setPadding(dp(6), dp(4), dp(6), dp(4)) }
        bar.put(button("Назад", muted, NIGHT) { onBackPressed() }, 0, AUTO, .8f)
        bar.put(button("Истории", white, NIGHT) { show(state, "stories") }, 0, AUTO, 1f)
        bar.put(button("Улики $count/3", GOLD) { show(state, "notes") }, 0, AUTO, 1.15f)
        root.put(bar)

        val wide = config.screenWidthDp >= 550 && config.screenWidthDp > config.screenHeightDp
        val body = if (wide) row() else column()
        val scene = WindowScene(this, art, state) { i ->
            show(WindowStory.inspect(state, i), i.toString())
        }
        val text = column().apply { setPadding(dp(17), dp(10), dp(17), dp(16)) }
        if (sheet.isEmpty()) dialogue(text) else clues(text)
        val scroll = object : ScrollView(this) {
            override fun onMeasure(w: Int, h: Int) {
                if (wide) return super.onMeasure(w, h)
                val available = MeasureSpec.getSize(h)
                val limit = min(available * .63f, available - dp(132).toFloat())
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(max(available / 2, limit.toInt()), MeasureSpec.AT_MOST))
            }
        }.apply {
            isVerticalFadingEdgeEnabled = true
            setFadingEdgeLength(dp(9))
            addView(text, FULL, AUTO)
        }
        if (wide) {
            body.put(scene, 0, FULL, .55f)
            body.put(scroll, 0, FULL, .45f)
        } else {
            body.put(scene, FULL, 0, 1f)
            body.put(scroll)
        }
        root.put(body, FULL, 0, 1f)
    }

    private fun dialogue(box: LinearLayout) = with(box) {
        val beat = WindowStory.page(state)
        val accent = hue(routes.firstOrNull { it.name == beat.speaker }?.id ?: "os")
        val tag = row()
        tag.put(line(beat.speaker, 21, accent, true), AUTO)
        tag.space(12)
        tag.put(line(beat.ending ?: WindowStory.title(state.id), 14,
            if (beat.ending == null) muted else GOLD).apply { gravity = Gravity.END }, 0, AUTO, 1f)
        put(tag)
        space()
        put(line(beat.text, 17))
        space(6)
        if (beat.ending != null) {
            space()
            put(line("Открыто концовок  ·  " + book.total + " из 15", 14, GOLD, true))
            space(12)
            val next = if (book.unlocked && book.endings("all").isEmpty()) "all"
                else book.ids.firstOrNull { it !in book.completed }
            if (next != null) {
                put(button("Дальше · " + WindowStory.title(next), NIGHT, GOLD) { show(book.resume(next)) })
            } else put(button("Все концовки", NIGHT, GOLD) { show(state, "stories") })
            space()
            put(button("Пройти ещё раз") { show(WindowState(state.id)) })
        } else {
            beat.choices.forEachIndexed { index, reply ->
                space(7)
                val secret = state.clues == 7 && index > 0 && index == beat.choices.lastIndex
                put(button(reply, if (secret) GOLD else white, if (secret) 0xff3d3027.toInt() else PANEL) {
                    show(WindowStory.choose(state, index))
                })
            }
            if (state.node == "start" && state.clues == 0) {
                space(11)
                put(line("Коснись трёх огоньков, чтобы найти улики.", 14, muted))
            }
        }
    }

    private fun clues(box: LinearLayout) = with(box) {
        val spot = sheet.toIntOrNull()
        val labels = state.spots()
        for (i in labels.indices) if (spot == null || i == spot) {
            val seen = (state.clues and (1 shl i)) != 0
            put(line(labels[i], 19, if (seen) GOLD else muted, true))
            space(5)
            put(line(if (seen) WindowStory.clue(state, i) else "Осмотри это место на рисунке.", 16))
            space(13)
        }
        if (WindowStory.page(state).ending == null && state.node != "secret") {
            put(line(if (state.clues == 7) "Скрытый ответ открыт." else "Три улики откроют скрытый ответ.", 14, mint))
            space(12)
        }
        put(button("Закрыть", NIGHT, GOLD) { show(state) })
    }

    private fun stories() {
        val list = column().apply { setPadding(dp(18), dp(12), dp(18), dp(24)) }
        val head = row()
        head.put(line("У окна", 28, white, true), 0, AUTO, 1f)
        head.put(button("Закрыть", muted) { show(state) }, AUTO)
        list.put(head)
        list.space()
        list.put(line("Концовки  " + book.total + "/15    ·    Улики героинь  " + book.found + "/12", 15, muted))
        for (id in book.ids + "all") {
            list.space(16)
            val s = book.read(id)
            val locked = id == "all" && !book.unlocked
            val sub = if (locked) "Заверши две разные истории или найди шесть улик."
                else if (s == null) "Начать"
                else if (WindowStory.page(s).ending != null) "Пройдено" else "Продолжить"
            val strip = row()
            val name = if (id == "all") "Все вместе" else WindowState(id).actor().name
            strip.put(button(name, if (locked) muted else NIGHT, if (locked) PANEL else hue(id)) {
                if (!locked) show(book.resume(id))
            }.apply { isEnabled = !locked }, dp(113))
            strip.space(13)
            val caption = column()
            caption.put(line(WindowStory.title(id), 18, white, true))
            caption.put(line(sub, 14, muted))
            strip.put(caption, 0, AUTO, 1f)
            list.put(strip)
            val seen = book.endings(id)
            if (seen.isNotEmpty()) {
                list.space(6)
                list.put(line(seen.sorted().joinToString("  ·  "), 14, GOLD))
            }
        }
        list.space(22)
        list.put(line("В каждой истории три концовки. Переключайся между историями в любой момент. Прогресс сохранится.", 15, muted))
        root.put(ScrollView(this).apply { addView(list, FULL, AUTO) }, FULL, FULL)
    }
}
