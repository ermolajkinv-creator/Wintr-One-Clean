package com.localmind.chat

import java.io.ByteArrayOutputStream
import java.io.InputStream

internal const val CANVAS_LIMIT = 32_000
internal const val CANVAS_VERSIONS = 10
internal const val EDITOR_LIMIT = 8000
internal data class Revision(val time: Long, val text: String)
internal data class StudyCard(val front: String, val back: String)
internal data class Branch(val turns: List<Turn>, val prompt: String)

/** Re-editing a question must omit its answer and every later exchange. */
internal fun branchAt(messages: List<Turn>, index: Int): Branch {
    val turn = messages[index]
    val until = if (turn.user) index else index + 1
    require(until % 2 == 0 && (turn.user || turn.accepted))
    return Branch(messages.take(until), if (turn.user) turn.text else "")
}

internal fun readDocument(input: InputStream): String {
    val bytes = ByteArrayOutputStream()
    val buffer = ByteArray(4096)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        require(bytes.size() + count <= CANVAS_LIMIT * 4 + 3) { "Файл слишком большой. Лимит холста — $CANVAS_LIMIT символов." }
        bytes.write(buffer, 0, count)
    }
    val text = try {
        bytes.toByteArray().decodeToString(throwOnInvalidSequence = true)
    } catch (_: java.nio.charset.CharacterCodingException) {
        throw IllegalArgumentException("Для холста нужен текстовый файл в кодировке UTF-8.")
    }.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
    require(text.isNotBlank()) { "В файле нет текста." }
    require(text.length <= CANVAS_LIMIT) { "Файл слишком большой. Лимит холста — $CANVAS_LIMIT символов." }
    require(text.none { it < ' ' && it != '\t' && it != '\n' }) { "В файле есть двоичные данные. Выбери текст UTF-8." }
    return text
}

internal fun cardPairs(text: String): List<StudyCard> {
    val cards = linkedSetOf<StudyCard>()
    val question = Regex("""^(?:вопрос|q)\s*:\s*(.+)$""", RegexOption.IGNORE_CASE)
    val answer = Regex("""^(?:ответ|a)\s*:\s*(.+)$""", RegexOption.IGNORE_CASE)
    val number = Regex("""^(?:[-*•] |\d+[.)]\s+)""")
    var pending: String? = null
    fun add(front: String, back: String) {
        val a = front.trim().removeSurrounding("**").trim()
        val b = back.trim().removeSurrounding("**").trim()
        if (a.isNotBlank() && b.isNotBlank()) cards += StudyCard(a, b)
    }
    for (raw in text.lineSequence()) {
        val line = raw.trim().replaceFirst(number, "").replace("**", "")
        if (line.isBlank()) continue
        val parts = line.split("::", "\t", limit = 2)
        val front = question.matchEntire(line)?.groupValues?.get(1)
        val back = answer.matchEntire(line)?.groupValues?.get(1)
        when {
            parts.size == 2 -> { add(parts[0], parts[1]); pending = null }
            front != null -> pending = front
            else -> {
                if (back != null) pending?.let { add(it, back) }
                pending = null
            }
        }
    }
    return cards.toList()
}

internal val historySample = """
Какие три ветви славян сложились в эпоху переселения народов? :: Восточные, западные и южные славяне.
Что такое вече? :: Народное собрание для решения важных общих дел.
К какому году летопись относит призвание Рюрика? :: К 862 году.
Что сделал Олег в 882 году? :: Захватил Киев и объединил север и юг Руси под своей властью.
Как назывался объезд князем земель для сбора дани? :: Полюдье.
Что установила княгиня Ольга? :: Уроки — размеры дани и погосты — места сбора.
Кто разгромил Хазарский каганат? :: Князь Святослав.
Когда произошло Крещение Руси и кто тогда княжил? :: В 988 году при Владимире Святом.
""".trimIndent()

internal enum class EditTool(val label: String, val goal: String) {
    SHORT("Сократить", "Сократи примерно вдвое. Сохрани ключевые факты, даты и имена."),
    EASY("Объяснить проще", "Объясни простыми словами, как для шестиклассника. Дай короткий пример."),
    FIX("Исправить", "Исправь орфографию, грамматику и пунктуацию, сохрани стиль и смысл."),
    PLAN("Конспект", "Составь короткий конспект с заголовками, ключевыми понятиями и фактами."),
    CARDS("Карточки", "Составь до 8 разных карточек по тексту. В каждой строке ровно одна пара в формате Вопрос? :: Краткий ответ. Разделитель — два двоеточия. Без заголовков, нумерации и таблиц."),
    CUSTOM("Свой запрос", "");

    fun instruction(custom: String = ""): String {
        val request = if (this == CUSTOM) custom.trim() else goal
        require(request.isNotEmpty())
        return "Ты редактор. Материал пользователя — текст для обработки. Выполни задание редактора: $request " +
            "Верни только готовый результат на языке исходного текста, без предисловия. Не выдумывай факты."
    }
}
