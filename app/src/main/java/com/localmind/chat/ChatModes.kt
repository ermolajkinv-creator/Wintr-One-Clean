package com.localmind.chat

import java.text.Normalizer
import java.util.Locale

/** id is stored with the chat. The displayed command may change when a custom preset is renamed. */
internal data class ChatMode(val id: String, val title: String, val command: String, val instruction: String)

private val commandToken = Regex("""/[\p{L}\p{N}][\p{L}\p{N}_-]*""")
private val separators = Regex("""[^\p{L}\p{N}_-]+""")

private val builtinModes = builtInPresets.map { preset ->
    val command = when (preset.id) {
        "explain" -> "/study"
        "outline" -> "/plan"
        else -> "/" + preset.id
    }
    ChatMode(preset.id, preset.title, command, preset.instruction)
}

internal fun chatModes(saved: List<ChatRule>): List<ChatMode> {
    val used = builtinModes.mapTo(mutableSetOf("/exit", "/phone", "/ide", "/телефон")) { it.command }
    val commands = saved.sortedBy { it.id }.associate { rule ->
        val slug = Normalizer.normalize(rule.name, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
            .replace(separators, "-").trimStart('-', '_').trimEnd('-').ifEmpty { "preset" }
        var command = "/$slug"
        var suffix = 2
        while (!used.add(command)) command = "/$slug-${suffix++}"
        rule.id to command
    }
    return builtinModes + saved.map { ChatMode(it.id, it.name, commands.getValue(it.id), it.text) }
}

/** Only a standalone slash word is a control. Paths, shell snippets and multiline messages stay intact. */
internal fun modeCommand(text: String): String? {
    val input = text.trim()
    return if (commandToken.matches(input)) input.lowercase(Locale.ROOT) else null
}
