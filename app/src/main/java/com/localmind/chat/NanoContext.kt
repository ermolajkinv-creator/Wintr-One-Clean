package com.localmind.chat

import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.common.StreamingCallback
import com.google.mlkit.genai.prompt.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** Feature discovery and token accounting are optional on older AICore builds. */
internal suspend fun <T> nanoMetadata(read: suspend () -> T): T? = try {
    withTimeoutOrNull(4_000L) { read() }
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
} catch (_: LinkageError) {
    null
}

/** In a story, reserve room for a complete line, keeping the latest exchanges whenever possible.
 * Ordinary TerraCode requests keep their full history and the SDK's default output limit. */
internal suspend fun GenerativeModel.nanoRequest(
    session: String, previous: List<Turn>, prompt: String, instruction: String?, compact: Boolean
): GenerateContentRequest {
    val rule = instruction?.takeIf { nanoMetadata { Feature.SYSTEM_PROMPT in getAvailableFeatures() } == true }
    val input = if (instruction != null && rule == null)
        "Правила чата:\n$instruction\n\nСообщение:\n$prompt" else prompt
    val contents = (previous + Turn(true, input)).map { turn ->
        Content.Builder()
            .setRole(if (turn.user) Content.Role.USER else Content.Role.MODEL)
            .addPart(TextPart(turn.text))
            .build()
    }
    val limit = nanoMetadata { getTokenLimit() }?.takeIf { it > 0 }
    val budget = if (compact) StoryReply.budget(prompt) else null
    var start = 0
    while (true) {
        val builder = GenerateContentRequest.Builder(contents.subList(start, contents.size)).apply {
            rule?.let { systemInstruction = SystemInstruction(it) }
            sessionId = session
            if (budget != null) maxOutputTokens = budget
        }
        val request = builder.build()
        if (limit == null) return request
        val used = nanoMetadata { countTokens(request).totalTokens }?.takeIf { it > 0 } ?: return request
        if (budget != null && limit - used < budget / 2 && start + 2 <= previous.size) {
            start += 2
            continue
        }
        if (compact) check(limit - used >= 32) { "Реплика не помещается в контекст Gemini Nano. Попробуй написать короче или выбери GPU." }
        val remaining = PromptLimits.remainingForReply(used, limit)
        if (request.maxOutputTokens <= remaining) return request
        builder.maxOutputTokens = remaining
        return builder.build()
    }
}

/** Only visible text deltas reach the conversation. The caller saves the final candidate. */
internal suspend fun GenerativeModel.shortNanoReply(
    session: String, previous: List<Turn>, prompt: String, instruction: String?, observer: ReplyObserver
): String {
    val shown = StringBuilder()
    val stream = object : StreamingCallback {
        @Synchronized override fun onNewText(text: String) {
            if (observer.active()) observer.show(shown.append(text).toString())
        }
    }
    var history = previous
    while (true) {
        val request = nanoRequest(session, history, prompt, instruction, compact = true)
        check(observer.active()) { "Выбор модели изменился. Повтори запрос." }
        try {
            return generateContent(request, stream).candidates.firstOrNull()?.text.orEmpty()
        } catch (e: GenAiException) {
            val message = when (e.errorCode) {
                GenAiException.ErrorCode.REQUEST_TOO_LARGE, GenAiException.ErrorCode.MAX_TURNS_EXCEEDED -> {
                    // Older models may reject a request despite not exposing countTokens.
                    if (history.isNotEmpty() && shown.isEmpty()) {
                        history = emptyList()
                        continue
                    }
                    "Контекст Gemini Nano заполнен. Сократи реплику или выбери GPU."
                }
                GenAiException.ErrorCode.BUSY -> "Gemini Nano занята. Повтори запрос через несколько секунд."
                GenAiException.ErrorCode.PER_APP_BATTERY_USE_QUOTA_EXCEEDED -> "Android временно ограничил работу Gemini Nano. Попробуй позже."
                GenAiException.ErrorCode.BACKGROUND_USE_BLOCKED -> "Оставь игру открытой и отправь реплику снова."
                GenAiException.ErrorCode.NEEDS_SYSTEM_UPDATE, GenAiException.ErrorCode.AICORE_INCOMPATIBLE ->
                    "Обнови Android и AICore или выбери GPU."
                else -> throw e
            }
            throw IllegalStateException(message, e)
        }
    }
}
