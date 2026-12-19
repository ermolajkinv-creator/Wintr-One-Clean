package com.localmind.chat

internal object Gguf {
    init { System.loadLibrary("localmind_gguf") }
    external fun readContextLimit(path: ByteArray): Int
    external fun open(path: ByteArray): Long
    external fun openForGpu(path: ByteArray): Long
    external fun close(handle: Long)
    external fun replyObserved(handle: Long, roles: Array<ByteArray>, messages: Array<ByteArray>, observer: ReplyObserver): ByteArray
    external fun reply(handle: Long, roles: Array<ByteArray>, messages: Array<ByteArray>): ByteArray
}

internal class ReplyObserver(private val alive: () -> Boolean, private val partial: (String) -> Unit) {
    fun active(): Boolean = alive()
    fun show(text: String) = partial(text)
    fun update(bytes: ByteArray) = partial(bytes.decodeToString().trimEnd('�'))
}
