@file:Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
package games.afterbell.afterstory

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputFilter
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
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

internal enum class CallEnd(val screen: String, val reply: String, val title: String, val room: String, val text: String) {
    HOLD("call.hold", "Попросить остаться", "На удержании", "server",
        "— Ещё минутку, ладно?\n\nОн соглашается. Из кухни снова зовут ужинать. С каждым разом мамин голос становится старше. Потом из кухни зовут уже моим голосом.\n\nНа экране всё ещё идёт первая минута."),
    SILENT("call.silent", "Промолчать", "Гудки", "station",
        "Я уже открыл рот, чтобы сказать «останься».\n\n— Ну, я пошёл. Пока!\n\nСлышно, как он спрыгнул с кровати. Звякнула ложка. Впервые за пять лет на моих часах меняется минута.\n\nВ журнале звонков осталась одна исходящая попытка. Завтрашним числом."),
    OTHER("call.other", "Снять вторую трубку", "Абонент 0001", "hall",
        "За стеной школьный коридор. На подоконнике второй телефон. В нём я слышу, как мальчик шепчет кому-то рядом.\n\n— Я ведь только хотел, чтобы меня дождались к ужину. Зачем ты дописал «всегда»?\n\nНа стекле проступает мой взрослый почерк. Я помню, как стирал ластиком его последнее слово.")
}

/** Keep the current run and the lifetime discoveries separate. Replaying never relocks the group. */
internal class WindowBook(private val context: Context) {
    private val book = context.getSharedPreferences("sudo_window", Context.MODE_PRIVATE)
    val ids = listOf("yuna", "mio", "aki", "rin")
    fun read(id: String) = WindowStory.restore(book.getString(id, null))?.takeIf { it.id == id }
    fun endings(id: String) = book.getStringSet("seen.$id", emptySet()).orEmpty()
    val completed get() = ids.filter { endings(it).isNotEmpty() }.toSet()
    val found get() = ids.sumOf { (book.getInt("clues.$it", 0) and 7).countOneBits() }
    val unlocked get() = WindowStory.unlocked(completed, found) ||
        ids.all { EveningPlay.memory(context, it).isNotBlank() }
    val total get() = (ids + "all").sumOf { endings(it).size }

    // Resolve the original from the lifetime ending names, even after a chapter restart.
    val recordings get() = (ids + "all").mapNotNull { id ->
        WindowStory.overwritten(id)?.takeIf { WindowStory.page(it).ending in endings(id) }
    }
    fun markHeard(end: CallEnd) = book.edit().putBoolean(end.screen, true).apply()
    fun heard(end: CallEnd) = book.getBoolean(end.screen, false)

    fun resume(requested: String? = null): WindowState {
        val id = (requested ?: book.getString("last", null))
            ?.takeIf { it in ids || (it == "all" && unlocked) } ?: "yuna"
        return read(id) ?: WindowState(id)
    }

    fun lastChoice(id: String) = book.getString("choice.$id", null)
    fun choose(id: String, reply: String?) {
        book.edit().putString("choice.$id", reply).apply()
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
    private var aiMode = false
    private var edit: EditText? = null
    private var live: TextView? = null
    private var incoming: TextView? = null
    private fun updateLetters() {
        val strip = incoming ?: return
        talk.mail.banner(strip, false) { sender ->
            if (!talk.busy) {
                stash()
                hideKeys()
                startActivity(android.content.Intent(this, AfterStoryActivity::class.java)
                    .putExtra("sender", sender.id).putExtra("fromWindow", true))
            }
        }
    }
    private val talk by lazy { WindowTalk(this, { render() }, { part -> live?.text = part }) }
    private val chooser by lazy { StoryModels(this, talk.local) { show(state) } }
    private val actor get() = if (state.id == "all") talk.groupActor() else state.actor()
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
        sheet = saved?.getString("sheet") ?: if (intent.getBooleanExtra("evening", false)) "album" else ""
        aiMode = saved?.getBoolean("ai") ?: intent.getBooleanExtra("ai", false)
        show(state, sheet)
    }
    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        stash()
        render()
    }
    override fun onSaveInstanceState(out: Bundle) {
        stash()
        out.putString("id", state.id)
        out.putString("sheet", sheet)
        out.putBoolean("ai", aiMode)
        super.onSaveInstanceState(out)
    }
    override fun onPause() {
        talk.mail.pause()
        stash()
        super.onPause()
    }
    override fun onResume() {
        super.onResume()
        talk.mail.resume({ actor.id }, ::updateLetters)
        updateLetters()
        if ((aiMode && sheet.isEmpty() && !talk.busy) || sheet == "models") render()
    }
    override fun onDestroy() {
        chooser.destroy()
        talk.close()
        super.onDestroy()
    }
    override fun onBackPressed() {
        when {
            sheet == "album" && intent.getBooleanExtra("evening", false) -> finish()
            sheet == "archive" -> show(state, "stories")
            sheet == "call" || sheet.startsWith("call.") -> show(state, "archive")
            sheet == "collection" -> show(state, "album")
            sheet.isNotEmpty() -> show(state)
            aiMode -> show(state, ai = false)
            else -> finish()
        }
    }

    private fun stash() {
        edit?.let { talk.remember(state.id, actor, it.text.toString()) }
    }
    private fun hideKeys() {
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(root.windowToken, 0)
    }
    private fun show(next: WindowState, overlay: String = "", ai: Boolean = aiMode, speaker: Route? = null,
                     prompt: String? = null) {
        stash()
        hideKeys()
        if (sheet == "models") chooser.close()
        talk.cancel()
        state = next
        sheet = overlay
        aiMode = ai
        if (speaker != null) talk.select(speaker)
        if (prompt != null) talk.remember(next.id, actor, prompt)
        book.remember(next)
        render()
    }

    private fun render() {
        edit = null
        live = null
        incoming = null
        root.removeAllViews()
        if (sheet == "album") return album()
        if (sheet == "models") {
            root.put(chooser.view(), FULL, FULL)
            return
        }
        if (sheet == "evening" || sheet == "collection") {
            val game = EveningPlay(this, state.id, { onBackPressed() }) { question ->
                show(state, ai = true, prompt = question)
            }
            root.put(game.view(), FULL, FULL)
            return
        }
        if (sheet == "stories") return stories()
        if (sheet == "archive") return archive()
        if (sheet == "call" || sheet.startsWith("call.")) {
            if (book.recordings.isEmpty()) return archive()
            return phone()
        }
        if (sheet == "log") return history()
        val count = state.clues.countOneBits()
        val bar = row().apply { setPadding(dp(6), dp(4), dp(6), dp(4)) }
        fun tab(value: String, weight: Float, color: Int, fill: Int = NIGHT, run: () -> Unit) {
            bar.put(button(value, color, fill, run).apply {
                setPadding(dp(2), dp(4), dp(2), dp(4))
                if (config.screenWidthDp < 390) textSize = 14f
            }, 0, AUTO, weight)
        }
        tab("Назад", .8f, muted) { onBackPressed() }
        tab("Истории", 1f, white) { show(state, "stories") }
        tab(if (aiMode) "Сюжет" else "ИИ", .84f, mint, 0xff123039.toInt()) { show(state, ai = !aiMode) }
        bar.space(5)
        tab("Улики $count/3", 1.18f, GOLD, PANEL) { show(state, "notes") }
        val lighting = RoomLight.read(this)
        bar.space(4)
        bar.put(button(lighting.title, if (lighting == RoomLight.LAMP) NIGHT else GOLD,
            if (lighting == RoomLight.LAMP) GOLD else PANEL) {
            stash()
            lighting.advance(this)
            render()
        }.apply {
            contentDescription = "Свет · " + lighting.title
            textSize = if (config.screenWidthDp < 390) 12f else 14f
            setPadding(dp(4), dp(4), dp(4), dp(4))
            minWidth = dp(50)
            isEnabled = !talk.busy
        }, AUTO)
        root.put(bar)

        val wide = config.screenWidthDp >= 550 && config.screenWidthDp > config.screenHeightDp
        val body = if (wide) row() else column()
        val speaking = aiMode && sheet.isEmpty()
        val lead = when {
            aiMode -> actor
            state.id == "all" -> routes.find { it.name == WindowStory.page(state).speaker } ?: state.actor()
            else -> state.actor()
        }
        val echo = if (speaking) talk.echo(state, lead) else null
        val scene = WindowScene(this, art, state, lead,
            echo?.let { if (it.strength == 0) -1 else it.strength } ?: 0) { i ->
            show(WindowStory.inspect(state, i), i.toString())
        }
        val text = column().apply { setPadding(dp(16), dp(7), dp(16), dp(if (speaking) 8 else 16)) }
        if (sheet.isEmpty() && !talk.busy) {
            incoming = button("", mint) {}.apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                textSize = 14f
                minHeight = dp(42)
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(6), dp(12), dp(6))
                text.put(this)
            }
            updateLetters()
        }
        val scroll = object : ScrollView(this) {
            override fun onMeasure(w: Int, h: Int) {
                if (wide) return super.onMeasure(w, h)
                val available = MeasureSpec.getSize(h)
                val limit = min(available * .63f, available - dp(132).toFloat())
                val cap = if (speaking) min(dp(295), available * 62 / 100)
                    else max(available / 2, limit.toInt())
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST))
            }
        }.apply {
            isVerticalFadingEdgeEnabled = true
            setFadingEdgeLength(dp(9))
            addView(text, FULL, AUTO)
        }
        val panel = if (wide) column() else root
        when {
            speaking -> conversation(text, echo)
            sheet.isEmpty() -> dialogue(text)
            sheet == "original" -> with(text) {
                put(line("WORLD   /   ПОДМЕНА", 15, 0xffff8890.toInt(), true))
                space(8)
                put(line("Я люблю тебя.", 18, muted).apply {
                    paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                })
                space(12)
                put(line(state.originalTake.orEmpty(), 18, white))
                space(14)
                put(button("Закрыть", NIGHT, GOLD) { show(state) })
            }
            else -> clues(text)
        }
        if (wide) {
            body.put(scene, 0, FULL, .55f)
            body.put(panel, 0, FULL, .45f)
            panel.put(scroll, FULL, 0, 1f)
        } else {
            body.put(scene, FULL, 0, 1f)
            body.put(scroll)
        }
        root.put(body, FULL, 0, 1f)
        if (speaking) compose(panel, echo)
    }

    private fun conversation(box: LinearLayout, echo: Echo?) = with(box) {
        val who = actor
        val accent = hue(who.id)
        val beat = WindowStory.page(state)
        val last = talk.current(state.id).lastOrNull()?.takeIf { it.node == state.node && it.actor == who }
        val title = row()
        title.put(line(who.name, 21, accent, true), AUTO)
        title.space(10)
        title.put(button(talk.local.label + "  ▾", mint, NIGHT) { show(state, "models") }.apply {
            textSize = 14f
            contentDescription = "Выбор ИИ"
            isEnabled = !talk.busy
        }, 0, AUTO, 1f)
        if (!talk.busy) title.put(button("Диалог", muted, NIGHT) { show(state, "log") }.apply {
            textSize = 14f
        }, AUTO)
        put(title)
        val response = when {
            talk.busy -> talk.partial.ifEmpty { "Думает…" }
            last != null -> last.exchange.answer
            beat.speaker == who.name -> beat.text
            else -> beat.speaker + "  ·  " + beat.text
        }
        if (talk.busy || last != null) {
            val question = if (talk.busy) talk.draft(state.id, who) else last!!.exchange.player
            put(line("Ты  ·  $question", 14, muted))
            space(5)
        }
        val answer = line(response, 17)
        put(answer)
        if (talk.busy) live = answer
        else if (echo != null && echo.action.isNotEmpty()) {
            space(5)
            put(line(echo.action, 14, if (echo.strength >= 2) 0xffffb3ac.toInt() else muted))
        }
        if (talk.error.isNotEmpty()) {
            space()
            put(line(talk.error, 14, GOLD))
        }
    }

    private fun compose(panel: LinearLayout, echo: Echo?) {
        val who = actor
        val ink = hue(who.id)
        // The soft keyboard can leave only one row of space in landscape.
        // Keep the text field reachable without rebuilding it or losing focus.
        val controls = object : LinearLayout(this) {
            init {
                orientation = VERTICAL
                setPadding(dp(12), 0, dp(12), dp(9))
            }
            override fun onMeasure(w: Int, h: Int) {
                val room = MeasureSpec.getSize(h)
                val short = MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED &&
                    room < dp(if (state.id == "all") 248 else 197)
                for (i in 0 until childCount - 1) {
                    getChildAt(i).visibility = if (short) GONE else VISIBLE
                }
                super.onMeasure(w, h)
            }
        }
        panel.put(controls)
        if (talk.busy) {
            controls.put(button("Остановить", ink) { talk.cancel(); render() })
            return
        }
        if (state.id == "all") {
            val speakers = row()
            routes.forEachIndexed { index, person ->
                if (index > 0) speakers.space(4)
                val selected = who == person
                val color = hue(person.id)
                speakers.put(button(person.name, if (selected) NIGHT else color, if (selected) color else PANEL) {
                    if (!selected) show(state, speaker = person)
                }.apply {
                    isSelected = selected
                    contentDescription = "Говорить с " + person.name
                }, 0, AUTO, 1f)
            }
            controls.put(speakers)
            controls.space(6)
        }
        if (!talk.ready() || talk.error.isNotEmpty()) {
            val tools = row()
            tools.put(button("AICore", mint) { show(state, "models") }, 0, AUTO, .8f)
            tools.space(7)
            tools.put(button("Выбрать модель", white) {
                if (talk.local.nano) show(state, "models")
                else { stash(); hideKeys(); talk.selectModel() }
            }, 0, AUTO, 1.4f)
            controls.put(tools)
        } else {
            val suggestions = row()
            val n = talk.current(state.id).count { it.actor == who && it.node == state.node }
            val prompts = if (echo?.strength == 0 && WindowStory.page(state).ending == null)
                mutableListOf("Продолжим", "Давай поговорим о другом")
            else WindowDialogue.suggestions(state, who, n).toMutableList()
            if (EveningPlay.memory(this, state.id).isNotBlank()) {
                prompts.add(1, Evening.get(state.id).question)
            }
            for (question in prompts) {
                suggestions.put(button(question, ink) {
                    edit?.apply { setText(question); setSelection(length()) }
                }.apply {
                    setPadding(dp(13), dp(7), dp(13), dp(7))
                    textSize = 14f
                }, AUTO)
                suggestions.space(7)
            }
            controls.put(HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                isHorizontalFadingEdgeEnabled = true
                setFadingEdgeLength(dp(14))
                addView(suggestions, AUTO, AUTO)
            })
        }
        controls.space(7)
        val bar = row()
        fun submit() {
            val message = edit?.text?.toString()?.trim().orEmpty()
            if (message.isEmpty()) return
            hideKeys()
            talk.send(state, who, message, book.lastChoice(state.id))
        }
        edit = EditText(this).apply {
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            filters = arrayOf(InputFilter.LengthFilter(420))
            setText(talk.draft(state.id, who))
            setSelection(length())
            hint = "Твоя реплика"
            setTextColor(white)
            setHintTextColor(muted)
            textSize = 16f
            typeface = regular
            setPadding(dp(14), dp(8), dp(12), dp(8))
            minHeight = dp(50)
            background = GradientDrawable().apply {
                setColor(0xff0f1b30.toInt())
                setStroke(dp(1), 0xff30445f.toInt())
                cornerRadius = dp(14).toFloat()
            }
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_SEND) { submit(); true } else false
            }
        }
        bar.put(edit!!, 0, AUTO, 1f)
        bar.space()
        bar.put(button("↑", NIGHT, ink, ::submit).apply {
            contentDescription = "Отправить"
            textSize = 22f
        }, dp(52), dp(50))
        controls.put(bar)
    }

    private fun history() {
        val turns = talk.log(state.id)
        val title = row().apply { setPadding(dp(16), dp(8), dp(12), dp(8)) }
        title.put(line("Диалог", 24, hue(actor.id), true), 0, AUTO, 1f)
        title.put(button("Закрыть", white) { show(state) }, AUTO)
        root.put(title)
        val list = column().apply { setPadding(dp(18), dp(12), dp(18), dp(16)) }
        if (turns.isEmpty()) list.put(line("Здесь сохранятся последние 48 ответов и твои реплики.", 16, muted))
        var previousRun = turns.firstOrNull()?.run
        for (turn in turns) {
            if (previousRun != turn.run) {
                list.put(line("Новая встреча", 15, GOLD, true))
                list.space(12)
                previousRun = turn.run
            }
            list.put(line("Ты", 15, muted, true))
            list.space(4)
            list.put(line(turn.exchange.player, 16))
            list.space()
            list.put(line(turn.actor.name, 16, hue(turn.actor.id), true))
            list.space(4)
            list.put(line(turn.exchange.answer, 17))
            list.space(22)
        }
        if (turns.isNotEmpty()) list.put(button("Очистить диалог", GOLD) {
            android.app.AlertDialog.Builder(this).setTitle("Очистить диалог?")
                .setMessage("Удалятся реплики и черновики только этой встречи. Сюжет и улики сохранятся.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Очистить") { _, _ -> talk.clear(state.id); show(state) }
                .show()
        })
        val scroll = ScrollView(this).apply { addView(list, FULL, AUTO) }
        root.put(scroll, FULL, 0, 1f)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun dialogue(box: LinearLayout) = with(box) {
        val beat = WindowStory.page(state)
        val accent = hue(routes.firstOrNull { it.name == beat.speaker }?.id ?: "os")
        val tag = row()
        tag.put(line(beat.speaker, 21, accent, true), AUTO)
        tag.space(12)
        tag.put(line(beat.ending ?: WindowStory.title(state.id), 14,
            if (beat.ending == null) muted else GOLD).apply { gravity = Gravity.END }, 0, AUTO, 1f)
        tag.space(7)
        tag.put(button("Занятия", mint) { show(state, "evening") }.apply {
            textSize = 14f
            setPadding(dp(9), dp(6), dp(9), dp(6))
        }, AUTO)
        put(tag)
        space()
        put(line(beat.text, 17))
        space(6)
        if (beat.ending != null) {
            space()
            put(line("Открыто концовок  ·  " + book.total + " из 15", 14, GOLD, true))
            space(12)
            if (state.originalTake != null) {
                put(button("Прочитать исходный ответ", 0xffffacaf.toInt(), 0xff401e2c.toInt()) {
                    show(state, "original")
                })
                space()
            }
            val next = if (book.unlocked && book.endings("all").isEmpty()) "all"
                else book.ids.firstOrNull { it !in book.completed }
            if (next != null) {
                put(button("Дальше · " + WindowStory.title(next), NIGHT, GOLD) { show(book.resume(next)) })
            } else put(button("Все концовки", NIGHT, GOLD) { show(state, "stories") })
            space()
            put(button("Пройти ещё раз") {
                book.choose(state.id, null)
                talk.newRun(state.id)
                show(WindowState(state.id))
            })
        } else {
            beat.choices.forEachIndexed { index, reply ->
                space(7)
                val secret = state.clues == 7 && index > 0 && index == beat.choices.lastIndex
                put(button(reply, if (secret) GOLD else white, if (secret) 0xff3d3027.toInt() else PANEL) {
                    if (state.id != "all") talk.mail.spoke(state.id)
                    book.choose(state.id, reply)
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
        if (spot != null) {
            put(button("Спросить об этом", NIGHT, mint) {
                show(state, ai = true, prompt = WindowDialogue.askAbout(state, spot))
            })
            space(7)
        }
        put(button("Закрыть", NIGHT, GOLD) { show(state) })
    }

    private fun album() {
        val list = column().apply { setPadding(dp(16), dp(12), dp(16), dp(24)) }
        val head = row()
        head.put(line("Занятия", 26, white, true), 0, AUTO, 1f)
        head.put(button("Закрыть", muted) { onBackPressed() }, AUTO)
        list.put(head)
        val count = book.ids.count { EveningPlay.memory(this, it).isNotBlank() }
        list.space(10)
        list.put(line("Воспоминания  $count/4", 17, GOLD, true))
        list.space(6)
        list.put(line(when {
            EveningPlay.memory(this, "all").isNotBlank() -> "Нас в кадре пятеро. Кто тогда держал камеру? Коснись сувенира, чтобы вспомнить."
            count == 4 -> "В зале остался последний конверт. Вскроем вместе?"
            else -> "Сыграй с каждой героиней, чтобы открыть пятый конверт. Игры работают без ИИ."
        }, 15, muted))
        for (id in book.ids + "all") {
            list.space(14)
            val item = Evening.get(id)
            val name = if (id == "all") "Все вместе" else WindowState(id).actor().name
            val progress = EveningPlay.progress(this, id)
            val locked = id == "all" && count < 4
            val card = FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    setColor(PANEL)
                    cornerRadius = dp(18).toFloat()
                }
                clipToOutline = true
            }
            card.addView(object : View(this) {
                override fun onDraw(canvas: Canvas) {
                    val w = width.toFloat()
                    val h = height.toFloat()
                    if (w < 2 || h < 2) return
                    val room = if (id == "yuna") "window" else "window_" + id
                    art.paint(canvas, room, RectF(0f, 0f, w, h))
                    if (id != "all") {
                        val scale = min(h * 2.5f, w * .81f)
                        art.actor(canvas, id, w * .835f - if (id == "aki") scale * .075f else 0f, 0f, scale)
                    }
                    val shade = Paint().apply {
                        shader = LinearGradient(0f, 0f, w, 0f,
                            intArrayOf(PANEL, 0xf017253d.toInt(), 0x1017253d),
                            floatArrayOf(0f, .50f, .85f), Shader.TileMode.CLAMP)
                    }
                    canvas.drawRect(0f, 0f, w, h, shade)
                    if (locked) canvas.drawColor(0x70080f1c)
                }
            }, FULL, FULL)
            val labels = column().apply {
                setPadding(dp(15), dp(14), dp(min(160, config.screenWidthDp / 3)), dp(14))
            }
            card.addView(labels, FULL, AUTO)
            val top = row()
            top.put(line(name, 16, if (locked) muted else hue(id), true), 0, AUTO, 1f)
            top.put(line(progress.ifBlank { "Начать" }, 14, muted), AUTO)
            labels.put(top)
            labels.space(5)
            labels.put(line(item.title, 20, if (locked) muted else white, true))
            val won = EveningPlay.memory(this, id).isNotBlank()
            if (won) {
                labels.space(6)
                labels.put(line(item.prize, 15, GOLD))
            }
            card.isFocusable = !locked
            card.contentDescription = item.title
            if (android.os.Build.VERSION.SDK_INT >= 30) card.stateDescription =
                if (locked) "Нужно четыре сувенира" else "$name · $progress"
            card.setOnClickListener { if (!locked) show(book.resume(id), "collection") }
            card.isEnabled = !locked
            list.put(card)
        }
        root.put(ScrollView(this).apply { addView(list, FULL, AUTO) }, FULL, FULL)
    }

    private fun archive() {
        val records = book.recordings
        val list = column().apply { setPadding(dp(16), dp(12), dp(16), dp(24)) }
        val head = row()
        head.put(line("Архив WORLD", 24, white, true), 0, AUTO, 1f)
        head.put(button("Закрыть", muted) { show(state, "stories") }, AUTO)
        list.put(head)
        list.space(12)
        list.put(line("Записи  " + records.size + "/5", 17, GOLD, true))
        list.space()
        if (records.isEmpty()) {
            list.put(line("Пять пустых дорожек. В конце каждой кто-то успевает набрать воздух.", 18))
            list.space(12)
            list.put(line("Когда спираль станет красной, здесь останется ответ, который стёрла система.", 15, muted))
        } else {
            list.put(line("23:48   /   Входящий с моего номера", 15, mint))
            list.space(8)
            list.put(button("Ответить на звонок", NIGHT, mint) { show(state, "call") })
            list.space()
            val heard = CallEnd.values().filter { book.heard(it) }
            if (heard.isNotEmpty()) list.put(line("Звонок  " + heard.joinToString("  ·  ") { it.title }, 15, GOLD))
            list.space(8)
            list.put(line(if (records.size == 5) "За стеной звонит второй телефон."
                else "На пятой записи слышно, где стоит второй телефон.", 15, muted))
        }
        for (take in records) {
            list.space(15)
            val card = column().apply {
                setPadding(dp(16), dp(14), dp(16), dp(16))
                background = GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(PANEL) }
            }
            card.put(line(WindowStory.title(take.id) + "   /   " + WindowStory.page(take).ending, 14, hue(take.id), true))
            card.space(9)
            card.put(line("Я люблю тебя.", 15, hue("red")).apply {
                paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            })
            card.space(5)
            card.put(line(requireNotNull(take.originalTake), 17))
            list.put(card)
        }
        root.put(ScrollView(this).apply { addView(list, FULL, AUTO) }, FULL, FULL)
    }

    /** A fictional call entirely inside the story. No audio, dialer or phone access. */
    private fun phone() {
        val endings = CallEnd.values().filter { it != CallEnd.OTHER || book.recordings.size == 5 }
        val end = endings.find { it.screen == sheet && book.heard(it) }
        val list = column().apply { setPadding(dp(16), dp(10), dp(16), dp(22)) }
        val head = row()
        head.put(line("23:48    /    WORLD", 15, mint, true), 0, AUTO, 1f)
        head.put(button("К записям", muted) { show(state, "archive") }, AUTO)
        list.put(head)
        list.space(10)
        list.put(object : View(this) {
            override fun onDraw(canvas: Canvas) {
                val box = RectF(0f, 0f, width.toFloat(), height.toFloat())
                canvas.clipPath(Path().apply { addRoundRect(box, dp(18).toFloat(), dp(18).toFloat(), Path.Direction.CW) })
                art.paint(canvas, end?.room ?: "phone", box)
            }
        }, FULL, dp(min(235, min(config.screenWidthDp / 2, config.screenHeightDp / 3))))
        list.space(17)
        list.put(line(end?.title ?: "Мой номер", 25, if (end == null) white else GOLD, true))
        list.space(10)
        list.put(line(end?.text ?: "В трубке шуршит одеяло. Так я в детстве накрывался с головой, чтобы меня не слышали из кухни.\n\n— Я загадал, чтобы меня всегда любили. А ты кто?\n\nЯ говорю, сколько мне лет. Он долго считает на пальцах.\n\n— Так долго? Слушай, меня мама зовёт. Можно я пойду?", 17))
        if (end == null) {
            list.space()
            for (choice in endings) {
                list.space(8)
                list.put(button(choice.reply, if (choice == CallEnd.OTHER) GOLD else white) {
                    book.markHeard(choice)
                    show(state, choice.screen)
                })
            }
        } else {
            list.space(18)
            list.put(button("Набрать снова", mint) { show(state, "call") })
        }
        root.put(ScrollView(this).apply { addView(list, FULL, AUTO) }, FULL, FULL)
    }

    private fun stories() {
        val list = column().apply { setPadding(dp(18), dp(12), dp(18), dp(24)) }
        val head = row()
        head.put(line("У окна", 28, white, true), 0, AUTO, 1f)
        head.put(button("Закрыть", muted) { show(state) }, AUTO)
        list.put(head)
        list.space()
        list.put(line("Концовки  " + book.total + "/15    ·    Улики героинь  " + book.found + "/12", 15, muted))
        list.space(12)
        list.put(button("Архив WORLD", hue("red"), 0xff351926.toInt()) { show(state, "archive") })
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
        list.space(17)
        list.put(button("Занятия", mint) { show(state, "album") })
        list.space(14)
        list.put(line("В каждой истории три концовки. Нажми «ИИ», чтобы поговорить, и «Сюжет», чтобы продолжить с той же реплики.", 15, muted))
        root.put(ScrollView(this).apply { addView(list, FULL, AUTO) }, FULL, FULL)
    }
}
