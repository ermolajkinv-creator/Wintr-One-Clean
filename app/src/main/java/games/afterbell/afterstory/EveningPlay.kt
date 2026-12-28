package games.afterbell.afterstory

import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import games.afterbell.sudo.Gallery
import games.afterbell.sudo.hue
import games.afterbell.sudo.mint
import games.afterbell.sudo.white
import games.afterbell.sudo.muted
import kotlin.math.roundToInt

internal class EveningPlay(
    private val context: Context,
    private val room: String,
    private val onClose: () -> Unit,
    private val onAsk: (String) -> Unit
) {
    companion object {
        private fun store(context: Context) = context.getSharedPreferences("sudo_evenings", Context.MODE_PRIVATE)
        private fun wins(context: Context) = Evening.rooms.filter { store(context).getBoolean("won.$it", false) }.toSet()

        fun memory(context: Context, room: String): String {
            if (!store(context).getBoolean("won.$room", false)) return ""
            val game = Evening.get(room)
            return "\nНайденная улика — «${game.prize}». Уважай отказ. WORLD подделывает согласие. Это воспоминание друга от его лица. " + game.story.replace("\n\n", " ")
        }

        fun progress(context: Context, room: String): String {
            val prefs = store(context)
            if (prefs.getBoolean("won.$room", false)) return "Пройдено"
            if (room == "all") {
                val won = wins(context)
                return if (Evening.unlocked(won)) "Открыто" else "${won.size}/4"
            }
            val game = Evening.get(room)
            val level = game.restore(prefs.getString(room, null)).stage
            return if (level > 0) "$level/${game.size}" else ""
        }
    }

    private val prefs = store(context)
    private val game = Evening.get(room)
    private var state = game.restore(prefs.getString(room, null))
    private val regular = Typeface.createFromAsset(context.assets, "sudo/art/FiraSans-Regular.ttf")
    private val bold = Typeface.createFromAsset(context.assets, "sudo/art/FiraSans-Bold.ttf")
    private val accent = if (room == "all") 0xffdbbdff.toInt() else hue(room)
    private val night = 0xff080f1c.toInt()
    private val panel = 0xff1a2c46.toInt()
    private val name = when (room) {
        "mio" -> "Мио"
        "aki" -> "Аки"
        "rin" -> "Рин"
        "yuna" -> "Юна"
        else -> "Все вместе"
    }
    private val art = Gallery(context)
    private val picture = object : View(context) {
        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w == 0f || h == 0f) return
            art.paint(canvas, if (room == "yuna") "window" else "window_$room", RectF(0f, 0f, w, h))
            if (room == "all") Evening.rooms.forEachIndexed { index, id ->
                art.actor(canvas, id, w * (index + .5f) / 4f, 0f, h * 1.8f)
            } else art.actor(canvas, room, w * .68f, 0f, h * 2.45f)
            val paint = Paint().apply {
                shader = LinearGradient(0f, h * .65f, 0f, h, Color.TRANSPARENT, night, Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, w, h, paint)
        }
    }
    private fun dp(value: Int) = (value * context.resources.displayMetrics.density).roundToInt()
    private fun stack() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val body = stack()
    private val scroll = ScrollView(context).apply {
        isFillViewport = true
        addView(body, -1, -2)
    }
    private fun label(value: String, size: Int = 16, ink: Int = white, strong: Boolean = false) =
        TextView(context).apply {
            text = value
            textSize = size.toFloat()
            typeface = if (strong) bold else regular
            setTextColor(ink)
            includeFontPadding = false
            setPadding(dp(6), dp(5), dp(6), dp(5))
        }

    private fun button(value: String, fill: Int = panel, desc: String = value, press: () -> Unit) =
        label(value, 16, if (fill == panel) white else night, true).apply {
            contentDescription = desc
            minHeight = dp(50)
            gravity = Gravity.CENTER
            isFocusable = true
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(fill)
            }
            setOnClickListener { press() }
        }

    private fun row(vararg cells: View) = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        for (cell in cells) addView(cell, LinearLayout.LayoutParams(0, -2, 1f).apply {
            setMargins(dp(3), dp(3), dp(3), dp(3))
        })
    }

    fun view(): View {
        render()
        return stack().apply {
            setBackgroundColor(night)
            val compact = context.resources.configuration.screenWidthDp <= 600
            val inset = if (compact) dp(10) else dp((context.resources.configuration.screenWidthDp - 580) / 2)
            setPadding(inset, dp(4), inset, dp(8))
            addView(row(button("Назад", press = onClose), label("Занятия", 17, white, true).apply {
                gravity = Gravity.CENTER
            }, label(name, 16, accent, true).apply { gravity = Gravity.CENTER }))
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        }
    }

    private fun update(next: EveningState) {
        val top = next.stage != state.stage
        state = next
        val edit = prefs.edit().putString(room, next.pack())
        if (next.stage == game.size) edit.putBoolean("won.$room", true)
        edit.apply()
        render()
        if (top) scroll.scrollTo(0, 0)
    }

    private fun press(key: Int) = update(game.play(state, key))

    private fun render() = with(body) {
        removeAllViews()
        addView(picture, -1, dp(if (context.resources.configuration.screenHeightDp < 540) 80 else 136))
        addView(label(game.title, 24, accent, true))
        if (room == "all" && !Evening.unlocked(wins(context))) {
            addView(label("Нужно четыре сувенира", 19, white, true))
            addView(label("Конверт шуршит, хотя на столе больше ничего нет. Собери по одной улике в занятиях с каждой из девочек.", 16, muted))
            val won = wins(context)
            for (id in Evening.rooms) {
                val title = Evening.get(id)
                addView(label(if (id in won) "✓  " + title.prize else "○  " + title.title, 17, hue(id)))
            }
            return@with
        }
        if (state.stage == game.size) {
            addView(label("Улика  ·  " + game.prize, 17, mint, true))
            addView(label(game.story, 18))
            addView(row(button("Обсудить с ИИ", accent) { onAsk(game.question) }))
            addView(row(button("Сыграть ещё") { update(EveningState()) }))
            return@with
        }
        val step = game.round(state)
        val solved = game.solved(state)
        val failed = game.mismatch(state)
        addView(label("Этап ${state.stage + 1} из ${game.size}", 14, muted, true))
        if (solved) {
            addView(label(step.result, 18))
            addView(row(button("Дальше", accent) { update(game.advance(state)) }))
            return@with
        }
        addView(label(step.line, 17))
        addView(label(game.rule, 15, muted))
        when (room) {
            "aki" -> radio(step, failed)
            "rin" -> lights()
            else -> cards(step)
        }
        if (failed) addView(label(when (room) {
            "mio" -> "Не совпали. Выбери следующую карточку."
            "aki" -> "Это чужой сигнал. Сверься ещё раз."
            else -> "Порядок нарушен. Начни этап заново."
        }, 15, hue("aki"), true))
        if (state.hint) addView(label(step.hint, 16, mint))
        addView(row(
            button(if (state.hint) "Скрыть" else "Подсказка") { update(state.copy(hint = !state.hint)) },
            button("Заново") { update(EveningState(state.stage, hint = state.hint)) }
        ))
        if (prefs.getBoolean("won.$room", false)) addView(row(button("К улике") { update(EveningState(game.size)) }))
    }

    private fun radio(step: EveningRound, failed: Boolean) = with(body) {
        val reveal = state.moves.isEmpty() || failed
        val text = if (reveal) step.order else state.moves.drop(1).padEnd(step.order.length, '_')
        addView(label(text.map { when (it) {
            '1' -> "•"
            '2' -> "—"
            else -> "·"
        } }.joinToString("   "), 25, accent, true).apply {
            gravity = Gravity.CENTER
            contentDescription = text.map { when (it) {
                '1' -> "точка"
                '2' -> "тире"
                else -> "пауза"
            } }.joinToString(", ")
        })
        if (reveal) addView(row(button("Запомнил", accent) { press(0) }))
        else addView(row(button("Точка") { press(1) }, button("Тире") { press(2) }))
    }

    private fun lights() {
        for (keys in (1..9).chunked(3)) body.addView(row(*keys.map { i ->
            val lit = game.lit(state, i)
            button(if (lit) "✦" else "○", if (lit) accent else panel, "Окно $i") { press(i) }
                .apply { textSize = 23f; isSelected = lit }
        }.toTypedArray()))
    }

    private fun cards(step: EveningRound) {
        val pairs = room == "mio"
        val noun = if (pairs) "Карточка" else if (room == "all") "Билет" else "Кадр"
        val cols = when {
            pairs && step.labels.size == 6 -> 3
            pairs && step.labels.size == 8 && context.resources.configuration.screenWidthDp >= 360 -> 4
            else -> 2
        }
        for (keys in (1..step.labels.size).chunked(cols)) body.addView(row(*keys.map { i ->
            val order = state.moves.indexOf(i.toString())
            val word = step.labels[i - 1]
            val text = when {
                pairs && order < 0 -> "№ $i"
                pairs || order < 0 -> word
                else -> "${order + 1}  ·  $word"
            }
            button(text, if (order < 0) panel else accent, "$noun $i") { press(i) }.apply {
                isSelected = order >= 0
            }
        }.toTypedArray()))
    }
}
