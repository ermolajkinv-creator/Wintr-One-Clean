package com.localmind.chat

import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import android.util.Base64
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import kotlin.coroutines.CoroutineContext

private const val ARM_TIMEOUT_MS = 5 * 60_000L
private const val IDLE_TIMEOUT_MS = 60_000L
private const val ENCODE_FLAGS = Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP

/** A write-only pipe for one user-initiated transfer. No request path is mapped to a file. */
internal object GalleryUsbReceive {
    private class Session(val destination: File, val expectedName: String?, val expectedSize: Long?) {
        val token = UUID.randomUUID().toString()
        val expires = SystemClock.elapsedRealtime() + ARM_TIMEOUT_MS
        val opened = CompletableDeferred<Unit>()
        var name: String? = null
        var size = 0L
        var readEnd: ParcelFileDescriptor? = null
    }
    private var active: Session? = null
    private var visible = false

    @Synchronized fun setVisible(value: Boolean) {
        visible = value
        if (!value) disarmWaiting()
    }

    @Synchronized fun disarmWaiting() {
        active?.takeIf { it.readEnd == null }?.let {
            active = null
            it.opened.cancel()
        }
    }

    private fun waiting(): Session? = active?.takeIf {
        visible && it.readEnd == null && SystemClock.elapsedRealtime() < it.expires
    }

    @Synchronized fun describe(): Bundle = Bundle().apply {
        waiting()?.let {
            putString("session", it.token)
            it.expectedName?.let { name -> putString("file", Base64.encodeToString(name.toByteArray(), ENCODE_FLAGS)) }
            it.expectedSize?.let { size -> putLong("bytes", size) }
        }
    }

    @Synchronized fun offer(token: String?, encodedName: String?, bytes: Long): Bundle {
        val live = waiting()?.takeIf { it.token == token && it.name == null }
            ?: throw IllegalStateException("Нет действующего запроса на приём")
        require(encodedName != null && encodedName.length in 1..512)
        val name = String(Base64.decode(encodedName, ENCODE_FLAGS), Charsets.UTF_8)
        require(name.isNotEmpty() && name.none { it.isISOControl() || it == '/' || it == '\\' }) { "Некорректное имя файла" }
        require(bytes > 8 && isGalleryFileMatch(name, bytes, live.expectedName, live.expectedSize)) { "Модель не соответствует запросу" }
        require(bytes <= live.destination.parentFile!!.usableSpace) { "Недостаточно места для модели" }
        live.name = name
        live.size = bytes
        return Bundle().apply { putBoolean("ready", true) }
    }

    @Synchronized fun open(uri: Uri, mode: String): ParcelFileDescriptor {
        val live = waiting()?.takeIf { it.name != null && uri.pathSegments == listOf(it.token) }
        if (live == null || mode != "w") throw FileNotFoundException("Запрос на передачу закрыт")
        val pipe = ParcelFileDescriptor.createReliablePipe()
        live.readEnd = pipe[0]
        live.opened.complete(Unit)
        return pipe[1]
    }

    /** Caller runs this in its cancellable import transaction on Dispatchers.IO. */
    suspend fun into(destination: File, expectedName: String?, expectedSize: Long?,
                     progress: suspend (Long, Long) -> Unit): String {
        val live = Session(destination, expectedName, expectedSize)
        synchronized(this) {
            check(visible && active == null) { "Откройте LocalMind и запустите приём по USB ещё раз." }
            active = live
        }
        try {
            if (withTimeoutOrNull(ARM_TIMEOUT_MS) { live.opened.await() } == null) {
                throw IOException("Время ожидания передачи истекло")
            }
            val name = checkNotNull(live.name)
            val fd = checkNotNull(live.readEnd)
            val coroutine = currentCoroutineContext()
            val stream = InterruptiblePipe(fd, coroutine)
            stream.use {
                var lastUpdate = 0L
                val count = copyLocalModel(it, destination, name) { total ->
                    require(total <= live.size) { "Передано больше байтов, чем заявлено" }
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastUpdate >= 400) {
                        progress(total, live.size)
                        lastUpdate = now
                    }
                }
                check(count == live.size) { "Передан неполный файл модели" }
            }
            return name
        } finally {
            synchronized(this) {
                if (active === live) active = null
                live.readEnd?.close()
            }
        }
    }
}

/** A disconnected or silent sender must never hold the model import lock indefinitely. */
private class InterruptiblePipe(fd: ParcelFileDescriptor, private val coroutine: CoroutineContext) : InputStream() {
    private val input = ParcelFileDescriptor.AutoCloseInputStream(fd)
    private val watched = arrayOf(StructPollfd().apply {
        this.fd = fd.fileDescriptor
        events = OsConstants.POLLIN.toShort()
    })
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        val deadline = SystemClock.elapsedRealtime() + IDLE_TIMEOUT_MS
        while (true) {
            coroutine.ensureActive()
            if (Os.poll(watched, 400) > 0) return input.read(buffer, offset, length)
            if (SystemClock.elapsedRealtime() >= deadline) throw IOException("Передача по USB прервана")
        }
    }
    override fun read(): Int {
        val byte = ByteArray(1)
        return if (read(byte, 0, 1) < 0) -1 else byte[0].toInt() and 255
    }
    override fun close() = input.close()
}
