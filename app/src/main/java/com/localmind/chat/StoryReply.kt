package com.localmind.chat

/** Story replies have their own budget. A ceiling is not a request to pad a short line. */
internal object StoryReply {
    private val brief = Regex(
        """(?<![\p{L}\d_])(?:кратко|вкратце|коротко|коротенько|покороче|в (?:двух|2) словах|одним (?:словом|предложением)|одной фразой|только да или нет|без подробностей)(?![\p{L}\d_])""", RegexOption.IGNORE_CASE
    )
    private val detailed = Regex("""(?<![\p{L}\d_])(?:подробн(?:ее|ей|о)|разв[её]рнуто|не (?:очень |слишком )?(?:кратко|коротко|вкратце))(?![\p{L}\d_])""", RegexOption.IGNORE_CASE)

    fun budget(prompt: String): Int =
        if (brief.containsMatchIn(prompt) && !detailed.containsMatchIn(prompt)) 128 else 512

    private val boundary = Regex("""[.!?…]+[»”"')]*?(?=\s|$)""")

    /**
     * The packaged GGUF library has a fixed one-pass output limit and no finish reason.
     * Only try to finish a long, probably clipped line. Never append unanchored output
     * or duplicate the prefix in the user's visible transcript.
     */
    fun finishGguf(prompt: String, reply: String, complete: (String) -> String): String {
        if (budget(prompt) == 128 || reply.length < 300) return reply
        val text = reply.trimEnd()
        val end = boundary.findAll(text).lastOrNull()?.range?.last ?: return reply
        if (end == text.lastIndex) return reply
        val fragment = text.substring(end + 1).trimStart()
        if (fragment.length < 12 || '\n' in fragment) return reply
        val anchor = if (fragment.length <= 60) fragment else fragment.takeLast(60).substringAfter(' ')
        if (anchor.length < 12) return reply
        val more = complete("Фраза оборвалась. Начни с «$anchor» дословно и допиши только это предложение.")
            .trimStart()
        if (!more.startsWith(anchor)) return reply
        val tail = more.drop(anchor.length)
        val stop = boundary.find(tail)?.range?.last ?: return reply
        val ending = tail.take(stop + 1)
        if ('\n' in ending || anchor in ending || ending.length > 240) return reply
        return text + ending
    }
}
