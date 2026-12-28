package com.localmind.chat

import android.content.Context

/** Only the model boundary is replaced. Responses are intentionally deterministic. */
internal class TerraAssistant(context: Context) {
    companion object {
        @JvmField var answer = ""
        @JvmField var lastQuestion = ""
        @JvmField var calls = 0
    }

    val ready = true
    val label = "Тестовая модель"
    fun openLibrary(): Unit = error("Unexpected library launch")

    suspend fun ask(instruction: String, question: String): String {
        check(instruction.isNotBlank())
        calls++
        lastQuestion = question
        return answer
    }
}
