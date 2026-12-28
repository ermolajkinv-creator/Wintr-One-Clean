package com.localmind.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val Paper = Color(0xFFFFFEFB)
private val Ink = Color(0xFF202926)
private val Jade = Color(0xFF24694E)
private val SecondaryInk = Color(0xFF54625B)
private val Line = Color(0xFFD8DFD9)
private val ModelShape: RoundedCornerShape
    @Composable get() = RoundedCornerShape(if (MaterialTheme.colorScheme.primary == Color(0xFF005FB8)) 8.dp else 24.dp)

private val LocalColors = lightColorScheme(
    primary = Jade,
    primaryContainer = Color(0xFFD7F1DE),
    onPrimaryContainer = Color(0xFF183D2D),
    tertiary = Color(0xFF547B87),
    surfaceContainerLow = Color(0xFFF5F6F1),
    surfaceContainer = Color(0xFFEEF1EB),
    surfaceContainerHighest = Color(0xFFE0E7DF),
    onPrimary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    onSurfaceVariant = SecondaryInk,
    outline = Color(0xFF747782),
    outlineVariant = Line
)

@Composable
internal fun LocalMindScreen(
    style: String, onStyle: (String) -> Unit,
    activeChatMode: ChatMode?, onChatMode: (ChatMode?, String?) -> Unit,
    nanoAllowed: Boolean, onNanoAllowed: (Boolean) -> Unit,
    mode: Mode,
    status: String,
    preferGpu: Boolean,
    backendStatus: String?,
    hasLocalModel: Boolean,
    onPreferGpu: (Boolean) -> Unit,
    busy: Boolean,
    generating: Boolean,
    searchEnabled: Boolean, onSearchToggle: () -> Unit,
    chats: List<ChatEntry>, currentChatId: String,
    onOpenChat: (String) -> Unit, onRenameChat: (String, String) -> Unit, onDeleteChat: (String) -> Unit,
    onBranch: (Int, Boolean) -> Unit, writing: WritingActions,
    memory: String, useMemory: Boolean, onMemory: (String, Boolean) -> Unit,
    templates: List<ChatRule>,
    onSaveTemplate: (String?, String, String) -> Unit, onDeleteTemplate: (String) -> Unit,
    searxUrl: String, onSearchServer: (String) -> Unit,
    onStop: () -> Unit,
    canSend: Boolean,
    canDownloadNano: Boolean,
    messages: List<Turn>,
    draft: String,
    onDraft: (String) -> Unit,
    onMode: (Mode) -> Unit,
    onReset: () -> Unit,
    rules: List<ChatRule>,
    activeRule: ChatRule?,
    onApplyRule: (ChatRule?) -> Unit,
    onSaveRule: (String?, String, String) -> Unit,
    onDeleteRule: (String) -> Unit,
    onNanoAction: () -> Unit,
    onImport: () -> Unit,
    onDownload: (String) -> Unit,
    onSend: () -> Unit,
    onGallery: () -> Unit,
    onSemanticSearch: () -> Unit,
    promptLimitChars: Int,
    promptBudgetHint: String? = null,
    overlayContent: @Composable () -> Unit = {}
) {
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    var page by rememberSaveable { mutableStateOf("Диалог") }
    var canvas by remember(currentChatId) { mutableStateOf<CanvasStart?>(null) }
    val availableModes by remember(templates) { derivedStateOf { chatModes(templates) } }
    val quickPresets = remember {
        listOf("explain", "summarize", "debug", "outline").mapNotNull { id -> builtInPresets.find { it.id == id } }
    }
    val list = rememberLazyListState()
    val uiScope = rememberCoroutineScope()
    LaunchedEffect(page, currentChatId, messages.size) {
        if (page == "Диалог" && messages.isNotEmpty()) list.scrollToItem(messages.size)
    }
    fun insertDraft(text: String) {
        onDraft(draftWithPreset(draft, text))
        page = "Диалог"
        dialog = null
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("models", android.content.Context.MODE_PRIVATE) }
    var modeIndex by remember { mutableIntStateOf(prefs.getInt("appearance",0)) }
    val dark = modeIndex == 2 || modeIndex == 0 && androidx.compose.foundation.isSystemInDarkTheme()
    val view = androidx.compose.ui.platform.LocalView.current
    SideEffect {
        val window = (context as? android.app.Activity)?.window
        if (window != null) {
            val bars = androidx.core.view.WindowInsetsControllerCompat(window,view)
            bars.isAppearanceLightStatusBars = !dark
            bars.isAppearanceLightNavigationBars = !dark
        }
    }
    val scheme = when {
        dark && style == "Material You" && android.os.Build.VERSION.SDK_INT >= 31 -> dynamicDarkColorScheme(context)
        dark -> darkColorScheme(
            primary = if (style == "Fluent") Color(0xFF9DCBFF) else Color(0xFFA8DEBE),
            tertiary = Color(0xFFA9D7E4), background = Color(0xFF171B19), surface = Color(0xFF1D211F),
            surfaceContainerLow = Color(0xFF202523), surfaceContainer = Color(0xFF272E2A),
            surfaceContainerHighest = Color(0xFF323B36), outlineVariant = Color(0xFF47524B),
            primaryContainer = Color(0xFF244637), onPrimaryContainer = Color(0xFFDAF3E2))
        style == "Material You" && android.os.Build.VERSION.SDK_INT >= 31 -> dynamicLightColorScheme(context)
        style == "Fluent" -> LocalColors.copy(primary = Color(0xFF005FB8), background = Color(0xFFF3F3F3))
        style == "Liquid Glass" -> LocalColors.copy(primary = Color(0xFF006980), background = Color(0xFFF1FAFC),
            surface = Color(0xFFF9FEFF), surfaceContainerLow = Color(0xFFE7F2F5))
        else -> LocalColors
    }
    MaterialTheme(typography = dev.wintr.suite.TerraTypography, colorScheme = scheme) {
        canvas?.let { initial ->
            WritingStudio(initial, writing, draft, close = { canvas = null }, goToChat = {
                canvas = null
                page = "Диалог"
            })
            return@MaterialTheme
        }
        if (dialog == "hubCatalog") {
            HuggingFaceBrowser(onClose = { dialog = null }, onDownload = { url ->
                dialog = null
                onDownload(url)
            })
            return@MaterialTheme
        }
        val scheme = MaterialTheme.colorScheme
        val focus = androidx.compose.ui.platform.LocalFocusManager.current
        val title = chats.firstOrNull { it.id == currentChatId }?.title ?: "Новый диалог"
        val drawer = rememberDrawerState(DrawerValue.Closed)
        fun closeMenu() { if (drawer.isOpen) uiScope.launch { drawer.close() } }
        fun openPresets() {
            dialog = "templates"
        }
        val activityContext = androidx.compose.ui.platform.LocalContext.current
        fun choosePage(name: String) {
            if (name == "IDE" || name == "Телефон") {
                focus.clearFocus()
                closeMenu()
                openTerraTool(activityContext, name)
                return
            }
            page = name
            closeMenu()
        }
        val onNew = {
            choosePage("Диалог")
            onReset()
        }
        val onOpen: (String) -> Unit = {
            choosePage("Диалог")
            onOpenChat(it)
        }
        val gallery = {
            closeMenu()
            onGallery()
        }

        androidx.activity.compose.BackHandler(enabled = drawer.isOpen || (page != "Диалог" && dialog == null)) {
            if (drawer.isOpen) closeMenu() else page = "Диалог"
        }
        Surface(color = scheme.background, modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                val wide = maxWidth >= 680.dp
                val sidebarWidth = if (maxWidth >= 1000.dp) 232.dp else 196.dp
                val compactEditor = maxHeight < 360.dp
                val sidebar: @Composable (Modifier) -> Unit = { modifier ->
                    WorkspaceSidebar(page, chats, currentChatId, busy, ::choosePage, onNew, onOpen, gallery, modifier)
                }
                LaunchedEffect(wide) { if (wide) drawer.snapTo(DrawerValue.Closed) }
                val workspace: @Composable () -> Unit = {
                    Row(Modifier.fillMaxSize()) {
                        if (wide) {
                            sidebar(Modifier.width(sidebarWidth))
                            VerticalDivider(color = scheme.outlineVariant)
                        }
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(Modifier.fillMaxWidth().padding(start = if (wide) 22.dp else 4.dp, end = 6.dp)
                                .heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (!wide) ChatGlyphButton(ChatIcon.Menu, "Открыть меню", {
                                    focus.clearFocus()
                                    uiScope.launch { drawer.open() }
                                })
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = page == "Диалог" && !busy, role = androidx.compose.ui.semantics.Role.Button,
                                        onClickLabel = "Выбрать модель") { dialog = "mode" }
                                    .heightIn(min = 48.dp).padding(horizontal = 4.dp, vertical = 4.dp),
                                    verticalArrangement = Arrangement.Center) {
                                    Text(if (page == "Диалог") title else page, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.semantics { heading() })
                                    if (page == "Диалог") {
                                        Row(Modifier.padding(vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically) {
                                            Text(if (mode == Mode.FILE && hasLocalModel) status else mode.title,
                                                Modifier.weight(1f, fill = false),
                                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                                            Spacer(Modifier.width(4.dp))
                                            ChatSymbol(ChatIcon.Chevron, 15.dp, scheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                if (!wide) ChatGlyphButton(ChatIcon.New, "Новый чат", onNew, !busy)
                            }
                            when (page) {
                                "История" -> HistoryPanel(chats, currentChatId, !busy,
                                    onOpen = onOpen, onRename = onRenameChat, onDelete = onDeleteChat)
                                "Инструменты" -> LazyColumn(
                                    Modifier.widthIn(max = 720.dp).fillMaxSize(), contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    item { ModelCard(mode, status, busy, canDownloadNano, preferGpu, backendStatus, hasLocalModel,
                                        onPreferGpu, { dialog = "mode" }, onNanoAction, onImport, { dialog = "hubCatalog" }) }
                                    item { ToolGroup {
                                        ToolAction("IDE", "Проекты, запуск веб-страниц и помощь ИИ", !busy) { choosePage("IDE") }
                                        ToolAction("Телефон", "Подготовить действия по команде /phone", !busy) { choosePage("Телефон") }
                                        ToolAction("Холст", "Редактор, файлы и версии текста", !busy) { canvas = CanvasStart() }
                                        ToolAction("Карточки", "Повторить материал и проверить себя", !busy) { canvas = CanvasStart(practice = true) }
                                        ToolAction("Каталог Gallery", "Модели Google AI Edge Gallery", !busy, onGallery)
                                        ToolAction("Поиск по смыслу", "Найти свои заметки, документы и фото", !busy, onSemanticSearch)
                                        ToolAction("Пресеты", "Режимы чата и команды", !busy) { openPresets() }
                                        ToolAction("Правила чата", activeRule?.name ?: "Стиль ответов в текущем диалоге", !busy) { dialog = "rules" }
                                        ToolAction("Память обо мне", if (useMemory) "Используется в диалогах" else "Личные заметки для модели", !busy) { dialog = "memory" }
                                    } }
                                    item { ToolGroup {
                                        ToolAction("MCP-сервер", "Подключить инструменты по URL", !busy) { dialog = "mcp" }
                                        ToolAction("Поисковый сервер", if (searxUrl.isBlank()) "Автоматический выбор источников" else "Свой SearXNG", !busy) { dialog = "searchServer" }
                                        ToolAction("Оформление", style, !busy) { dialog = "appearance" }
                                    } }
                                }
                                else -> {
                                    if (messages.isEmpty()) {
                                        Box(Modifier.weight(1f).widthIn(max = 740.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
                                            contentAlignment = Alignment.Center) {
                                            ChatWelcome(quickPresets, { id ->
                                                availableModes.firstOrNull { it.id == id }?.let { onChatMode(it, null) }
                                            }, ::openPresets,
                                                needsModel = !canSend && !busy, onChooseModel = onGallery, enabled = !busy)
                                        }
                                    } else {
                                        Box(Modifier.weight(1f).widthIn(max = 740.dp).fillMaxWidth()) {
                                            LazyColumn(state = list, modifier = Modifier.fillMaxSize(),
                                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                                                verticalArrangement = Arrangement.spacedBy(20.dp)) {
                                                itemsIndexed(messages) { index, message ->
                                                    MessageBubble(message, !busy, writing.ready,
                                                        onCanvas = { canvas = CanvasStart(message.text) },
                                                        onEdit = { onBranch(index, false) },
                                                        onRetry = { onBranch(index - 1, true) })
                                                }
                                                item { Spacer(Modifier.height(1.dp)) }
                                            }
                                            if (list.canScrollForward) {
                                                Surface(modifier = Modifier.align(Alignment.BottomCenter).padding(6.dp),
                                                    color = scheme.surface, shape = CircleShape,
                                                    border = BorderStroke(1.dp, scheme.outlineVariant)) {
                                                    ChatGlyphButton(ChatIcon.Down, "В конец диалога", {
                                                        uiScope.launch { list.animateScrollToItem(messages.size) }
                                                    })
                                                }
                                            }
                                        }
                                    }
                                    Column(Modifier.widthIn(max = 740.dp).fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp)) {
                                        val progress = if (busy && !generating) status else backendStatus.takeIf { mode == Mode.FILE && messages.isNotEmpty() }
                                        if (!progress.isNullOrBlank()) {
                                            Text(progress, Modifier.padding(start = 10.dp, bottom = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (activeChatMode != null) {
                                            InputChip(selected = true, onClick = { onChatMode(null, null) }, enabled = !busy,
                                                label = { Text("${activeChatMode.title} · ${activeChatMode.command}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                trailingIcon = { ChatSymbol(ChatIcon.Close, 14.dp, scheme.primary) },
                                                modifier = Modifier.semantics {
                                                    contentDescription = "Выключить режим ${activeChatMode.command}"
                                                })
                                        }
                                        if (!busy) SlashModeSuggestions(draft, availableModes, activeChatMode, onSelect = {
                                            onChatMode(it, draft)
                                        })
                                        ChatComposer(draft, onDraft, promptLimitChars, promptBudgetHint, compactEditor, searchEnabled, onSearchToggle,
                                            { openPresets() }, { focus.clearFocus(); canvas = CanvasStart() },
                                            busy, generating, canSend, { focus.clearFocus(); onSend() }, onStop)
                                    }
                                }
                            }
                        }
                    }
                }
                if (wide) workspace() else ModalNavigationDrawer(
                    drawerState = drawer,
                    drawerContent = {
                        ModalDrawerSheet(Modifier.widthIn(max = 300.dp).fillMaxWidth(.85f),
                            drawerContainerColor = scheme.surfaceContainerLow) { sidebar(Modifier.fillMaxWidth()) }
                    },
                    content = workspace
                )
            }
        }

        when (dialog) {
            "templates" -> TemplatesDialog(templates, activeChatMode, onSelect = {
                onChatMode(it, null)
                page = "Диалог"
            }, onSaveTemplate, onDeleteTemplate) { dialog = null }
            "memory" -> MemoryDialog(memory, useMemory, onMemory) { dialog = null }
            "searchServer" -> SearchServerDialog(searxUrl, onSearchServer) { dialog = null }
            "mcp" -> McpDialog(onClose = { dialog = null }, onInsert = ::insertDraft)
            "appearance" -> AlertDialog(onDismissRequest = { dialog = null },
                title = { Text("Оформление и ИИ") }, text = { Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("Система","Светлая","Тёмная").forEachIndexed { index, name ->
                            FilterChip(selected=modeIndex==index, onClick={ modeIndex=index; prefs.edit().putInt("appearance",index).apply() }, label={Text(name)})
                        }
                    }
                    listOf("Material You", "Liquid Glass", "Fluent").forEach { item ->
                        TextButton(onClick = { onStyle(item) }) { Text(item + if (style == item) " ✓" else "") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Gemini Nano · AICore", Modifier.weight(1f))
                        Switch(checked = nanoAllowed, onCheckedChange = onNanoAllowed)
                    }
                } }, confirmButton = { TextButton(onClick = { dialog = null }) { Text("Готово") } })
            "rules" -> ChatRulesDialog(
                rules, activeRule,
                onApply = {
                    onApplyRule(it)
                    dialog = null
                },
                onSave = { id, name, text ->
                    onSaveRule(id, name, text)
                    dialog = null
                },
                onDelete = onDeleteRule,
                onClose = { dialog = null }
            )
            "mode" -> AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text("Выбор модели") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Mode.entries.filter { nanoAllowed || it == Mode.FILE }.forEach { option ->
                            TextButton(
                                onClick = {
                                    dialog = null
                                    onMode(option)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(option.title + if (option == mode) " ✓" else "")
                            }
                        }
                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        TextButton(onClick = { dialog = null; onGallery() }) { Text("Каталог Gallery") }
                        Text("Лимит сообщения — $promptLimitChars символов.", style = MaterialTheme.typography.bodySmall)
                        promptBudgetHint?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                },
                confirmButton = { TextButton(onClick = { dialog = null }) { Text("Закрыть") } }
            )
            "huggingFace" -> HuggingFaceDialog(onDismiss = { dialog = null }, onDownload = onDownload)
        }
        overlayContent()
    }
}

@Composable
private fun ToolGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(content = content)
    }
}

@Composable
private fun ToolAction(title: String, detail: String, enabled: Boolean, onClick: () -> Unit) {
    ListItem(modifier = Modifier.clickable(enabled, onClick = onClick),
        headlineContent = { Text(title, fontWeight = FontWeight.SemiBold) },
        supportingContent = { Text(detail) }, trailingContent = { Text("›", fontSize = 22.sp) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent))
}

@Composable
private fun ModelCard(
    mode: Mode,
    status: String,
    busy: Boolean,
    canDownloadNano: Boolean,
    preferGpu: Boolean,
    backendStatus: String?,
    hasLocalModel: Boolean,
    onPreferGpu: (Boolean) -> Unit,
    onSelect: () -> Unit,
    onNanoAction: () -> Unit,
    onImport: () -> Unit,
    onHub: () -> Unit
) {
    Surface(shape = ModelShape, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    mode.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedButton(onClick = onSelect, enabled = !busy) { Text("Выбрать") }
            }
            Text(
                status,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
            if (busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
            }
            if (mode == Mode.FILE) {
                Text("Режим вычислений", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = preferGpu,
                        onClick = { onPreferGpu(true) },
                        enabled = !busy,
                        label = { Text("Сначала GPU") }
                    )
                    FilterChip(
                        selected = !preferGpu,
                        onClick = { onPreferGpu(false) },
                        enabled = !busy,
                        label = { Text("Только CPU") }
                    )
                }
                if (backendStatus != null || hasLocalModel) {
                    val detail = backendStatus ?: if (preferGpu)
                        "При следующем сообщении попробуем GPU. Если ускорение недоступно, модель загрузится на CPU."
                    else "При следующем сообщении модель загрузится на CPU."
                    Text(
                        detail,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                TextButton(onClick = onHub, enabled = !busy) { Text("Каталог Hugging Face") }
                TextButton(onClick = onImport, enabled = !busy) { Text("Импорт модели · файл или Gallery") }
            } else {
                TextButton(onClick = onNanoAction, enabled = !busy) {
                    Text(if (canDownloadNano) "Загрузить Gemini Nano" else "Проверить AICore")
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: Turn, enabled: Boolean, canRetry: Boolean,
    onCanvas: () -> Unit, onEdit: () -> Unit, onRetry: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    if (message.user) {
        Column(Modifier.fillMaxWidth().padding(start = 36.dp), horizontalAlignment = Alignment.End) {
            Surface(shape = RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp),
                color = scheme.surfaceContainer, contentColor = scheme.onSurface) {
                SelectionContainer {
                    Text(message.text, Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                        style = MaterialTheme.typography.bodyLarge)
                }
            }
            TextButton(onClick = onEdit, enabled = enabled) { Text("Изменить в новой ветке") }
        }
        return
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SelectionContainer { Text(message.text, style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp)) }
        if (message.sources.isNotEmpty()) {
            Text("Источники", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant)
            message.sources.forEachIndexed { index, source ->
                TextButton(onClick = {
                    val uri = android.net.Uri.parse(source.url)
                    if (uri.scheme == "https" || uri.scheme == "http") {
                        try {
                            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri))
                        } catch (_: android.content.ActivityNotFoundException) {
                            android.widget.Toast.makeText(context, "Установите браузер для этой ссылки", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }, contentPadding = PaddingValues(horizontal = 2.dp)) {
                    ChatSymbol(ChatIcon.Link, 16.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("[${index + 1}] ${source.title}", maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (message.detail.isNotBlank()) Text(message.detail, style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant)
        if (message.accepted || enabled) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                var menu by remember { mutableStateOf(false) }
                Box {
                    ChatGlyphButton(ChatIcon.More, "Действия с ответом", { menu = true }, enabled)
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (message.accepted) DropdownMenuItem(text = { Text("Создать ветку отсюда") },
                            onClick = { menu = false; onEdit() })
                        DropdownMenuItem(text = { Text("Ответить заново в ветке") },
                            onClick = { menu = false; onRetry() }, enabled = canRetry)
                    }
                }
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                    ChatGlyphButton(ChatIcon.Copy, "Копировать", {
                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("LocalMind", message.text))
                    })
                    if (message.accepted && message.text.contains("```")) {
                        TextButton({ openTerraTool(context, "IDE", message.text) }, enabled = enabled) {
                            ChatSymbol(ChatIcon.Code, 17.dp)
                            Spacer(Modifier.width(5.dp))
                            Text("В IDE")
                        }
                    }
                    TextButton(onCanvas, enabled = enabled) {
                        ChatSymbol(ChatIcon.Canvas, 17.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("Холст")
                    }
                    if (message.accepted && context is android.app.Activity && message.text.isNotBlank()) {
                        TextButton(onClick = { dev.wintr.suite.Notebook.capture(context, message.text) }) {
                            Text("В блокнот")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HuggingFaceDialog(onDismiss: () -> Unit, onDownload: (String) -> Unit) {
    var link by rememberSaveable { mutableStateOf("") }
    var invalid by rememberSaveable { mutableStateOf(false) }
    fun download(url: String) {
        onDismiss()
        onDownload(url)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Скачать с Hugging Face") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        download("https://huggingface.co/saliltambe/gemma3-270m-litertlm/resolve/main/model.litertlm")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Gemma 3 270M · 286 МБ") }
                OutlinedTextField(
                    value = link,
                    onValueChange = {
                        link = it
                        invalid = false
                    },
                    label = { Text("Ссылка на GGUF или LiteRT-LM") },
                    isError = invalid,
                    supportingText = if (invalid) {
                        { Text("Укажите ссылку Hugging Face на GGUF или LiteRT-LM") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    singleLine = true
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
        confirmButton = {
            TextButton(
                enabled = link.isNotBlank(),
                onClick = {
                    if (HuggingFaceModel.parse(link) == null) invalid = true else download(link)
                }
            ) { Text("Скачать") }
        }
    )
}
