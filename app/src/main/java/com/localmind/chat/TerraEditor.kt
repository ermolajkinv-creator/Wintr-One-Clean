package com.localmind.chat

import android.content.Context
import android.graphics.*
import android.text.*
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import java.util.ArrayDeque

/** Source is plain text. Colours are freshly derived and never exported. */
internal class TerraEditor(context: Context) : EditText(context) {
    private val dp = resources.displayMetrics.density
    private val gutter = (48 * dp).toInt()
    private val numbers = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.RIGHT
    }
    private var loaded = false
    private var language = ""
    var moved: ((Int, Int) -> Unit)? = null
    var edited: (() -> Unit)? = null
    private data class Snapshot(val text: String, val cursor: Int)
    private val undo = ArrayDeque<Snapshot>()
    private val redo = ArrayDeque<Snapshot>()
    private var checkpoint = true
    private val mark = Runnable { checkpoint = true }
    private val repaint = Runnable { highlight() }
    private val tokens = Regex("""//[^\n]*|/\*[\s\S]*?\*/|<!--[^\n]*?-->|"[^"\n]*"|'[^'\n]*'|</?[\w-]+|\b(?:async|await|function|const|let|var|fun|val|for|while|if|else|when|class|private|import|from|return|def|try|catch|new|true|false|null|in|object|void|public|static|fn|use|struct|match|mut|impl|pub|self|print|println|console|document)\b|\b\d+(?:\.\d+)?(?:px|rem|em|vh|vw|%)?|#[\da-fA-F]{3,8}\b|(?<![\w-])[a-zA-Z_-][\w-]*+(?=\s*[:(=])""")
    init {
        contentDescription = "Редактор кода"
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        isSaveEnabled = false
        gravity = Gravity.TOP or Gravity.START
        textDirection = TEXT_DIRECTION_LTR
        background = null
        typeface = Typeface.MONOSPACE
        textSize = 14f
        setLineSpacing(3 * dp, 1.08f)
        setPadding(gutter + (8 * dp).toInt(), (12 * dp).toInt(), (16 * dp).toInt(), (45 * dp).toInt())
        setTextColor(0xffe6edf7.toInt())
        setHintTextColor(0xff7792a5.toInt())
        hint = "Пиши код здесь…"
        highlightColor = 0x664bb3a4
        setHorizontallyScrolling(true)
        isVerticalScrollBarEnabled = true
        isHorizontalScrollBarEnabled = true
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {
                if (!loaded) return
                if (checkpoint || count + after > 1) remember(undo, s)
                redo.clear()
                checkpoint = false
                removeCallbacks(mark)
                postDelayed(mark, 600)
            }
            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable) {
                if (!loaded) return
                removeCallbacks(repaint)
                postDelayed(repaint, 160)
                edited?.invoke()
            }
        })
    }

    private fun remember(stack: ArrayDeque<Snapshot>, s: CharSequence) {
        while (stack.size >= 24) stack.removeFirst()
        stack.addLast(Snapshot(s.toString(), selectionStart.coerceAtLeast(0)))
    }
    fun load(name: String, source: String, cursor: Int = 0) {
        language = name.substringAfterLast('.', "")
        removeCallbacks(repaint)
        loaded = false
        setText(source)
        setSelection(cursor.coerceIn(0, length()))
        undo.clear()
        redo.clear()
        checkpoint = true
        loaded = true
        highlight()
        scrollTo(0, 0)
        post { showPosition(selectionEnd) }
    }
    fun history(back: Boolean): Boolean {
        val change = (if (back) undo else redo).pollLast() ?: return false
        remember(if (back) redo else undo, text)
        loaded = false
        text.replace(0, length(), change.text)
        setSelection(change.cursor.coerceIn(0, length()))
        loaded = true
        checkpoint = true
        highlight()
        post { showPosition(selectionEnd) }
        edited?.invoke()
        return true
    }
    fun insert(code: String, a: Int = selectionStart, b: Int = selectionEnd) {
        checkpoint = true
        val from = minOf(a, b).coerceIn(0, length())
        text.replace(from, maxOf(a, b).coerceIn(from, length()), code)
        setSelection((from + code.length).coerceAtMost(length()))
        checkpoint = true
    }
    private class Syntax(ink: Int) : ForegroundColorSpan(ink)
    private fun highlight() {
        val source = text ?: return
        source.getSpans(0, source.length, Syntax::class.java).forEach { source.removeSpan(it) }
        if (source.length > 24000 || language == "txt") return
        for (m in tokens.findAll(source).take(1250)) {
            val word = m.value
            val color = when {
                word.startsWith("/") || word.startsWith("<!--") -> 0xff829bac
                word[0] == '"' || word[0] == '\'' -> 0xffe9cf89
                word[0] == '<' -> 0xff80e1c2
                word[0].isDigit() || word[0] == '#' -> 0xffffac83
                source.getOrNull(m.range.last + 1) in listOf('(', ':', '=') -> 0xff85caff
                else -> 0xffccaaff
            }
            source.setSpan(Syntax(color.toInt()), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        showPosition(selEnd)
    }

    private fun showPosition(selEnd: Int) {
        if (!loaded || selEnd < 0) return
        layout?.let { l ->
            val n = l.getLineForOffset(selEnd)
            moved?.invoke(n + 1, selEnd - l.getLineStart(n) + 1)
        }
    }

    override fun onDraw(canvas: Canvas) {
        val l = layout ?: return super.onDraw(canvas)
        val active = l.getLineForOffset(selectionEnd.coerceIn(0, length()))
        numbers.color = 0xff192937.toInt()
        val top = totalPaddingTop.toFloat()
        canvas.drawRect(scrollX.toFloat(), top + l.getLineTop(active), (scrollX + width).toFloat(),
            top + l.getLineBottom(active), numbers)
        super.onDraw(canvas)
        numbers.color = 0xff111c27.toInt()
        canvas.drawRect(scrollX.toFloat(), scrollY.toFloat(), (scrollX + gutter).toFloat(),
            (scrollY + height).toFloat(), numbers)
        numbers.textSize = textSize * .78f
        for (i in l.getLineForVertical(scrollY - totalPaddingTop)..l.getLineForVertical(scrollY + height)) {
            numbers.color = if (i == active) 0xff9eead2.toInt() else 0xff758a9e.toInt()
            canvas.drawText((i + 1).toString(), scrollX + gutter - 9 * dp, top + l.getLineBaseline(i), numbers)
        }
    }
}
