package com.localmind.chat

internal object PromptLimits {
    fun remainingForReply(input: Int, context: Int): Int {
        require(input < context) { overflow(input, context) }
        return context - input
    }

    private fun overflow(input: Int, context: Int): String =
        "Запрос с историей и инструкциями занимает $input токенов. " +
            "Контекст — $context на запрос и ответ. Сократите текст или начните новый чат."

    // The pinned LiteRT runtime counts after applying its model-specific conversation template.
    private val liteTokenOverflow = Regex(
        """Exceeding the maximum number of tokens allowed:\s*(\d+)\s*>=?\s*(\d+)""",
        RegexOption.IGNORE_CASE
    )

    fun liteOverflow(message: String?): String? {
        val values = liteTokenOverflow.find(message ?: return null)?.groupValues ?: return null
        val used = values[1].toIntOrNull() ?: return null
        val limit = values[2].toIntOrNull() ?: return null
        return overflow(used, limit)
    }
}
