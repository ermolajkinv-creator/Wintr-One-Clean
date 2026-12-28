package com.localmind.chat

import android.content.SharedPreferences
import android.database.sqlite.SQLiteException
import android.os.SystemClock
import android.widget.Toast
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.*
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

internal enum class Mode(val title: String) {
    NANO("Gemini Nano · AICore"),
    PREVIEW("Gemini Nano · Preview"),
    FILE("Локальная модель")
}

internal data class Turn(
    val user: Boolean, val text: String, val detail: String = "",
    val sources: List<WebSource> = emptyList(), val accepted: Boolean = true
)

class MainActivity : ComponentActivity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs by lazy { getSharedPreferences("models", MODE_PRIVATE) }
    private val rules by lazy { ChatRules(getSharedPreferences("chat_rules", MODE_PRIVATE)) }
    private var activeRuleId by mutableStateOf<String?>(null)
    private val activeRule: ChatRule? get() = rules.saved.find { it.id == activeRuleId }
    private val inference by lazy { ChatInference.get(this) }
    private var style by mutableStateOf("Material You")
    private var nanoAllowed by mutableStateOf(true)
    private var preferGpu by mutableStateOf(true)
    private val backendPreferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { settings, key ->
        if (key == "preferGpu" || key == null) preferGpu = settings.getBoolean("preferGpu", true)
    }
    private val modelDir by lazy { File(filesDir, "models").apply { mkdirs() } }
    private val library by lazy { LocalModelLibrary(prefs, modelDir) }
    private var storedModels by mutableStateOf<List<StoredModel>>(emptyList())
    private var selectedModelId by mutableStateOf<String?>(null)
    private var galleryTasks by mutableStateOf(GalleryCatalog.tasks)
    private var gallerySource by mutableStateOf<String?>(null)
    private var refreshingCatalog by mutableStateOf(false)
    private var transferJob by mutableStateOf<Job?>(null)
    private var showGallery by mutableStateOf(false)
    private var batchResult by mutableStateOf<String?>(null)
    private var showSemantic by mutableStateOf(false)
    private var semanticModel by mutableStateOf<StoredModel?>(null)
    private var galleryTarget by mutableStateOf<GalleryModel?>(null)
    private var autoHandoffTask by mutableStateOf<String?>(null)
    private var pickedFor: GalleryModel? = null
    private var pickSemantic = false
    private val archive by lazy { ChatArchive.get(this) }
    private var chatId by mutableStateOf(UUID.randomUUID().toString())
    private var chatList by mutableStateOf<List<ChatEntry>>(emptyList())
    private var loadingChat by mutableStateOf(false)
    private var chatLoadVersion = 0L
    private var listVersion = 0L
    private var lastArchiveWarning = -10_000L
    private var replyJob by mutableStateOf<Job?>(null)
    private var searchEnabled by mutableStateOf(false)
    private var memory by mutableStateOf("")
    private var useMemory by mutableStateOf(false)
    private var searxUrl by mutableStateOf("")
    private val templates by lazy { ChatRules.templates(this) }

    private val availableChatModes by derivedStateOf { chatModes(templates.saved) }
    private var activeChatModeId by mutableStateOf<String?>(null)
    private val activeChatMode: ChatMode? get() = availableChatModes.firstOrNull { it.id == activeChatModeId }

    private var sessionId = UUID.randomUUID().toString()
    private var mode by mutableStateOf(Mode.NANO)
    private var busy by mutableStateOf(false)
    private var nanoStatus by mutableStateOf(FeatureStatus.UNAVAILABLE)
    private var status by mutableStateOf("")
    private var draft by mutableStateOf("")
    private var localReady by mutableStateOf(false)
    private val messages = mutableStateListOf<Turn>()

    private var showModelImport by mutableStateOf(false)
    private var pendingSharedModel by mutableStateOf<Uri?>(null)

    private val filePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val selected = pickedFor
        pickedFor = null
        val semantic = pickSemantic
        pickSemantic = false
        if (uri != null) {
            closeModelPanels()
            importModel(uri, selected, requireEmbedding = semantic)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        library.migrateLegacySelection()
        mode = Mode.entries.firstOrNull { it.name == prefs.getString("mode", null) } ?: Mode.NANO
        nanoAllowed = prefs.getBoolean("nanoAllowed", true)
        prefs.registerOnSharedPreferenceChangeListener(backendPreferenceListener)
        preferGpu = prefs.getBoolean("preferGpu", true)
        style = prefs.getString("style", "Material You") ?: "Material You"
        deleteSharedPreferences("avatar_character") // Retire the separate portrait profile from version 1.10.0.
        if (intent.action == "com.localmind.chat.COMPOSE") {
            mode = if (intent.getStringExtra("backend") == "nano" && nanoAllowed) Mode.NANO else Mode.FILE
            style = intent.getStringExtra("style")?.takeIf { it in listOf("Material You","Liquid Glass","Fluent") } ?: style
        }
        pendingSharedModel = if (savedInstanceState == null) sharedModelUri(intent)
            else savedInstanceState.getString("pendingSharedModel")?.let(Uri::parse)
        if (!nanoAllowed) mode = Mode.FILE
        activeRuleId = savedInstanceState?.getString("activeRuleId")
        draft = savedInstanceState?.getString("draft") ?: if (intent.action == "com.localmind.chat.COMPOSE") {
            val shared = intent.getStringExtra(android.content.Intent.EXTRA_TEXT).orEmpty()
            if (shared.length <= 64_000) shared else {
                toast("Текст из другого приложения слишком большой. Вставь его по частям.")
                ""
            }
        } else ""
        selectedModelId = prefs.getString("modelId", null)
        showGallery = savedInstanceState?.getBoolean("showGallery") == true
        showSemantic = savedInstanceState?.getBoolean("showSemantic") == true
        if (showSemantic) semanticModel = library.selectedSemantic()
        showModelImport = savedInstanceState?.getBoolean("showImport") == true
        if (savedInstanceState != null && (showGallery || showModelImport || savedInstanceState.containsKey("pickedFor"))) {
            galleryTasks = cachedGalleryCatalog(this) ?: GalleryCatalog.tasks
            gallerySource = galleryCatalogSource(this)
            storedModels = library.list()
            val models = galleryTasks.flatMap { it.models }
            galleryTarget = models.find { it.name == savedInstanceState.getString("galleryTarget") }
            pickedFor = models.find { it.name == savedInstanceState.getString("pickedFor") }
        }
        autoHandoffTask = savedInstanceState?.getString("handoffTask")
        pickSemantic = savedInstanceState?.getBoolean("pickSemantic") == true
        memory = prefs.getString("userMemory", "").orEmpty()
        useMemory = prefs.getBoolean("useMemory", false)
        searxUrl = prefs.getString("searxUrl", "").orEmpty()
        val normalLaunch = intent.action == null || intent.action == android.content.Intent.ACTION_MAIN
        val restoreId = savedInstanceState?.getString("chatId")
            ?: if (normalLaunch) prefs.getString("lastChat", null) else null
        if (restoreId != null) openChat(restoreId, keepDraft = true)
        else scope.launch { refreshChatList() }
        val lightBars = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, 0xFFE5E5E7.toInt())
        enableEdgeToEdge(statusBarStyle = lightBars, navigationBarStyle = lightBars)
        updateMode()
        if (savedInstanceState == null && intent.getBooleanExtra("showLibrary", false)) openLibrary()
        if (intent.getBooleanExtra("showE4B", false) && savedInstanceState == null) {
            discoverModel(GalleryCatalog.tasks.flatMap { it.models }.find { it.name=="Gemma-4-E4B-it" },null)
        }
        setContent {
            val backendStatus by inference.backendStatus.collectAsState()
            val budgetHint by produceState<String?>(null, mode, selectedModelId, nanoStatus, localReady) {
                value = null
                if ((mode == Mode.FILE && localReady) || (mode != Mode.FILE && nanoStatus == FeatureStatus.AVAILABLE)) {
                    value = try {
                        withContext(Dispatchers.IO) { inference.promptLimitHint(mode) }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                }
            }
            LocalMindScreen(
                style = style,
                onStyle = { style = it; prefs.edit().putString("style", it).apply() },
                nanoAllowed = nanoAllowed,
                onNanoAllowed = { enabled ->
                    nanoAllowed = enabled
                    prefs.edit().putBoolean("nanoAllowed", enabled).apply()
                    if (!enabled) selectMode(Mode.FILE)
                },
                mode = mode,
                status = status,
                preferGpu = preferGpu,
                backendStatus = backendStatus,
                hasLocalModel = localReady,
                onPreferGpu = ::selectLocalBackend,
                busy = busy || loadingChat,
                generating = replyJob != null,
                searchEnabled = searchEnabled,
                onSearchToggle = { searchEnabled = !searchEnabled },
                chats = chatList,
                currentChatId = chatId,
                onOpenChat = { openChat(it) },
                onRenameChat = { id, title -> scope.launch {
                    withArchive { archive.rename(id, title) }
                    refreshChatList()
                } },
                onDeleteChat = ::deleteChat,
                onBranch = ::branch,
                writing = WritingActions(
                    ready = !busy && !loadingChat && (if (mode == Mode.FILE) localReady else nanoStatus == FeatureStatus.AVAILABLE),
                    read = { archive.revisions(chatId) },
                    save = { text ->
                        val id = chatId
                        val saved = archive.saveCanvas(id, text, activeRuleId, activeChatModeId)
                        prefs.edit().putString("lastChat", id).apply()
                        scope.launch { refreshChatList() }
                        saved
                    },
                    transform = { text, instruction ->
                        if (mode == Mode.FILE) inference.askLocal(emptyList(), text, instruction)
                        else inference.askNano(mode, UUID.randomUUID().toString(), emptyList(), text, instruction)
                    },
                    insert = { text -> searchEnabled = false; editDraft(text) }
                ),
                memory = memory, useMemory = useMemory,
                onMemory = { text, enabled ->
                    memory = text.trim()
                    useMemory = enabled && memory.isNotEmpty()
                    prefs.edit().putString("userMemory", memory).putBoolean("useMemory", useMemory).apply()
                },
                activeChatMode = activeChatMode,
                onChatMode = ::setChatMode,
                templates = templates.saved,
                onSaveTemplate = { id, name, text ->
                    val oldInstruction = activeChatMode?.instruction
                    val saved = templates.save(id, name, text)
                    if (saved.id == activeChatModeId && oldInstruction != saved.text) {
                        sessionId = UUID.randomUUID().toString()
                    }
                },
                onDeleteTemplate = { id ->
                    templates.remove(id)
                    if (activeChatModeId == id) {
                        activeChatModeId = null
                        sessionId = UUID.randomUUID().toString()
                    }
                    scope.launch { withArchive { archive.forgetMode(id) } }
                },
                searxUrl = searxUrl,
                onSearchServer = { searxUrl = it; prefs.edit().putString("searxUrl", it).apply() },
                onStop = { replyJob?.cancel() },
                canSend = !busy && !loadingChat && (terraCommand(draft) != null || modeCommand(draft) != null ||
                    (if (mode == Mode.FILE) localReady else nanoStatus == FeatureStatus.AVAILABLE)),
                canDownloadNano = nanoStatus == FeatureStatus.DOWNLOADABLE,
                messages = messages,
                draft = draft,
                onDraft = ::editDraft,
                onMode = ::selectMode,
                onReset = {
                    activeRuleId = null
                    clearChat()
                },
                rules = rules.saved,
                activeRule = activeRule,
                onApplyRule = ::applyRule,
                onSaveRule = { id, name, text -> applyRule(rules.save(id, name, text)) },
                onDeleteRule = { id ->
                    if (id == activeRuleId) applyRule(null)
                    rules.remove(id)
                },
                onNanoAction = { refreshNano(nanoStatus == FeatureStatus.DOWNLOADABLE) },
                onImport = { discoverModel(null, null) },
                onGallery = ::openLibrary,
                onSemanticSearch = ::openSemanticSearch,
                onDownload = { downloadModel(it) },
                onSend = ::sendMessage,
                promptLimitChars = EDITOR_LIMIT,
                promptBudgetHint = budgetHint,
                overlayContent = { ModelPanels() }
            )
        }
    }

    private fun editDraft(value: String) {
        // Keep oversized pastes editable so the counter can explain the sending limit.
        // Leave headroom for the Android saved-instance-state transaction.
        if (value.length > 64_000) {
            toast("Текст слишком большой для редактора. Вставь его по частям.")
        } else {
            draft = value
        }
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    private fun openSemanticSearch() {
        runTask {
            val model = withContext(Dispatchers.IO) { library.selectedSemantic() }
            enterSemanticSearch(model)
        }
    }

    private fun enterSemanticSearch(model: StoredModel?) {
        semanticModel = model
        showSemantic = true
    }

    private fun openLibrary() {
        if (busy) return
        scope.launch {
            val (files, tasks, source) = withContext(Dispatchers.IO) {
                Triple(library.list(), cachedGalleryCatalog(this@MainActivity) ?: GalleryCatalog.tasks,
                    galleryCatalogSource(this@MainActivity))
            }
            storedModels = files
            galleryTasks = tasks
            gallerySource = source
            selectedModelId = prefs.getString("modelId", null)
            showGallery = true
        }
    }

    private fun refreshGallery() {
        if (refreshingCatalog) return
        refreshingCatalog = true
        scope.launch {
            try {
                galleryTasks = refreshGalleryCatalog(this@MainActivity)
                gallerySource = galleryCatalogSource(this@MainActivity)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                toast("Не удалось обновить каталог. " + (error.localizedMessage ?: "Проверь подключение."))
            } finally {
                refreshingCatalog = false
            }
        }
    }

    private fun openModelPage(model: GalleryModel) {
        val link = model.downloadUrl ?: return
        if (HuggingFaceModel.parse(link) == null) return
        val page = Uri.parse(link.replace("/resolve/", "/blob/"))
        try {
            startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, page))
        } catch (_: android.content.ActivityNotFoundException) {
            toast("На устройстве нет браузера для этой ссылки.")
        }
    }

    private fun closeModelPanels() {
        showGallery = false
        showModelImport = false
        galleryTarget = null
        autoHandoffTask = null
    }

    private fun discoverModel(target: GalleryModel?, handoff: String?) {
        if (busy) return
        galleryTarget = target
        autoHandoffTask = handoff
        showModelImport = true
    }

    private fun chooseStored(model: StoredModel) {
        if (model.purpose == ModelPurpose.OTHER) {
            val task = galleryTasks.firstOrNull { task ->
                task.models.any { it.fileName.equals(model.name, ignoreCase = true) }
            }
            if (task != null) launchGallery(task.id, task.models.first { it.fileName.equals(model.name, ignoreCase = true) })
            else toast("Этот файл не поддерживается движками LocalMind. Для поиска выберите EmbeddingGemma-2 740M.")
            return
        }
        closeModelPanels()
        if (mode == Mode.FILE && selectedModelId == model.id && modelFile() != null) return
        runTask {
            val selected = withContext(Dispatchers.IO) { library.activate(model.id) }
            activatedModel(selected)
        }
    }

    private fun matchInLibrary(model: GalleryModel): StoredModel? {
        val matches = storedModels.filter {
            it.name.equals(model.fileName, ignoreCase = true) && (model.sizeBytes == null || it.bytes == model.sizeBytes)
        }
        return matches.firstOrNull { it.id == selectedModelId } ?: matches.singleOrNull()
    }

    private fun useGalleryModel(task: GalleryTask, model: GalleryModel, handoff: Boolean) {
        val local = matchInLibrary(model)
        if (local != null) chooseStored(local)
        else discoverModel(model, task.id.takeIf { handoff && modelPurposeByName(model.fileName) == ModelPurpose.CHAT })
    }

    private fun launchGallery(taskId: String, model: GalleryModel?): Boolean {
        val launched = openGalleryTask(this, taskId, model?.handoffName)
        if (!launched) toast("Для этого сценария установи или обнови Google AI Edge Gallery.")
        return launched
    }

    @Composable
    private fun ModelPanels() {
        if (showSemantic && !showGallery && !showModelImport && transferJob == null && pendingSharedModel == null) {
            SemanticSearchHost(model = semanticModel, preferGpu = preferGpu,
                onChooseModel = { discoverModel(GalleryCatalog.embedding, null) },
                onClose = { showSemantic = false })
        }
        if (showGallery) GalleryBrowser(
            tasks = galleryTasks, sourceLabel = gallerySource, refreshing = refreshingCatalog, onRefresh = ::refreshGallery,
            stored = storedModels, activeId = selectedModelId, onSelectStored = ::chooseStored,
            onRemove = { item -> scope.launch {
                try {
                    storedModels = withContext(Dispatchers.IO) { library.remove(item.id); library.list() }
                    if (item.id == semanticModel?.id) {
                        semanticModel = withContext(Dispatchers.IO) { library.selectedSemantic() }
                    }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    toast(failure.message ?: "Не удалось удалить модель")
                }
            } },
            onUse = { task, model -> useGalleryModel(task, model, true) },
            onFindFile = { task, model -> useGalleryModel(task, model, false) },
            onOpenGallery = { task, model -> launchGallery(task.id, model) },
            onDownload = ::downloadCatalogModel, onModelPage = ::openModelPage, onImport = { discoverModel(null, null) },
            onClose = { showGallery = false }
        )
        if (showModelImport) {
            val target = galleryTarget
            val task = autoHandoffTask
            GalleryDiscoveryDialog(
                onImport = { uri -> closeModelPanels(); importModel(uri, target) },
                onPickFile = {
                    pickSemantic = showSemantic && target?.fileName == GalleryCatalog.embedding.fileName
                    pickedFor = if (pickSemantic) null else target
                    showModelImport = false
                    filePicker.launch(arrayOf("*/*"))
                },
                onCatalog = { showModelImport = false; openLibrary() },
                onBatch = ::importFolder,
                onDismiss = { showModelImport = false },
                targetFileName = target?.fileName,
                expectedBytes = target?.sizeBytes,
                onNoMatch = if (task != null && target != null) ({ launchGallery(task, target) }) else null,
                onMissingModel = if (target?.downloadUrl != null) ({ downloadCatalogModel(target) }) else null,
                missingActionLabel = if (target?.gated == true) "Получить файл на Hugging Face" else target?.sizeBytes?.let {
                    "Скачать в LocalMind · " + android.text.format.Formatter.formatFileSize(this, it)
                } ?: "Скачать в LocalMind"
            )
        }
        batchResult?.let { summary ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { batchResult = null },
                title = { androidx.compose.material3.Text("Импорт папки завершён") },
                text = { androidx.compose.material3.Text(summary + "\n\nВыбрать модель можно в разделе «В LocalMind». Текущая модель и переписка сохранены.") },
                confirmButton = { androidx.compose.material3.TextButton(onClick = {
                    batchResult = null
                    openLibrary()
                }) { androidx.compose.material3.Text("В библиотеку") } },
                dismissButton = { androidx.compose.material3.TextButton(onClick = {
                    batchResult = null
                }) { androidx.compose.material3.Text("Закрыть") } }
            )
        }
        if (transferJob != null) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = {},
                title = { androidx.compose.material3.Text("Подготовка модели") },
                text = { androidx.compose.material3.Text(status) },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { transferJob?.cancel() }) {
                    androidx.compose.material3.Text("Отменить")
                } }
            )
        }
        pendingSharedModel?.let { uri ->
            SharedModelDialog(busy = busy, onImport = {
                pendingSharedModel = null
                closeModelPanels()
                importModel(uri)
            }, onDismiss = { pendingSharedModel = null })
        }
    }

    private fun importFolder(items: List<DiscoveredModel>) {
        if (busy || items.isEmpty()) return
        closeModelPanels()
        val previous = status
        val job = runTask(onError = { status = previous; toast(it) }) {
            try {
                val result = withContext(Dispatchers.IO) {
                    importGalleryBatch(contentResolver, library, modelDir, items) { message ->
                        withContext(Dispatchers.Main) { status = message }
                    }
                }
                batchResult = result
            } finally {
                status = previous
                transferJob = null
            }
        }
        transferJob = job?.takeIf { it.isActive }
    }

    private fun downloadCatalogModel(model: GalleryModel) {
        val existing = matchInLibrary(model)
        if (existing != null) return chooseStored(existing)
        if (model.gated) {
            openModelPage(model)
            return
        }
        val url = model.downloadUrl ?: return
        closeModelPanels()
        downloadModel(url, model)
    }

    private suspend fun activatedModel(model: StoredModel) {
        if (model.purpose == ModelPurpose.SEMANTIC) {
            updateChatFileStatus()
            enterSemanticSearch(model)
            return
        }
        showSemantic = false
        val changed = mode != Mode.FILE || selectedModelId != model.id
        mode = Mode.FILE
        selectedModelId = model.id
        localReady = true
        if (changed) {
            inference.release()
            clearChat(keepDraft = true)
        }
        status = model.name
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        sharedModelUri(intent)?.let { pendingSharedModel = it }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("pendingSharedModel", pendingSharedModel?.toString())
        outState.putBoolean("showGallery", showGallery)
        outState.putBoolean("showSemantic", showSemantic)
        outState.putBoolean("showImport", showModelImport)
        outState.putString("galleryTarget", galleryTarget?.name)
        outState.putString("pickedFor", pickedFor?.name)
        outState.putBoolean("pickSemantic", pickSemantic)
        outState.putString("handoffTask", autoHandoffTask)
        outState.putString("chatId", chatId)
        outState.putString("activeRuleId", activeRuleId)
        outState.putString("draft", draft)
        super.onSaveInstanceState(outState)
    }

    private fun selectMode(selected: Mode) {
        if (busy || selected == mode || (selected != Mode.FILE && !nanoAllowed)) return
        if (mode == Mode.FILE) inference.release()
        mode = selected
        prefs.edit().putString("mode", mode.name).apply()
        clearChat()
        updateMode()
    }

    private fun selectLocalBackend(useGpu: Boolean) {
        if (busy || mode != Mode.FILE || useGpu == preferGpu) return
        prefs.edit().putBoolean("preferGpu", useGpu).apply()
        inference.release()
    }

    private fun clearChat(keepDraft: Boolean = false) {
        chatLoadVersion++
        chatId = UUID.randomUUID().toString()
        activeChatModeId = null
        messages.clear()
        if (!keepDraft) draft = ""
        searchEnabled = false
        loadingChat = false
        sessionId = UUID.randomUUID().toString()
        prefs.edit().remove("lastChat").apply()
    }

    /** Storage may be full after importing a large model. Chat still works in memory. */
    private suspend fun <T> withArchive(action: suspend () -> T): T? = try {
        action()
    } catch (error: SQLiteException) {
        android.util.Log.w("LocalMind", "Chat archive unavailable", error)
        val now = SystemClock.elapsedRealtime()
        if (!isFinishing && !isDestroyed && now - lastArchiveWarning >= 10_000L) {
            lastArchiveWarning = now
            Toast.makeText(this, "История недоступна. Сообщения могут не сохраниться.", Toast.LENGTH_LONG).show()
        }
        null
    }

    private suspend fun refreshChatList() {
        val version = ++listVersion
        val entries = withArchive { archive.list() } ?: return
        if (version == listVersion) chatList = entries
    }

    private fun deleteChat(id: String) {
        if (busy || loadingChat) return
        val version = ++chatLoadVersion
        loadingChat = true
        scope.launch {
            try {
                withArchive {
                    archive.remove(id)
                    if (chatId == id) {
                        activeRuleId = null
                        clearChat()
                    }
                }
                refreshChatList()
            } finally { if (version == chatLoadVersion) loadingChat = false }
        }
    }

    private fun branch(index: Int, retry: Boolean) {
        if (busy || loadingChat || index !in messages.indices) return
        val copy = branchAt(messages, index)
        if (draft.isNotBlank() && draft != copy.prompt) {
            toast("Сначала отправь или скопируй черновик, чтобы не потерять его.")
            return
        }
        val id = UUID.randomUUID().toString()
        val title = chatList.find { it.id == chatId }?.title ?: "Диалог"
        val state = SavedChat(activeRuleId, copy.turns, activeChatModeId)
        val version = ++chatLoadVersion
        loadingChat = true
        scope.launch {
            try {
                withArchive { archive.fork(id, "Ветка · " + title.removePrefix("Ветка · "), state) } ?: return@launch
                if (version != chatLoadVersion) return@launch
                chatId = id
                sessionId = UUID.randomUUID().toString()
                messages.clear()
                messages.addAll(copy.turns)
                draft = copy.prompt
                searchEnabled = false
                prefs.edit().putString("lastChat", id).apply()
                refreshChatList()
            } finally { if (version == chatLoadVersion) loadingChat = false }
            if (retry && version == chatLoadVersion) sendMessage()
        }
    }

    private fun openChat(id: String, keepDraft: Boolean = false) {
        if (busy || loadingChat) return
        val version = ++chatLoadVersion
        loadingChat = true
        scope.launch {
            try {
                withArchive {
                    val restored = archive.read(id)
                    if (version != chatLoadVersion) return@withArchive
                    if (restored == null) {
                        if (!keepDraft) clearChat()
                        prefs.edit().remove("lastChat").apply()
                    } else {
                        chatId = id
                        if (!keepDraft) draft = ""
                        messages.clear()
                        messages.addAll(restored.messages)
                        activeRuleId = restored.ruleId
                        activeChatModeId = restored.modeId
                        sessionId = UUID.randomUUID().toString()
                        searchEnabled = false
                        prefs.edit().putString("lastChat", id).apply()
                    }
                }
                refreshChatList()
            } finally { if (version == chatLoadVersion) loadingChat = false }
        }
    }

    private fun setChatMode(selected: ChatMode?, typedDraft: String? = null) {
        if (busy || loadingChat) return
        if (selected?.id == activeChatModeId) {
            if (typedDraft != null && typedDraft == draft) draft = ""
            return
        }
        val id = chatId
        val rule = activeRuleId
        val version = ++chatLoadVersion
        loadingChat = true
        scope.launch {
            try {
                val saved = withArchive { archive.setMode(id, selected?.id, rule) }
                if (saved != null && version == chatLoadVersion && chatId == id) {
                    activeChatModeId = selected?.id
                    if (typedDraft != null && typedDraft == draft) draft = ""
                    sessionId = UUID.randomUUID().toString()
                    prefs.edit().putString("lastChat", id).apply()
                    refreshChatList()
                }
            } finally { if (version == chatLoadVersion) loadingChat = false }
        }
    }

    private fun applyRule(rule: ChatRule?) {
        activeRuleId = rule?.id
        val id = chatId
        scope.launch { withArchive { archive.setRule(id, rule?.id) } }
        sessionId = UUID.randomUUID().toString()
    }

    private fun modelFile(): File? = inference.modelFile()

    private fun updateChatFileStatus() {
        localReady = modelFile() != null
        if (mode == Mode.FILE) status = if (localReady) prefs.getString("modelName", null) ?: "Модель импортирована"
            else "Выберите GGUF или LiteRT-LM"
    }

    private fun updateMode() {
        nanoStatus = FeatureStatus.UNAVAILABLE
        updateChatFileStatus()
        if (mode != Mode.FILE) refreshNano(false)
    }

    private fun refreshNano(download: Boolean) = runTask {
        status = "Проверяем AICore…"
        val client = inference.nanoClient(mode)
        try {
            nanoStatus = client.checkStatus()
            if (download && nanoStatus == FeatureStatus.DOWNLOADABLE) {
                status = "Загрузка Gemini Nano…"
                client.download().collect { event ->
                    when (event) {
                        is DownloadStatus.DownloadProgress -> {
                            status = "Загружено ${event.totalBytesDownloaded / (1024 * 1024)} МБ"
                        }
                        is DownloadStatus.DownloadFailed -> throw event.e
                        else -> Unit
                    }
                }
                nanoStatus = client.checkStatus()
            }
            status = when (nanoStatus) {
                FeatureStatus.AVAILABLE -> {
                    val name = runCatching { client.getBaseModelName() }.getOrDefault("")
                    if (name.isBlank()) "Готово к работе на устройстве" else "Готово · $name"
                }
                FeatureStatus.DOWNLOADABLE -> "Модель доступна для загрузки"
                FeatureStatus.DOWNLOADING -> "AICore загружает модель"
                else -> "AICore не предоставил этот выпуск Gemini Nano на устройстве"
            }
        } finally {
            client.close()
        }
    }

    private fun downloadModel(link: String, target: GalleryModel? = null) {
        val remote = HuggingFaceModel.parse(link)
        if (remote == null) {
            toast("Эта ссылка не ведёт на поддерживаемый файл модели.")
            return
        }
        saveModel("Подключаемся к Hugging Face…", target) { file ->
            remote.download(file) { received, expected ->
                withContext(Dispatchers.Main) {
                    val total = if (expected > 0) " из ${expected / 1_000_000} МБ" else " МБ"
                    status = "Скачано ${received / 1_000_000}$total"
                }
            }
            remote.name
        }
    }

    private fun saveModel(message: String, entry: GalleryModel? = null,
                          requireEmbedding: Boolean = false, write: suspend (File) -> String) {
        val previousStatus = status
        val job = runTask(onError = { status = it; toast(it) }) {
            status = message
            val id = UUID.randomUUID().toString()
            var file = File(modelDir, "$id.part")
            var committed = false
            try {
                val name = withContext(Dispatchers.IO) { write(file) }
                val format = if (name.endsWith(".gguf", true)) "gguf" else "litertlm"
                val bytes = file.length()
                if (requireEmbedding) {
                    require(withContext(Dispatchers.IO) { modelPurpose(file, name, format) } == ModelPurpose.SEMANTIC) {
                        "Выберите файл эмбеддинг-модели LiteRT-LM для CPU или GPU."
                    }
                }
                if (entry != null) {
                    val nameMatches = entry.fileName.equals(name, true) || (entry.fileName == GalleryCatalog.embedding.fileName &&
                        withContext(Dispatchers.IO) { modelPurpose(file, name, format) } == ModelPurpose.SEMANTIC)
                    require(nameMatches && (entry.sizeBytes == null || bytes == entry.sizeBytes)) {
                        "Имя или размер выбранного файла не совпадает с моделью из каталога."
                    }
                }
                val model = StoredModel(id, name, format, bytes, entry?.defaultTokens)
                // Complete the file move and preference transaction even if the activity closes.
                val installed = withContext(NonCancellable + Dispatchers.IO) {
                    val destination = File(modelDir, "$id.$format")
                    check(file.renameTo(destination)) { "Не удалось завершить импорт" }
                    file = destination
                    library.install(model).also { committed = true }
                }
                if (installed.purpose == ModelPurpose.SEMANTIC) status = previousStatus
                activatedModel(installed)
            } catch (cancelled: CancellationException) {
                if (!committed) status = previousStatus
                throw cancelled
            } finally {
                if (!committed) file.delete()
                transferJob = null
            }
        }
        transferJob = job?.takeIf { it.isActive }
    }

    private fun importModel(uri: Uri, target: GalleryModel? = null, requireEmbedding: Boolean = false) {
        saveModel("Копируем модель…", target, requireEmbedding) { file ->
            importModelDocument(contentResolver, uri, file) { received, expected ->
                withContext(Dispatchers.Main) {
                    val total = expected?.let { " из ${it / 1_000_000}" }.orEmpty()
                    status = "Скопировано ${received / 1_000_000}$total МБ"
                }
            }
        }
    }

    private fun sendMessage() {
        val question = draft.trim()
        if (question.isEmpty() || draft.length > EDITOR_LIMIT || busy || loadingChat) return
        terraCommand(question)?.let { (tool, text) ->
            openTerraTool(this, tool, text)
            editDraft("")
            return
        }
        val command = modeCommand(question)
        if (command != null) {
            val selected = availableChatModes.firstOrNull { it.command == command }
            if (selected != null || command == "/exit") {
                setChatMode(selected, typedDraft = draft)
            } else {
                toast("Команда не найдена. Откройте список режимов рядом с полем сообщения.")
            }
            return
        }
        val previous = recentHistory(messages)
        val chat = chatId
        val web = searchEnabled
        val ruleId = activeRuleId
        val instruction = listOfNotNull(
            activeChatMode?.instruction,
            activeRule?.text,
            memory.takeIf { useMemory && it.isNotBlank() }?.let { "Пользователь просил помнить о себе:\n$it" }
        ).joinToString("\n\n").ifBlank { null }
        draft = ""
        busy = true
        messages.add(Turn(true, question))
        val answerIndex = messages.size
        messages.add(Turn(false, if (web) "Ищу источники…" else "Генерация…", accepted = false))
        val job = scope.launch(start = CoroutineStart.LAZY) {
            var row: Long? = null
            var links: List<WebSource> = emptyList()
            var partial = ""
            var finished = false
            var firstChunkAt = 0L
            val request = coroutineContext.job
            val handler = android.os.Handler(mainLooper)
            var result = Turn(false, "Ответ остановлен", accepted = false)
            try {
                withContext(NonCancellable) {
                    row = withArchive { archive.begin(chat, question, ruleId) }
                    if (row != null) {
                        prefs.edit().putString("lastChat", chat).apply()
                        refreshChatList()
                    }
                }
                ensureActive()
                val found = if (web) WebSearch.search(question, searxUrl) else null
                links = found?.sources.orEmpty()
                if (web && links.isEmpty()) throw IllegalStateException("Подходящих источников по этому запросу не нашлось. Уточните название, место или формулировку.")
                val prompt = found?.prompt(question) ?: question
                val provider = found?.provider.orEmpty()
                messages[answerIndex] = Turn(false, "Генерация…", provider, links, false)
                val start = android.os.SystemClock.elapsedRealtime()
                val observer = ReplyObserver({ request.isActive }) { text ->
                    val time = android.os.SystemClock.elapsedRealtime()
                    handler.post {
                        if (request.isActive && !finished && text.isNotEmpty()) {
                            if (firstChunkAt == 0L) firstChunkAt = time
                            partial = text
                            messages[answerIndex] = Turn(false, text, provider, links, false)
                        }
                    }
                }
                val answer = if (mode == Mode.FILE) inference.askLocal(previous, prompt, instruction, observer)
                    else inference.askNano(mode, sessionId, previous, prompt, instruction)
                ensureActive()
                check(answer.isNotBlank()) { "Модель вернула пустой ответ" }
                val end = android.os.SystemClock.elapsedRealtime()
                val stats = buildList {
                    if (provider.isNotEmpty()) add(provider)
                    if (firstChunkAt != 0L) add("Первый текст за " + seconds(firstChunkAt - start))
                    add("Ответ за " + seconds(end - start))
                }.joinToString(" · ")
                result = Turn(false, answer, stats, links)
            } catch (cancelled: CancellationException) {
                result = Turn(false, partial.ifBlank { "Ответ остановлен" }, if (partial.isBlank()) "" else "Остановлено", links, false)
                throw cancelled
            } catch (error: Exception) {
                result = Turn(false, "Ошибка: ${error.message ?: error.javaClass.simpleName}", sources = links, accepted = false)
                if (draft.isBlank()) draft = question
            } catch (_: LinkageError) {
                result = Turn(false, "Движок модели недоступен на устройстве", sources = links, accepted = false)
            } catch (_: OutOfMemoryError) {
                result = Turn(false, "Недостаточно памяти. Выберите модель меньшего размера.", sources = links, accepted = false)
            } finally {
                finished = true
                try {
                    if (chatId == chat) messages[answerIndex] = result
                    withContext(NonCancellable) { row?.let { withArchive { archive.finish(chat, it, result) } } }
                } finally {
                    busy = false
                    replyJob = null
                }
            }
        }
        replyJob = job
        job.start()
    }

    private fun seconds(millis: Long): String =
        String.format(java.util.Locale.forLanguageTag("ru"), "%.1f с", millis / 1000.0)

    private fun runTask(onError: (String) -> Unit = { status = it }, block: suspend () -> Unit): Job? {
        if (busy) return null
        busy = true
        return scope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onError("Ошибка: ${error.message ?: error.javaClass.simpleName}")
            } catch (_: LinkageError) {
                onError("Движок выбранной модели недоступен на этом устройстве")
            } catch (_: OutOfMemoryError) {
                onError("Недостаточно памяти. Попробуйте модель меньшего размера.")
            } finally {
                busy = false
            }
        }
    }

    override fun onDestroy() {
        prefs.unregisterOnSharedPreferenceChangeListener(backendPreferenceListener)
        scope.cancel()
        inference.release()
        super.onDestroy()
    }
}
