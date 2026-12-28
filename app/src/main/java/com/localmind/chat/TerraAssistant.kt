package com.localmind.chat

import android.content.Context
import android.content.Intent
import com.google.mlkit.genai.common.FeatureStatus
import kotlinx.coroutines.*
import java.util.UUID

/** One explicit request. No chat memory, web search, MCP, or previous tool results. */
internal class TerraAssistant(private val context: Context) {
    private val engine by lazy { ChatInference.get(context) }
    val ready get() = engine.selectedMode() != Mode.FILE || engine.modelFile() != null
    val label: String get() = when (val mode = engine.selectedMode()) {
        Mode.FILE -> if (ready) context.getSharedPreferences("models", 0)
            .getString("modelName", null) ?: "Локальная модель" else "Выбрать модель"
        else -> mode.title
    }

    fun openLibrary() {
        context.startActivity(Intent(context, MainActivity::class.java)
            .setAction("com.localmind.chat.PICK_FOR_TOOL").putExtra("showLibrary", true))
    }

    suspend fun ask(instruction: String, question: String): String = withContext(Dispatchers.IO) {
        val scope = currentCoroutineContext()
        val mode = engine.selectedMode()
        val result = try {
            if (mode == Mode.FILE) {
                check(ready) { "Выбери модель в TerraCode." }
                engine.askLocal(emptyList(), question, instruction, ReplyObserver({ scope.isActive }, {}),
                    waitForEngine = false)
            } else {
                val nano = engine.nanoClient(mode)
                val status = try { withTimeoutOrNull(20_000L) { nano.checkStatus() } } finally { nano.close() }
                check(status == FeatureStatus.AVAILABLE) {
                    if (status == FeatureStatus.DOWNLOADABLE) "Загрузи Gemini Nano в меню модели TerraCode."
                    else "AICore недоступен. Попробуй выбрать локальную модель в TerraCode."
                }
                check(mode == engine.selectedMode()) { "Модель изменилась. Повтори запрос." }
                engine.askNano(mode, UUID.randomUUID().toString(), emptyList(), question, instruction)
            }
        } catch (_: LinkageError) {
            error("Не удалось запустить эту модель на устройстве.")
        }
        scope.ensureActive()
        result.trim().also { check(it.isNotBlank()) { "Нет ответа от модели. Попробуй уточнить запрос." } }
    }
}

internal fun openTerraTool(context: Context, tool: String, text: String = "") {
    val target = when (tool) {
        "IDE" -> IdeActivity::class.java
        "Телефон" -> PhoneActivity::class.java
        else -> return
    }
    context.startActivity(Intent(context, target).putExtra("prompt", text.take(60000)))
}
