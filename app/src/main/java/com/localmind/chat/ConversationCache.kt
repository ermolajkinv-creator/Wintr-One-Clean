package com.localmind.chat

/** One native conversation per loaded engine. Callers hold the inference mutex. */
internal class ConversationCache<T : AutoCloseable> : AutoCloseable {
    private var conversation: T? = null
    private var history: List<Turn> = emptyList()
    private var rule: String? = null

    suspend fun reply(
        previous: List<Turn>,
        prompt: String,
        instruction: String?,
        open: () -> T,
        send: suspend (T) -> String
    ): String {
        if (previous != history || instruction != rule) close()
        val active = conversation ?: open().also { conversation = it }
        try {
            val answer = send(active)
            // A truncated history window, edited message, or externally supplied
            // transcript must be rebuilt exactly on the next request.
            history = previous + listOf(Turn(true, prompt), Turn(false, answer))
            rule = instruction
            return answer
        } catch (failure: Throwable) {
            // LiteRT cancellation does not roll back its native conversation.
            // Discard partial KV and preserve the original error for the caller.
            try {
                close()
            } catch (closeFailure: Exception) {
                failure.addSuppressed(closeFailure)
            }
            throw failure
        }
    }

    override fun close() {
        val active = conversation
        conversation = null
        history = emptyList()
        rule = null
        active?.close()
    }
}
