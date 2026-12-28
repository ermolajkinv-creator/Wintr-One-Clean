package com.localmind.chat

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlinx.coroutines.*

/** A plan is ephemeral and scoped to this visible screen. Every step needs a separate tap. */
class PhoneActivity : Activity() {
    private val ai by lazy { TerraAssistant(this) }
    private val work = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var request: Job? = null
    private lateinit var input: EditText
    private lateinit var model: TextView
    private lateinit var feedback: TextView
    private lateinit var preview: LinearLayout
    private lateinit var examples: LinearLayout
    private lateinit var offline: TextView
    private lateinit var intelligent: TextView
    private val ink = 0xff172d25.toInt()
    private val muted = 0xff52685e.toInt()
    private val paper = 0xfff6f7f2.toInt()
    private val jade = 0xff22694e.toInt()
    private val mint = 0xffd9f1e2.toInt()
    private val white = Color.WHITE
    private val full = ViewGroup.LayoutParams.MATCH_PARENT
    private val auto = ViewGroup.LayoutParams.WRAP_CONTENT
    private fun dp(i: Int) = (resources.displayMetrics.density * i + .5f).toInt()
    private fun box(horizontal: Boolean = false) = LinearLayout(this).apply {
        orientation = if (horizontal) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private fun LinearLayout.put(view: View, weight: Float = 0f, top: Int = 0, left: Int = 0) {
        addView(view, LinearLayout.LayoutParams(
            if (weight > 0) 0 else if (orientation == LinearLayout.VERTICAL) full else auto, auto, weight
        ).apply { topMargin = dp(top); marginStart = dp(left) })
    }
    private fun shape(fill: Int, radius: Int, border: Boolean = false) = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(fill)
        if (border) setStroke(dp(1), 0xffdae4db.toInt())
    }
    private fun text(label: String, size: Int, color: Int = ink, bold: Boolean = false) = TextView(this).apply {
        text = label
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
        setLineSpacing(dp(2).toFloat(), 1f)
        includeFontPadding = false
    }
    private fun button(label: String, fill: Int = mint, color: Int = jade, click: (TextView) -> Unit) =
        text(label, 15, color, true).apply {
            minHeight = dp(48)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            gravity = Gravity.CENTER
            isFocusable = true
            background = RippleDrawable(ColorStateList.valueOf(0x29003322), shape(fill, 16), null)
            setOnClickListener { click(this) }
        }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = paper
        window.navigationBarColor = paper
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = FrameLayout(this).apply {
            fitsSystemWindows = true
            setBackgroundColor(paper)
        }
        val scroll = object : ScrollView(this) {
            override fun onMeasure(w: Int, h: Int) {
                val width = minOf(MeasureSpec.getSize(w), dp(680))
                super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), h)
            }
        }
        root.addView(scroll, FrameLayout.LayoutParams(full, full, Gravity.CENTER_HORIZONTAL))
        val page = box().apply {
            setPadding(dp(16), dp(8), dp(16), dp(30))
            isFocusableInTouchMode = true
        }
        scroll.addView(page, full, auto)
        setContentView(root)
        val head = box(true)
        head.put(button("‹  Назад", paper) { finish() })
        model = button("Модель") { ai.openLibrary() }.apply {
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        head.put(model, 1f, left = 20)
        page.put(head)
        page.put(text("Телефон", 30, ink, true), top = 18)
        page.put(text("Сначала проверь план. Каждый шаг запускаешь ты.", 15, muted), top = 6)
        val composer = box().apply {
            background = shape(white, 22, true)
            setPadding(dp(12), dp(10), dp(12), dp(12))
        }
        input = EditText(this).apply {
            background = null
            setTextColor(ink)
            setHintTextColor(0xff637b6c.toInt())
            textSize = 17f
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(6), dp(5), dp(6), dp(8))
            minLines = 3
            maxLines = 6
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            filters = arrayOf(InputFilter.LengthFilter(600))
            hint = "Например, поставь таймер на 7 минут"
            setText(intent.getStringExtra("prompt").orEmpty().take(600))
            setSelection(length())
        }
        composer.put(input)
        val actions = box(true)
        offline = button("Без модели") { plan(false) }
        intelligent = button("С ИИ", jade, white) {
            when {
                request != null -> reset()
                !ai.ready -> ai.openLibrary()
                else -> plan(true)
            }
        }
        actions.put(offline, 1f)
        actions.put(intelligent, 1f, left = 8)
        composer.put(actions, top = 6)
        page.put(composer, top = 16)
        feedback = text("", 14, muted).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        page.put(feedback, top = 10)
        preview = box()
        page.put(preview)
        examples = box()
        page.put(examples, top = 16)
        examples.put(text("Попробуй команду", 19, ink, true))
        for (pair in listOf(
            "Таймер на 7 минут" to "Будильник на 07:30",
            "Громкость 40%" to "Настройки Wi-Fi",
            "Открой камеру" to "Запусти Rustfish",
            "Найди на карте Казань" to "Открой Bluetooth",
            "Поищи книги о космосе" to "Поделись текстом: Я дома",
            "Открой SUDO: After Story" to "Громкость 20%\nТаймер на 15 мин"
        )) {
            val row = box(true)
            for (sample in listOf(pair.first, pair.second)) {
                row.put(button(sample, white, jade) {
                    input.setText(sample)
                    input.setSelection(input.length())
                    scroll.smoothScrollTo(0, 0)
                }, 1f, left = if (row.childCount == 0) 0 else 8)
            }
            examples.put(row, top = 8)
        }
        examples.put(text("Также можно написать «Набери номер» или «СМС номер: текст». Подставь номер цифрами. Звонок и отправку подтверждаешь в приложении телефона.", 14, muted), top = 14)
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) = reset()
        })
        page.requestFocus()
        reset()
    }

    override fun onResume() {
        super.onResume()
        refreshControls()
    }

    private fun refreshControls() {
        val busy = request != null
        model.text = if (ai.ready) ai.label else "Выбрать модель"
        model.isEnabled = !busy
        offline.isEnabled = !busy
        offline.alpha = if (busy) .45f else 1f
        intelligent.text = when {
            busy -> "Отменить"
            ai.ready -> "С ИИ"
            else -> "Подключить ИИ"
        }
    }

    private fun reset() {
        request?.cancel()
        request = null
        preview.removeAllViews()
        examples.visibility = View.VISIBLE
        feedback.setTextColor(muted)
        feedback.text = "До 4 команд, каждая с новой строки."
        refreshControls()
    }

    private fun plan(useAi: Boolean) {
        val raw = input.text.toString()
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(input.windowToken, 0)
        reset()
        feedback.text = if (useAi) "Модель разбирает запрос…" else "Подготовка плана…"
        examples.visibility = View.GONE
        request = work.launch(start = CoroutineStart.LAZY) {
            try {
                val actions = withContext(Dispatchers.IO) {
                    PhonePlan.split(raw).mapIndexed { index, command ->
                        val step = if (useAi) {
                            val answer = ai.ask(PhonePlan.instruction, command)
                            ensureActive()
                            PhonePlan.interpret(command, answer) ?: PhonePlan.direct(command)
                        } else PhonePlan.direct(command)
                        checkNotNull(step) { "Не понял шаг ${index + 1}. Уточни команду или выбери пример." }
                        PhoneRunner.prepare(this@PhoneActivity, step)
                    }
                }
                ensureActive()
                feedback.text = "План  •  " + if (useAi) ai.label else "Без модели"
                actions.forEachIndexed { index, item -> preview.put(card(index + 1, item), top = 10) }
                preview.put(button("Очистить план", paper) { reset() }, top = 12)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                feedback.setTextColor(0xff99392f.toInt())
                feedback.text = if (e is IllegalArgumentException || e is IllegalStateException) e.message
                    else "План не создан. Попробуй без модели."
                examples.visibility = View.VISIBLE
            } finally {
                if (request === coroutineContext[Job]) {
                    request = null
                    refreshControls()
                }
            }
        }
        refreshControls()
        request?.start()
    }

    private fun card(index: Int, item: PhonePreview): LinearLayout {
        val view = box().apply {
            background = shape(white, 22, true)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        view.put(text("$index   " + item.step.kind.title, 19, ink, true))
        view.put(text(item.detail, 17, muted), top = 8)
        val caption = when (item.step.kind) {
            PhoneKind.VOLUME -> "Применить"
            PhoneKind.SMS -> "Открыть черновик"
            PhoneKind.DIAL -> "Открыть номер"
            PhoneKind.SHARE -> "Выбрать приложение"
            PhoneKind.TIMER, PhoneKind.ALARM -> "Перейти в Часы"
            PhoneKind.MAP -> "Открыть карты"
            PhoneKind.SEARCH -> "Искать в Google"
            else -> "Открыть"
        }
        val failure = text("", 15, 0xff99392f.toInt()).apply { visibility = View.GONE }
        view.put(failure)
        view.put(button(caption, jade, white) { confirm ->
            if (!confirm.isEnabled || view.parent !== preview || isFinishing) return@button
            confirm.isEnabled = false
            try {
                confirm.text = PhoneRunner.perform(this, item)
                confirm.setBackgroundColor(Color.TRANSPARENT)
                confirm.setTextColor(jade)
                failure.visibility = View.GONE
            } catch (e: Exception) {
                failure.text = when (e) {
                    is ActivityNotFoundException -> "На устройстве нет подходящего приложения."
                    is SecurityException -> "Android не разрешил это действие. Проверь разрешения."
                    is IllegalStateException -> e.message
                    else -> "Не получилось выполнить действие."
                }
                failure.visibility = View.VISIBLE
                confirm.isEnabled = true
            }
        }, top = 14)
        return view
    }

    override fun onDestroy() {
        work.cancel()
        super.onDestroy()
    }
}
