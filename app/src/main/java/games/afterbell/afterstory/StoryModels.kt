package games.afterbell.afterstory

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.mlkit.genai.common.FeatureStatus
import games.afterbell.sudo.*
import kotlinx.coroutines.*
import kotlin.math.roundToInt

/** A single chooser shared by the menu, letters and the window. No inference during setup. */
internal class StoryModels(
    private val context: Context,
    private val ai: StoryAi,
    private val dismiss: () -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var work: Job? = null
    private var version = 0
    private val regular = Typeface.createFromAsset(context.assets, "sudo/art/FiraSans-Regular.ttf")
    private val bold = Typeface.createFromAsset(context.assets, "sudo/art/FiraSans-Bold.ttf")
    private val ink = 0xff081422.toInt()
    private val card = 0xff17253d.toInt()
    private val gold = hue("yuna")
    private fun dp(i: Int) = (i * context.resources.displayMetrics.density).roundToInt()
    private fun col() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private fun text(s: String, size: Int, color: Int = white, strong: Boolean = false) =
        TextView(context).apply {
            text = s
            textSize = size.toFloat()
            setTextColor(color)
            typeface = if (strong) bold else regular
            includeFontPadding = false
            setLineSpacing(dp(2).toFloat(), 1f)
        }
    private fun rounded(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(15).toFloat()
    }
    private fun button(name: String, color: Int, fill: Int, run: () -> Unit) =
        text(name, 16, color, true).apply {
            gravity = Gravity.CENTER
            isFocusable = true
            minHeight = dp(48)
            setPadding(dp(13), dp(10), dp(13), dp(10))
            background = rounded(fill)
            setOnClickListener { run() }
        }
    private fun LinearLayout.put(child: View, top: Int = 0) {
        addView(child, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(top) })
    }

    private val message = text("", 16)
    private val controls = col()
    fun close() {
        version++
        work?.cancel()
        work = null
    }
    fun destroy() { close(); scope.cancel() }

    fun view(): View {
        close()
        // The same chooser can return after a configuration change.
        (message.parent as? LinearLayout)?.removeView(message)
        (controls.parent as? LinearLayout)?.removeView(controls)
        val root = col()
        val margin = dp(maxOf(16, (context.resources.configuration.screenWidthDp - 680) / 2))
        root.setPadding(margin, dp(10), margin, dp(20))
        root.put(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(text("Выбор ИИ", 26, white, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(button("Закрыть", muted, card, dismiss))
        })
        root.put(text("Для всех разговоров в After Story. Сюжет работает и без модели.", 15, muted), 12)
        val nano = col().apply {
            setPadding(dp(17), dp(18), dp(17), dp(16))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xff183846.toInt(),0xff162740.toInt())).apply { cornerRadius = dp(19).toFloat() }
        }
        nano.put(text(if (ai.nano && ai.enabled) "AICore  ·  выбран" else "AICore", 14, mint, true))
        nano.put(text("Gemini Nano", 24, white, true), 6)
        nano.put(text("Системная модель Android. Для первой загрузки может понадобиться интернет.", 15, muted), 7)
        nano.put(message, 15)
        nano.put(controls, 13)
        root.put(nano, 18)
        val gpu = col().apply {
            setPadding(dp(17), dp(18), dp(17), dp(16))
            background = rounded(card)
        }
        val file = ai.fileName()
        gpu.put(text(if (!ai.nano && file != null) "TerraCode  ·  выбран" else "TerraCode", 14, gold, true))
        gpu.put(text("Модель на GPU", 23, white, true), 6)
        gpu.put(text(file ?: "Подойдёт файл GGUF или LiteRT-LM с поддержкой GPU.", 15, muted), 7)
        if (file != null) gpu.put(button("Использовать GPU", ink, gold) {
            ai.select(false)
            dismiss()
        }, 12)
        gpu.put(button("Выбрать модель", gold, ink) {
            // Merely visiting the library must not change an active AICore selection.
            if (!ai.nano) dismiss()
            ai.openLibrary()
        }, 10)
        root.put(gpu, 12)
        root.put(text("Ответы создаются на устройстве. Игра хранит личные разговоры отдельно от общей встречи.", 14, muted), 16)
        if (ai.enabled) checkNano() else {
            message.text = "AICore отключён в TerraCode. Разрешить его для TerraCode и игры?"
            controls.removeAllViews()
            controls.put(button("Разрешить AICore", ink, mint) {
                ai.enable()
                checkNano()
            })
        }
        return ScrollView(context).apply { addView(root, MATCH_PARENT, WRAP_CONTENT) }
    }

    private fun checkNano(download: Boolean = false) {
        close()
        val ticket = version
        controls.removeAllViews()
        message.text = if (download) "Загрузка Gemini Nano…" else "Проверяем AICore…"
        message.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        work = scope.launch {
            val result = try {
                var state = ai.status(download) { bytes ->
                    if (ticket == version) message.text = "Загружено " + bytes / 1_048_576 + " МБ"
                }
                // Returning to a system download only observes it. Never start a second download.
                if (state == FeatureStatus.DOWNLOADING && ticket == version) {
                    message.text = "Android загружает Gemini Nano. Проверю готовность автоматически."
                    controls.put(button("Проверить ещё раз", mint, ink) { checkNano() })
                    var attempts = 0
                    while (state == FeatureStatus.DOWNLOADING && attempts++ < 12) {
                        delay(5_000L)
                        if (ticket != version) return@launch
                        state = ai.status()
                    }
                }
                state
            } catch (e: CancellationException) {
                throw e
            } catch (_: LinkageError) {
                FeatureStatus.UNAVAILABLE
            } catch (_: Exception) {
                null
            }
            ensureActive()
            if (ticket != version) return@launch
            controls.removeAllViews()
            message.text = when (result) {
                FeatureStatus.AVAILABLE -> "Готово. В разговорах реплика появится по мере набора."
                FeatureStatus.DOWNLOADABLE -> "Модель доступна для загрузки."
                FeatureStatus.DOWNLOADING -> "Android загружает модель. Проверь статус чуть позже."
                FeatureStatus.UNAVAILABLE -> "Gemini Nano недоступна на этом устройстве. Можно выбрать модель на GPU."
                else -> if (download) "Не удалось загрузить модель. Проверь подключение и свободное место."
                    else "Нет ответа от AICore. Проверь обновления Android и повтори попытку."
            }
            val action = when (result) {
                FeatureStatus.AVAILABLE -> button("Использовать AICore", ink, mint) { ai.select(true); dismiss() }
                FeatureStatus.DOWNLOADABLE -> button("Загрузить Gemini Nano", ink, mint) { checkNano(true) }
                else -> button("Проверить ещё раз", mint, ink) { checkNano() }
            }
            controls.put(action)
        }
    }
}
