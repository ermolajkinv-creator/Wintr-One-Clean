@file:Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
package games.afterbell.afterstory

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.text.TextUtils
import android.view.*
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import games.afterbell.cross.Crossroads
import games.afterbell.sudo.Gallery
import games.afterbell.sudo.hue
import games.afterbell.sudo.mint
import games.afterbell.sudo.muted
import games.afterbell.sudo.white
import kotlinx.coroutines.*
import kotlin.math.*

private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
private const val BG = 0xff080f1c.toInt()
private const val CARD = 0xff152338.toInt()

class AfterStoryActivity : Activity() {
    private val book by lazy { WindowBook(this) }
    private val mail by lazy { Letters(this) }
    private var bannerView: TextView? = null
    private val badges = mutableMapOf<String, TextView>()
    private val ai by lazy { StoryAi(this) }
    private var selecting = false
    private val models by lazy {
        StoryModels(this, ai) {
            selecting = false
            modelsClosed()
        }
    }
    private val gallery by lazy { Gallery(this) }
    private val storage by lazy { getSharedPreferences("sudo.afterstory", MODE_PRIVATE) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val regular by lazy { Typeface.createFromAsset(assets, "sudo/art/FiraSans-Regular.ttf") }
    private val bold by lazy { Typeface.createFromAsset(assets, "sudo/art/FiraSans-Bold.ttf") }
    private lateinit var root: LinearLayout
    private var current: Route? = null
    private var request: Job? = null
    private var input: EditText? = null
    private var live: TextView? = null
    private var thread: ScrollView? = null
    private var partial = ""
    private var failure = ""
    private val wide get() = resources.configuration.screenWidthDp >= 650
    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    private fun shape(color: Int, radius: Int = 14) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }
    private fun LinearLayout.attach(child: View, w: Int = MATCH, h: Int = WRAP, weight: Float = 0f) {
        addView(child, LinearLayout.LayoutParams(w, h, weight))
    }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun label(value: String, size: Int, color: Int = white, strong: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            typeface = if (strong) bold else regular
            includeFontPadding = false
            setLineSpacing(dp(2).toFloat(), 1f)
        }
    private fun code(value: String, color: Int) = label(value, 12, color).apply {
        typeface = Typeface.MONOSPACE
        letterSpacing = .06f
    }
    private fun action(value: String, color: Int = mint, onClick: () -> Unit) =
        label(value, 15, color, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(13), dp(9), dp(13), dp(9))
            minHeight = dp(45)
            background = shape(CARD)
            isFocusable = true
            setOnClickListener { onClick() }
        }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.statusBarColor = BG
        window.navigationBarColor = BG
        root = column().apply {
            setBackgroundColor(BG)
            fitsSystemWindows = true
        }
        setContentView(root)
        selecting = state?.getBoolean("selecting") == true
        val destination = if (state == null) intent.getStringExtra("sender") else state.getString("route")
        current = routes.find { it.id == destination }
    }

    override fun onResume() {
        super.onResume()
        mail.resume({ current?.id }, ::refreshMail)
        drawPage()
    }
    override fun onPause() {
        mail.pause()
        rememberDraft()
        super.onPause()
    }
    override fun onSaveInstanceState(out: Bundle) {
        out.putBoolean("selecting", selecting)
        out.putString("route", current?.id)
        rememberDraft()
        super.onSaveInstanceState(out)
    }
    override fun onConfigurationChanged(config: Configuration) {
        super.onConfigurationChanged(config)
        rememberDraft()
        drawPage()
    }
    override fun onDestroy() {
        models.destroy()
        scope.cancel()
        ai.release()
        super.onDestroy()
    }
    override fun onBackPressed() {
        when {
            selecting -> { selecting = false; modelsClosed() }
            current == null -> finish()
            else -> leaveChat()
        }
    }
    private fun rememberDraft() {
        val route = current ?: return
        val draft = input?.text?.toString() ?: return
        storage.edit().putString("draft." + route.id, draft).apply()
    }
    private fun leaveChat() {
        if (intent.getBooleanExtra("fromWindow", false)) { finish(); return }
        rememberDraft()
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(root.windowToken, 0)
        cancelReply()
        current = null
        failure = ""
        drawPage()
    }

    private fun history(route: Route) = mail.history(route.id)

    private fun refreshMail() {
        val banner = bannerView ?: return
        mail.banner(banner, current == null) {
            rememberDraft()
            current = it
            failure = ""
            drawPage()
        }
        badges.forEach { (id, view) ->
            if (mail.unread(id)) view.text = "● Новое"
        }
    }

    private fun letterBar(detailed: Boolean) = action("", mint) {}.apply {
        gravity = Gravity.CENTER_VERTICAL
        maxLines = if (detailed) 3 else 1
        textSize = if (detailed) 15f else 14f
        ellipsize = TextUtils.TruncateAt.END
        setPadding(dp(13), dp(8), dp(13), dp(8))
        background = shape(0xff192a41.toInt())
        bannerView = this
        refreshMail()
    }

    private fun settings() {
        var enabled = mail.enabled
        var notifications = mail.phone
        AlertDialog.Builder(this).setTitle("Письма героинь")
            .setMultiChoiceItems(arrayOf("Писать первыми в игре", "Уведомлять после выхода"),
                booleanArrayOf(enabled, notifications)) { dialog, index, checked ->
                val list = (dialog as AlertDialog).listView
                if (index == 0) {
                    enabled = checked
                    if (!checked) { notifications = false; list.setItemChecked(1, false) }
                } else {
                    notifications = checked
                    if (checked) { enabled = true; list.setItemChecked(0, true) }
                }
            }
            .setPositiveButton("Сохранить") { _, _ ->
                mail.enabled = enabled
                if (notifications && android.os.Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 132)
                } else {
                    mail.phone = notifications
                    if (notifications && !getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled())
                        Toast.makeText(this, "Разреши уведомления TerraOne в настройках Android.", Toast.LENGTH_LONG).show()
                }
                drawPage()
            }.setNegativeButton("Отмена", null).show()
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (code == 132) {
            mail.phone = results.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!mail.phone) Toast.makeText(this, "Письма останутся внутри игры.", Toast.LENGTH_SHORT).show()
        }
    }

    private inner class Portrait(val route: Route, val banner: Boolean, strength: Int = 0) : View(this@AfterStoryActivity) {
        private val light = RoomLighting(RoomLight.read(context), strength)
        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            light.layout(w.toFloat(), h.toFloat(), w * (if (banner) .8f else .5f), h * .33f)
        }
        val paint = Paint()
        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w == 0f || h == 0f) return
            gallery.paint(canvas, route.room, RectF(0f, 0f, w, h), light = light.backdrop)
            light.illuminate(canvas)
            val height = min(h * (if (banner) 2.45f else 1.68f), w * (if (banner) 1.3f else 2.6f))
            val center = (if (banner) w * .77f else w / 2f) - if (route.id == "aki") height * .089f else 0f
            gallery.actor(canvas, route.id, center, h * .04f, height, light.subject)
            light.shade(canvas)
            paint.shader = if (banner) LinearGradient(0f, 0f, w * .72f, 0f,
                intArrayOf(0xff091526.toInt(), 0xeb091526.toInt(), 0x00091526),
                floatArrayOf(0f, .43f, 1f), Shader.TileMode.CLAMP)
            else LinearGradient(0f, 0f, 0f, h, 0x00080f1c, 0xdd080f1c.toInt(), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, paint)
        }
    }

    private fun chooseAi() {
        if (request != null) return
        rememberDraft()
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(root.windowToken, 0)
        selecting = true
        drawPage()
    }
    private fun modelsClosed() {
        models.close()
        failure = ""
        drawPage()
    }
    private fun drawPage() {
        root.removeAllViews()
        bannerView = null
        badges.clear()
        input = null
        live = null
        thread = null
        if (selecting) {
            root.attach(models.view(), MATCH, MATCH)
            return
        }
        val route = current
        if (route == null) showRoutes() else showChat(route)
    }

    private fun openWindow(id: String? = null, aiMode: Boolean = false, evening: Boolean = false) {
        rememberDraft()
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(root.windowToken, 0)
        startActivity(Intent(this, WindowActivity::class.java).putExtra("id", id).putExtra("ai", aiMode).putExtra("evening", evening))
    }

    private fun showRoutes() {
        val body = column()
        val widthDp = resources.configuration.screenWidthDp
        val compact = widthDp < 375
        val margin = dp(max(if (wide) 32 else 15, (widthDp - 920) / 2))
        body.setPadding(margin, dp(18), margin, dp(24))
        val header = row()
        header.attach(code(if (compact) "23:47" else "WORLD   /   23:47", mint), 0, WRAP, 1f)
        val light = RoomLight.read(this)
        header.attach(action("Свет · " + light.title, hue("yuna")) {
            light.advance(this)
            drawPage()
        }, WRAP)
        header.attach(Space(this), dp(6), 1)
        header.attach(action("AICore", mint, ::chooseAi).apply {
            if (ai.nano && ai.enabled) {
                background = shape(mint)
                setTextColor(BG)
            }
        }, WRAP)
        body.attach(header)
        body.attach(label("SUDO: After Story", if (compact) 29 else 33, white, true).apply {
            setPadding(0, dp(6), 0, dp(14))
        })
        body.attach(letterBar(true).apply {
            if (visibility == View.VISIBLE) setPadding(dp(14), dp(10), dp(14), dp(12))
        })
        val state = book.resume()
        val gold = hue("yuna")
        val banner = FrameLayout(this).apply {
            background = shape(CARD, 20)
            clipToOutline = true
            addView(WindowScene(this@AfterStoryActivity, gallery, state), MATCH, MATCH)
            setOnClickListener { openWindow() }
        }
        val intro = column().apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(12), dp(12))
        }
        intro.attach(code(if (book.read(state.id) == null) "НОВАЯ ГЛАВА" else "КОНЦОВКИ  " + book.total + "/15", gold))
        intro.attach(label(WindowStory.title(state.id), if (compact) 21 else 25, white, true).apply {
            setPadding(0, dp(6), 0, dp(2))
        })
        intro.attach(label("Каждая просила тебя себе.", 14))
        intro.attach(Space(this), MATCH, dp(13))
        val modes = row()
        modes.attach(action("У окна", BG) { openWindow() }.apply {
            background = shape(gold)
            minHeight = dp(48)
        }, dp(93))
        modes.attach(Space(this), dp(7), 1)
        modes.attach(action("С ИИ", mint) { openWindow(aiMode = true) }.apply {
            minHeight = dp(48)
        }, dp(75))
        intro.attach(modes)
        banner.addView(intro, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER_VERTICAL))
        body.addView(banner, LinearLayout.LayoutParams(MATCH, dp(if (wide) 232 else 182)).apply {
            topMargin = dp(8)
        })
        val people = row().apply { setPadding(0, dp(10), 0, dp(9)) }
        people.attach(label("Героини", 21, white, true), 0, WRAP, 1f)
        people.attach(action("Письма", mint, ::settings), WRAP)
        people.attach(Space(this), dp(6), 1)
        people.attach(action("Занятия", gold) { openWindow(evening = true) }, WRAP)
        body.attach(people)
        val grid = column()
        for (pair in routes.chunked(2)) {
            val cards = row()
            for ((i, route) in pair.withIndex()) {
                val card = FrameLayout(this)
                card.background = shape(CARD, 16)
                card.clipToOutline = true
                card.addView(Portrait(route, true), MATCH, MATCH)
                val text = column()
                text.gravity = Gravity.CENTER_VERTICAL
                text.setPadding(dp(12), dp(12), 0, dp(12))
                val accent = hue(route.id)
                val pinned = history(route).isNotEmpty()
                text.attach(label(route.name, 23, white, true))
                text.attach(label(if (mail.unread(route.id)) "● Новое" else if (pinned) "Продолжить" else "Написать", 13, accent)
                    .also { badges[route.id] = it })
                if (wide) text.attach(label(route.title, 15, muted).apply { setPadding(0, dp(6), 0, 0) })
                card.addView(text, MATCH, MATCH)
                card.isFocusable = true
                card.setOnClickListener { current = route; drawPage() }
                if (i > 0) cards.attach(Space(this), dp(10), 1)
                val entry = column()
                entry.attach(card, MATCH, dp(if (wide) 118 else 91))
                entry.attach(Space(this), MATCH, dp(4))
                entry.attach(action("У окна · ИИ", accent) { openWindow(route.id, true) }.apply {
                    contentDescription = route.name + " · У окна с ИИ"
                })
                cards.attach(entry, 0, WRAP, 1f)
            }
            grid.attach(cards)
            grid.attach(Space(this), MATCH, dp(10))
        }
        body.attach(grid)
        val model = ai.modelName()
        body.attach(code(if (ai.nano) "AICORE    /    GEMINI NANO" else "TERRACODE    /    GPU", mint)
            .apply { setPadding(0, dp(11), 0, dp(7)) })
        body.attach(label(if (model == null) ai.help else "Модель на устройстве · $model", 14, muted))
        body.attach(Space(this), MATCH, dp(12))
        body.attach(action("Выбор ИИ", mint, ::chooseAi))
        body.attach(label("Письма приходят даже без ИИ. По желанию можно включить одно уведомление примерно через 45 минут после выхода. Героини замечают, с кем ты говоришь, но не видят чужих реплик.", 14, muted).apply {
            setPadding(0, dp(12), 0, 0)
        })
        root.attach(ScrollView(this).apply { addView(body, MATCH, WRAP) }, MATCH, MATCH)
    }

    private fun showChat(route: Route) {
        val accent = hue(route.id)
        mail.markRead(route.id)
        val history = history(route)
        val draft = storage.getString("draft." + route.id, "").orEmpty()
        val busy = request != null
        val bar = row()
        bar.setPadding(dp(10), dp(6), dp(10), dp(6))
        bar.attach(action("‹", accent, ::leaveChat).apply {
            textSize = 25f
            contentDescription = "К историям"
        }, dp(47))
        val caption = column().apply { setPadding(dp(12), 0, dp(8), 0) }
        caption.attach(label(route.name, 20, white, true))
        caption.attach(label(ai.label + "  ▾", 14, accent).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        caption.contentDescription = "Выбор ИИ"
        caption.isFocusable = true
        caption.minimumHeight = dp(48)
        caption.gravity = Gravity.CENTER_VERTICAL
        caption.setOnClickListener { chooseAi() }
        caption.isEnabled = !busy
        bar.attach(caption, 0, WRAP, 1f)
        bar.attach(action(Crossroads.label(route.id), BG) {
            getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(root.windowToken, 0)
            Crossroads.open(this, "afterstory", route.id, 0)
        }.apply {
            background = shape(accent)
            setPadding(dp(9), dp(9), dp(9), dp(9))
        }, WRAP)
        bar.attach(Space(this), dp(6), 0)
        bar.attach(action("•••", accent) { options(route) }.apply {
            contentDescription = "Настройки диалога"
            isEnabled = !busy
        }, WRAP)
        root.attach(bar)
        if (!busy) root.attach(letterBar(false))
        val panels = if (wide) row() else column()
        val messages = column().apply { setPadding(dp(14), dp(8), dp(14), dp(10)) }
        val scroll = ScrollView(this).apply { addView(messages, MATCH, WRAP) }
        thread = scroll
        val echo = history.lastOrNull()?.let {
            if (it.letter && it.rival == null) null
            else Attachment.read(route.id, history.dropLast(1), it.player, rivalId = it.rival)
        }
        val portrait = Portrait(route, false, echo?.strength ?: 0)
        val chat = column()
        if (wide) {
            panels.attach(portrait, 0, MATCH, .38f)
            panels.attach(chat, 0, MATCH, .62f)
        } else {
            panels.attach(chat, MATCH, MATCH)
            messages.attach(portrait, MATCH, dp(170))
        }
        chat.attach(scroll, MATCH, 0, 1f)
        fun bubble(player: Boolean, text: String): TextView {
            val box = column()
            box.setPadding(dp(14),dp(11),dp(14),dp(12))
            box.background = shape(if (player) 0xff233549.toInt() else CARD)
            box.attach(code(if (player) "ТЫ" else route.name.uppercase(), if (player) mint else accent))
            val line = label(text, 17)
            line.setPadding(0, dp(6), 0, 0)
            line.setTextIsSelectable(true)
            box.attach(line)
            val inset = dp(34)
            messages.addView(box, LinearLayout.LayoutParams(MATCH,WRAP).apply {
                setMargins(if (player) inset else 0, dp(9), if (player) 0 else inset, 0)
            })
            return line
        }
        if (history.firstOrNull()?.letter != true) bubble(false, route.opening)
        for (pair in history) {
            if (!pair.letter) bubble(true, pair.player)
            bubble(false, pair.answer)
        }
        if (!busy && echo != null && echo.action.isNotEmpty()) {
            messages.attach(label(echo.action, 14, if (echo.strength >= 2) 0xffffb3ac.toInt() else muted)
                .apply { setPadding(dp(9), dp(8), dp(9), 0) })
        }
        if (busy) {
            bubble(true, draft)
            live = bubble(false, partial.ifEmpty { ai.label + " · жду ответа…" })
        }
        if (failure.isNotBlank()) messages.attach(label(failure, 14, 0xffffacb0.toInt()).apply {
            setPadding(0,dp(9),0,0)
        })
        if (history.isNotEmpty() || busy || failure.isNotBlank()) scrollDown()
        val panel = column().apply { setPadding(dp(12), dp(5), dp(12), dp(10)) }
        val model = ai.modelName()
        if (model == null || failure.isNotEmpty()) {
            val tools = row()
            tools.attach(action("У окна", hue("yuna")) { openWindow(route.id) }, WRAP)
            tools.attach(Space(this), dp(7), 1)
            tools.attach(action("Выбор ИИ", accent, ::chooseAi), 0, WRAP, 1f)
            panel.attach(tools)
        } else if (!busy) {
            val scene = route.scenes.getOrNull(history.count { !it.letter })
            val suggestions = when {
                echo?.strength == 0 -> mutableListOf("Продолжим", "Давай поговорим о другом")
                history.lastOrNull()?.letter == true -> mutableListOf("Что ты имеешь в виду?", "Расскажи подробнее", "Я здесь")
                scene != null -> scene.suggestions.toMutableList()
                else -> mutableListOf("Ты ревнуешь?", "Мне тоже мало одного вечера", "Хватит")
            }
            if (Crossroads.match(this, route.id) != null) suggestions.add(0, "Помнишь нашу партию в шахматы?")
            if (book.memory(route.id).isNotEmpty()) suggestions.add(0, "Помнишь тот вечер у окна?")
            if (EveningPlay.memory(this, route.id).isNotBlank()) suggestions.add(0, "Что тебе запомнилось в нашей игре?")
            val choices = row()
            choices.attach(action("У окна", hue("yuna")) { openWindow(route.id) }, WRAP)
            choices.attach(Space(this), dp(7), 1)
            for (choice in suggestions) {
                choices.attach(action(choice, accent) {
                    input?.setText(choice)
                    input?.setSelection(choice.length)
                }, WRAP)
                choices.attach(Space(this), dp(7), 1)
            }
            panel.attach(HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                addView(choices)
            })
        }
        val compose = row().apply { setPadding(0, dp(7), 0, 0) }
        val edit = EditText(this).apply {
            hint = "Твоя реплика"
            setTextColor(white)
            setHintTextColor(muted)
            setPadding(dp(13), dp(10), dp(10), dp(10))
            background = shape(CARD)
            typeface = regular
            textSize = 16f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            filters = arrayOf(InputFilter.LengthFilter(420))
            setText(draft)
            setSelection(text.length)
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_SEND) { send(route); true } else false
            }
        }
        input = edit
        if (!busy) {
            compose.attach(edit, 0, dp(49), 1f)
            compose.attach(Space(this), dp(8), 1)
            compose.attach(action("↑", BG) { send(route) }.apply {
                background = shape(accent)
                textSize = 23f
                contentDescription = "Отправить"
            }, dp(50), dp(49))
        } else compose.attach(action("Остановить", accent) { cancelReply(); drawPage() })
        panel.attach(compose)
        chat.attach(panel)
        root.attach(panels, MATCH, 0, 1f)
    }

    private fun options(route: Route) {
        AlertDialog.Builder(this).setTitle(ai.label)
            .setItems(arrayOf("Выбор ИИ", "Начать заново", "Свет · " + RoomLight.read(this).title)) { _, which ->
                if (which == 0) chooseAi()
                else if (which == 2) {
                    rememberDraft()
                    RoomLight.read(this).advance(this)
                    drawPage()
                } else AlertDialog.Builder(this).setMessage("Удалить переписку с героиней «" + route.name + "»?")
                    .setPositiveButton("Удалить") { _, _ ->
                        mail.reset(route.id)
                        Crossroads.forgetMatch(this, route.id)
                        failure = ""
                        drawPage()
                    }.setNegativeButton("Отмена", null).show()
            }.show()
    }

    private fun scrollDown() {
        thread?.let { view -> view.post { view.fullScroll(View.FOCUS_DOWN) } }
    }
    private fun cancelReply() {
        request?.cancel()
        request = null
        partial = ""
    }

    private fun send(route: Route) {
        if (request != null || current != route) return
        val text = input?.text.toString().trim()
        if (text.isEmpty()) return
        rememberDraft()
        mail.beforeSend(route.id, text)
        if (ai.modelName() == null) {
            failure = ai.help + " Реплика сохранена."
            drawPage()
            return
        }
        val previous = history(route)
        val letter = previous.lastOrNull()?.takeIf { it.letter }
        val rival = mail.rival(route.id, text)
        failure = ""
        val task = scope.launch(start = CoroutineStart.LAZY) {
            val owner = currentCoroutineContext()[Job]
            try {
                val prompt = assets.open("afterstory/" + route.id + ".txt").bufferedReader().use { it.readText() }
                val match = Crossroads.match(this@AfterStoryActivity, route.id)
                val context = if (match == null) prompt else prompt + "\n" + match + " Вспоминай это, если друг заговорит о шахматах."
                val tone = Attachment.read(route.id, previous, text, rivalId = rival)
                val instruction = route.instruction(context, previous.count { !it.letter }, letter?.answer) +
                    book.memory(route.id) + EveningPlay.memory(this@AfterStoryActivity, route.id) + tone.instruction()
                val result = ai.reply(recentTurns(previous), text, instruction) { chunk ->
                    root.post {
                        if (request === owner && current == route && !isDestroyed) {
                            partial = chunk
                            live?.text = chunk
                            scrollDown()
                        }
                    }
                }
                ensureActive()
                val answer = result.trim()
                check(answer.isNotEmpty()) { "Модель не ответила. Попробуй другую реплику." }
                mail.replied(route.id, Exchange(text, answer, rival), personal = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: LinkageError) {
                failure = ai.help
            } catch (error: Exception) {
                failure = "Ответ не получен. " + (error.message?.take(170) ?: ai.help)
            } finally {
                if (request === owner && !isDestroyed) {
                    request = null
                    partial = ""
                    drawPage()
                }
            }
        }
        request = task
        drawPage()
        task.start()
    }
}
