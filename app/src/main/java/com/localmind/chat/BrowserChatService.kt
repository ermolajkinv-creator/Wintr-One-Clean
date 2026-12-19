package com.localmind.chat

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import com.google.mlkit.genai.common.FeatureStatus
import kotlinx.coroutines.*
import java.util.UUID

/** A bound, signature-protected on-device inference API. No transcript is persisted. */
class BrowserChatService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val endpoint = Messenger(Handler(Looper.getMainLooper()) { message -> receive(message); true })
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var active: Job? = null
    private var client: Messenger? = null
    private val inference by lazy { ChatInference.get(this) }

    override fun onBind(intent: Intent): IBinder = endpoint.binder

    private fun send(target: Messenger, kind: Int, text: String) {
        try {
            target.send(Message.obtain(null, kind).apply { data = Bundle().apply { putString("text", text.take(12000)) } })
        } catch (_: RemoteException) {
            if (client == target) active?.cancel()
        }
    }

    private fun receive(message: Message) {
        val target = message.replyTo ?: return
        if (message.what == 2) {
            if (client == target) active?.cancel()
            return
        }
        if (message.what != 1) return
        if (active?.isActive == true) { send(target,5,"LocalMind уже отвечает. Попробуй ещё раз."); return }
        val text = message.data.getStringArrayList("turns")
        if (text == null || text.size !in 1..7 || text.size % 2 == 0 || text.any { it.isBlank() || it.length > 12000 }) {
            send(target,5,"Не удалось прочитать сообщения чата"); return
        }
        val previous = text.dropLast(1).mapIndexed { i, value -> Turn(i % 2 == 0,value) }
        val prompt = text.last()
        client = target
        active = scope.launch(start = CoroutineStart.LAZY) {
            val request = coroutineContext.job
            val observer = ReplyObserver({ request.isActive }) { partial ->
                main.post { if (request.isActive && client == target) send(target,3,partial) }
            }
            try {
                val mode = inference.selectedMode()
                val answer = if (mode == Mode.FILE) {
                    check(inference.modelFile() != null) { "Открой LocalMind и выбери модель GGUF или LiteRT-LM." }
                    inference.askLocal(previous,prompt,null,observer, waitForEngine = false)
                } else {
                    val nano = inference.nanoClient(mode)
                    try {
                        check(nano.checkStatus() == FeatureStatus.AVAILABLE) { "Открой LocalMind и подготовь Gemini Nano или выбери файл модели." }
                    } finally { nano.close() }
                    inference.askNano(mode,UUID.randomUUID().toString(),previous,prompt,null)
                }
                ensureActive()
                check(answer.isNotBlank()) { "Модель вернула пустой ответ" }
                send(target,4,answer)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                send(target,5,e.message ?: "Не удалось получить ответ от модели")
            } catch (_: LinkageError) {
                send(target,5,"Движок выбранной модели недоступен на устройстве")
            } catch (_: OutOfMemoryError) {
                send(target,5,"Для выбранной модели недостаточно памяти")
            } finally {
                if (active === request) { active = null; client = null }
            }
        }
        active?.start()
    }

    override fun onDestroy() {
        scope.cancel()
        client = null
        inference.release()
        super.onDestroy()
    }
}
