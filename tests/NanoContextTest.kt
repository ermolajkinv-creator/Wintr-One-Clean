package com.localmind.chat

import com.google.mlkit.genai.common.StreamingCallback
import com.google.mlkit.genai.prompt.*
import java.lang.reflect.Proxy
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

// JVM contract check with the app's ML Kit and coroutines dependencies. No AICore device required.
fun main() = runBlocking {
    var features: () -> List<Int> = { listOf(Feature.SYSTEM_PROMPT) }
    var tokenLimit = 560
    var count = true
    val cancelled = CancellationException("Stop generation")
    val type = GenerativeModel::class.java
    val client = Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, args ->
        when (method.name) {
            "getAvailableFeatures" -> features()
            "getTokenLimit" -> tokenLimit
            "countTokens" -> {
                check(count)
                CountTokensResponse((args.first() as GenerateContentRequest).contents.size * 100)
            }
            "generateContent" -> {
                val stream = args[1] as StreamingCallback
                stream.onNewText("Первый")
                stream.onNewThought("Скрыто")
                stream.onNewText(" дубль")
                throw cancelled
            }
            else -> error(method.name)
        }
    } as GenerativeModel
    val log = listOf(Turn(true, "1"), Turn(false, "2"), Turn(true, "3"), Turn(false, "4"))
    val session = UUID.randomUUID().toString()
    val instruction = "Ты Юна. Покажи плёнку."
    val question = "Аки здесь?"
    suspend fun ask(compact: Boolean = true) = client.nanoRequest(session, log, question, instruction, compact)
    fun GenerateContentRequest.lines() = contents.map { (it.parts.single() as TextPart).textString }
    val trimmed = ask()
    check(trimmed.sessionId == session && trimmed.systemInstruction?.textString == instruction)
    check(trimmed.lines() == listOf("3", "4", question) && trimmed.maxOutputTokens == 260)
    check(trimmed.contents.map { it.role } == listOf(Content.Role.USER, Content.Role.MODEL, Content.Role.USER))
    // Preserve full history in ordinary TerraCode conversations.
    val ordinary = ask(false)
    check(ordinary.contents.size == 5 && ordinary.maxOutputTokens == GenerateContentRequest.Builder(ordinary.contents).build().maxOutputTokens.coerceAtMost(60))
    tokenLimit = 1600
    check(ask().maxOutputTokens == 512 && ask().contents.size == 5)
    val brief = client.nanoRequest(session, log, "Ответь кратко. Аки здесь?", instruction, compact = true)
    check(brief.maxOutputTokens == 128 && brief.contents.size == 5)
    check(StoryReply.budget("В двух словах, ты где?") == 128)
    check(StoryReply.budget("Не коротко, расскажи подробнее.") == 512)
    val clipped = "Свет в окне гаснет. ".repeat(18) + "Я слышу в трубке"
    val result = StoryReply.finishGguf(question, clipped) {
        check("Я слышу в трубке" in it)
        "Я слышу в трубке знакомый голос. А потом ещё что-то."
    }
    check(result == clipped + " знакомый голос.")
    check(StoryReply.finishGguf(question, clipped) { "Вот продолжение." } == clipped)
    check(StoryReply.finishGguf("Одной фразой", clipped) { error("unexpected retry") } == clipped)
    check(StoryReply.finishGguf(question, result) { error("already complete") } == result)
    check(StoryReply.finishGguf(question, "До встречи") { error("too short to retry") } == "До встречи")
    tokenLimit = 200
    features = { emptyList() }
    val short = ask()
    check(short.maxOutputTokens == 100 && short.systemInstruction == null)
    val line = short.lines().single()
    check(line.contains(instruction) && line.endsWith(question))
    tokenLimit = 100
    check(runCatching { ask() }.exceptionOrNull() is IllegalStateException)
    features = { error("Unavailable") }
    count = false
    val legacy = ask()
    check(legacy.contents.size == 5 && legacy.lines().last() == line)
    val partials = mutableListOf<String>()
    val ex = runCatching {
        client.shortNanoReply(session, log, question, instruction, ReplyObserver({ true }, partials::add))
    }.exceptionOrNull()
    check(ex === cancelled && partials == listOf("Первый", "Первый дубль"))
    features = { throw cancelled }
    check(runCatching { ask() }.exceptionOrNull() === cancelled)
    println("PASS Nano role fallback, retained pairs, reply budgets, GGUF completion, visible deltas and cancellation")
}
