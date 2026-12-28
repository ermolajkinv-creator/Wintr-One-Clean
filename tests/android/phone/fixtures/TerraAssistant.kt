package com.localmind.chat
internal class TerraAssistant(context: android.content.Context) {
    companion object {
        @JvmField var answer="NONE"
        @JvmField var calls=0
    }
    val ready=true
    val label="Gemini Nano"
    suspend fun ask(instruction:String, question:String):String {calls++; return answer}
    fun openLibrary() {}
}
