package com.localmind.chat

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message as LiteMessage
import com.google.ai.edge.litertlm.ModelInfo
import com.google.ai.edge.litertlm.MessageCallback
import com.google.mlkit.genai.prompt.*
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

internal class ChatInference private constructor(private val app: Context) {
    companion object {
        private var instance: ChatInference? = null
        @Synchronized fun get(context: Context): ChatInference = instance ?: ChatInference(context.applicationContext).also { instance = it }
    }

    private val prefs = app.getSharedPreferences("models", Context.MODE_PRIVATE)
    init {
        // The browser service can be the first entry point after upgrading.
        LocalModelLibrary(prefs, File(app.filesDir, "models")).migrateLegacySelection()
    }
    private val inferenceWorker = Executors.newSingleThreadExecutor()
    private val inferenceDispatcher = inferenceWorker.asCoroutineDispatcher()
    private val modelLock = Mutex()
    private var engine: Engine? = null
    private val liteConversations = ConversationCache<Conversation>()
    private var loadedPath: String? = null
    private var ggufHandle = 0L
    private var loadedGpuPreference = false
    private var runningOnGpu = false
    private val currentBackend = MutableStateFlow<String?>(null)
    val backendStatus = currentBackend.asStateFlow()

    fun selectedMode(): Mode = if (!prefs.getBoolean("nanoAllowed",true)) Mode.FILE else
        Mode.entries.firstOrNull { it.name == prefs.getString("mode",null) } ?: Mode.NANO

    fun modelFile(): File? = prefs.getString("modelId",null)?.let {
        File(File(app.filesDir,"models"), "$it.${prefs.getString("format","litertlm")}")
    }?.takeIf(File::isFile)

    // Imported models are stored under new immutable IDs at each swap.
    private var metadataPath: String? = null
    private var metadataContext: Int? = null

    @Synchronized private fun fileContextLimit(file: File): Int? {
        if (metadataPath != file.path) {
            metadataContext = try {
                val tokens = if (file.extension == "gguf") Gguf.readContextLimit(file.path.toByteArray())
                    else ModelInfo.from(file.path).use { it.maxContextTokens() }
                tokens.takeIf { it > 0 }
            } catch (_: Exception) {
                null // Some older files have no model-info section.
            } catch (_: LinkageError) {
                null
            }
            metadataPath = file.path
        }
        return metadataContext
    }

    private fun liteConfiguredTokens(file: File): Int? =
        prefs.getInt("galleryContextTokens", 0).takeIf { it > 0 }?.let { configured ->
            fileContextLimit(file)?.let { minOf(it, configured) } ?: configured
        }

    suspend fun promptLimitHint(mode: Mode): String = withContext(Dispatchers.IO) {
        if (mode == Mode.FILE) {
            val file = modelFile() ?: return@withContext "Предел контекста зависит от выбранной модели."
            val tokens = fileContextLimit(file)
            if (file.extension == "gguf") {
                val context = tokens?.toString() ?: "до 2048"
                return@withContext "Контекст GGUF — $context токенов на запрос, историю и ответ. Ответ — до 256 токенов."
            }
            val configured = liteConfiguredTokens(file)
            return@withContext when {
                configured != null -> "Контекст LiteRT — $configured токенов на запрос, историю и ответ."
                tokens != null -> "Предел файла LiteRT — $tokens токенов вместе с историей и ответом."
                else -> "Предел контекста определяет движок LiteRT при обработке запроса."
            }
        }
        val limit = nanoMetadata {
            val client = nanoClient(mode)
            try { client.getTokenLimit() } finally { client.close() }
        }
        if (limit != null && limit > 0) "Контекст AICore — $limit токенов на запрос, историю и ответ."
        else "Предел токенов сообщит AICore, когда модель станет доступна."
    }

    fun nanoClient(mode: Mode): GenerativeModel =
        if (mode == Mode.PREVIEW) {
            Generation.getClient(generationConfig {
                modelConfig = modelConfig {
                    releaseStage = ModelReleaseStage.PREVIEW
                    preference = ModelPreference.FAST
                }
            })
        } else Generation.getClient()

    suspend fun askNano(mode: Mode, session: String, previous: List<Turn>, prompt: String, instruction: String?,
                        shortReply: ReplyObserver? = null): String {
        val client = nanoClient(mode)
        return try {
            if (shortReply != null) client.shortNanoReply(session, previous, prompt, instruction, shortReply)
            else {
                val request = client.nanoRequest(session, previous, prompt, instruction, compact = false)
                client.generateContent(request).candidates.firstOrNull()?.text.orEmpty()
            }
        } finally {
            client.close()
        }
    }

    suspend fun askLocal(previous: List<Turn>, prompt: String, instruction: String?, observer: ReplyObserver? = null,
                         waitForEngine: Boolean = true, requireGpu: Boolean = false): String =
        withContext(inferenceDispatcher) {
            if (waitForEngine) modelLock.lock()
            else check(modelLock.tryLock()) { "Движок занят в LocalMind. Закройте смысловой поиск или дождитесь ответа." }
            try {
                val file = checkNotNull(modelFile()) { "Импортируйте модель" }
                val preferGpu = requireGpu || prefs.getBoolean("preferGpu", true)
                if (loadedPath != file.path || loadedGpuPreference != preferGpu || (requireGpu && !runningOnGpu)) {
                    unload()
                    loadModel(file, preferGpu, requireGpu)
                    loadedPath = file.path
                    loadedGpuPreference = preferGpu
                }
                // After Story explicitly requires GPU. Ordinary chats retain model defaults.
                val story = requireGpu && observer != null
                if (file.extension == "gguf") {
                    val chat = buildList {
                        instruction?.let { add("system" to it) }
                        previous.forEach { add((if (it.user) "user" else "assistant") to it.text) }
                        add("user" to prompt)
                    }
                    val roles = chat.map { it.first.toByteArray() }.toTypedArray()
                    val texts = chat.map { it.second.toByteArray() }.toTypedArray()
                    val reply = (if (observer == null) Gguf.reply(ggufHandle, roles, texts)
                        else Gguf.replyObserved(ggufHandle, roles, texts, observer)).decodeToString()
                    if (!story || !observer.active()) return@withContext reply
                    val completed = StoryReply.finishGguf(prompt, reply) { continuation ->
                        // Use the role, current exchange and a private continuation cue only.
                        val next = chat.filter { it.first == "system" } + listOf(
                            "user" to prompt, "assistant" to reply, "user" to continuation)
                        try {
                            Gguf.replyObserved(ggufHandle, next.map { it.first.toByteArray() }.toTypedArray(),
                                next.map { it.second.toByteArray() }.toTypedArray(),
                                ReplyObserver(observer::active) {}).decodeToString()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            "" // Keep the first pass if the second one does not fit.
                        }
                    }
                    currentCoroutineContext().ensureActive()
                    return@withContext completed
                }
                val runtime = checkNotNull(engine)
                try {
                    liteConversations.reply(previous, prompt, instruction, open = {
                        runtime.createConversation(ConversationConfig(
                            systemInstruction = instruction?.let { Contents.of(it) },
                            initialMessages = previous.map { turn ->
                                if (turn.user) LiteMessage.user(turn.text) else LiteMessage.model(turn.text)
                            }
                        ))
                    }) { conversation ->
                        val answer = if (observer == null) conversation.sendMessage(prompt).toString()
                            else streamLiteReply(conversation, prompt, observer, if (story) StoryReply.budget(prompt) else null)
                        currentCoroutineContext().ensureActive()
                        answer
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    val detail = PromptLimits.liteOverflow(failure.message) ?: throw failure
                    throw IllegalArgumentException(detail, failure)
                }
            } finally { modelLock.unlock() }
        }

    private suspend fun streamLiteReply(conversation: Conversation, prompt: String, observer: ReplyObserver,
                                        outputLimit: Int?): String {
        val chunks = Channel<String>(Channel.UNLIMITED)
        val finished = CompletableDeferred<Unit>()
        conversation.sendMessageAsync(prompt, object : MessageCallback {
            override fun onMessage(message: LiteMessage) { chunks.trySend(message.toString()) }
            override fun onDone() { finished.complete(Unit); chunks.close() }
            override fun onError(throwable: Throwable) { finished.complete(Unit); chunks.close(throwable) }
        }, maxOutputToken = outputLimit)
        try {
            val text = StringBuilder()
            for (chunk in chunks) {
                currentCoroutineContext().ensureActive()
                text.append(chunk)
                observer.show(text.toString())
            }
            return text.toString()
        } finally {
            if (!finished.isCompleted) {
                // Native generation is asynchronous. Let its terminal callback
                // arrive before the cancellation path frees the conversation.
                conversation.cancelProcess()
                withContext(NonCancellable) { finished.await() }
            }
            chunks.cancel()
        }
    }

    private fun loadModel(file: File, preferGpu: Boolean, requireGpu: Boolean) {
        try {
            if (preferGpu) {
                currentBackend.value = "Загружаем модель на GPU…"
                try {
                    initializeModel(file, gpu = true)
                    runningOnGpu = true
                    currentBackend.value = if (file.extension == "gguf") "GPU · Vulkan" else "GPU · LiteRT-LM"
                    return
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (requireGpu) throw e
                    Log.w("LocalMind", "GPU initialization failed. Trying CPU.", e)
                } catch (e: UnsatisfiedLinkError) {
                    if (requireGpu) throw e
                    Log.w("LocalMind", "GPU library unavailable. Trying CPU.", e)
                }
                currentBackend.value = "GPU недоступен для этой модели. Загружаем на CPU…"
            } else {
                currentBackend.value = "Загружаем модель на CPU…"
            }
            initializeModel(file, gpu = false)
            currentBackend.value = if (preferGpu) "CPU · не удалось запустить эту модель на GPU" else "CPU"
        } finally {
            if (engine == null && ggufHandle == 0L) currentBackend.value = null
        }
    }

    private fun initializeModel(file: File, gpu: Boolean) {
        if (file.extension == "gguf") {
            val path = file.path.toByteArray()
            val handle = if (gpu) Gguf.openForGpu(path) else Gguf.open(path)
            check(handle != 0L) { "Не удалось загрузить GGUF. Проверьте архитектуру модели и свободную память." }
            ggufHandle = handle
        } else {
            if (gpu) {
                engine = TerraCodeGpu.load(file, app.cacheDir, liteConfiguredTokens(file))
                return
            }
            val config = EngineConfig(modelPath = file.path, backend = Backend.CPU(),
                maxNumTokens = liteConfiguredTokens(file), cacheDir = app.cacheDir.path)
            engine = Engine(config).apply { initialize() }
        }
    }

    private fun unload() {
        liteConversations.close()
        if (ggufHandle != 0L) { Gguf.close(ggufHandle); ggufHandle = 0 }
        engine?.close()
        engine = null
        loadedPath = null
        runningOnGpu = false
        currentBackend.value = null
    }

    /** Local chat and the embedding engine share a memory budget, including browser requests. */
    suspend fun <T> withSemanticWorkspace(block: suspend () -> T): T = modelLock.withLock {
        withContext(inferenceDispatcher) { unload() }
        block()
    }

    fun release() {
        CoroutineScope(inferenceDispatcher).launch { modelLock.withLock { unload() } }
    }
}
