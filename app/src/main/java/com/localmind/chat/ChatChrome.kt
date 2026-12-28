package com.localmind.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.PathParser

/** Single-stroke symbols share the same 24-unit grid for navigation and the editor. */
internal enum class ChatIcon(val data: String) {
    Close("M6 6l12 12M18 6L6 18"),
    Menu("M3 5h18v14H3z M9 5v14"),
    New("M12 5v14 M5 12h14"),
    Chat("M21 11a8 8 0 0 1-8 8H8l-5 3 1-6a8 8 0 0 1-1-5 9 9 0 0 1 18 0z"),
    History("M3 11a9 9 0 1 1 2 7 M3 5v6h6 M12 7v5l3 2"),
    Tools("M3 7h7m4 0h7 M3 17h11m4 0h3 M10 4v6 M17 14v6"),
    Gallery("M3 4h7v7H3z M14 4h7v7h-7z M3 15h7v6H3z M14 15h7v6h-7z"),
    Presets("M4 4h7v6H4z M14 4h6v6h-6z M4 14h7v6H4z M14 14h6v6h-6z"),
    Search("M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0z M3 12h18 M12 3c5 5 5 13 0 18-5-5-5-13 0-18z"),
    Send("M12 20V4 M5 11l7-7 7 7"),
    Stop("M6 6h12v12H6z"),
    Down("M12 4v15 M5 12l7 7 7-7"),
    Chevron("M7 10l5 5 5-5"),
    Book("M3 5c4-1 6 0 9 2 3-2 5-3 9-2v13c-4-1-6 0-9 2-3-2-5-3-9-2z M12 7v13"),
    Summary("M4 6h16 M4 12h16 M4 18h10"),
    Code("M8 6l-6 6 6 6 M16 6l6 6-6 6 M14 4l-4 16"),
    Plan("M4 5l1 1 2-2 M10 5h10 M4 12l1 1 2-2 M10 12h10 M4 19l1 1 2-2 M10 19h10"),
    Copy("M8 8h12v13H8z M5 16H3V3h12v2"),
    Canvas("M4 3h12v5M4 3v18h16v-8M9 15l1-4 9-9 3 3-9 9z"),
    Save("M5 4h12l3 3v13H4V4z M8 4v6h8V4 M8 20v-6h8v6"),
    More("M4 12h1m6.5 0h1m6.5 0h1"),
    Link("M9 15l6-6 M8 10l-3 3a4 4 0 0 0 6 6l3-3 M16 14l3-3a4 4 0 0 0-6-6l-3 3")
}

@Composable
internal fun ChatSymbol(icon: ChatIcon, size: Dp = 21.dp, color: Color = LocalContentColor.current) {
    val path = remember(icon) { requireNotNull(PathParser.createPathFromPathData(icon.data)).asComposePath() }
    Canvas(Modifier.size(size)) {
        withTransform({ scale(this@Canvas.size.width / 24f, this@Canvas.size.height / 24f, Offset.Zero) }) {
            drawPath(path, color, style = Stroke(width = 1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
internal fun ChatGlyphButton(icon: ChatIcon, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.semantics { contentDescription = label }) {
        ChatSymbol(icon)
    }
}

/** An interlocking rosette, drawn at native resolution in both themes. */
@Composable
internal fun MindMark(size: Dp) {
    val scheme = MaterialTheme.colorScheme
    Canvas(Modifier.size(size)) {
        val d = this.size.minDimension
        val colors = listOf(scheme.primary, scheme.tertiary, scheme.primary)
        val ink = Brush.linearGradient(colors, Offset.Zero, Offset(d, d))
        repeat(6) { turn ->
            rotate(turn * 60f, center) {
                drawOval(ink, Offset(d * .38f, d * .075f), Size(d * .25f, d * .62f),
                    style = Stroke(width = d * .052f))
            }
        }
    }
}

@Composable
internal fun WorkspaceSidebar(
    page: String, chats: List<ChatEntry>, currentChatId: String, busy: Boolean,
    onPage: (String) -> Unit, onNew: () -> Unit, onOpen: (String) -> Unit, onGallery: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxHeight().background(scheme.surfaceContainerLow).verticalScroll(rememberScrollState()).padding(14.dp)) {
        Row(Modifier.padding(start = 9.dp, top = 14.dp, bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            MindMark(30.dp)
            Text("TerraCode", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        SidebarItem("Новый чат", ChatIcon.New, false, !busy, onNew, create = true)
        Spacer(Modifier.height(16.dp))
        SidebarItem("Диалог", ChatIcon.Chat, page == "Диалог", true, { onPage("Диалог") })
        SidebarItem("IDE", ChatIcon.Code, false, !busy, { onPage("IDE") })
        SidebarItem("Телефон", ChatIcon.Tools, false, !busy, { onPage("Телефон") })
        SidebarItem("История", ChatIcon.History, page == "История", true, { onPage("История") })
        SidebarItem("Инструменты", ChatIcon.Tools, page == "Инструменты", true, { onPage("Инструменты") })
        SidebarItem("Каталог Gallery", ChatIcon.Gallery, false, !busy, onGallery)
        if (chats.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 18.dp), color = scheme.outlineVariant)
            Text("Недавние чаты", Modifier.padding(start = 10.dp, bottom = 6.dp),
                style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            chats.take(8).forEach { chat ->
                val selected = chat.id == currentChatId && page == "Диалог"
                SidebarItem(chat.title, null, selected, !busy, { onOpen(chat.id) })
            }
        }
    }
}

@Composable
private fun SidebarItem(title: String, icon: ChatIcon?, selected: Boolean, enabled: Boolean,
                        onClick: () -> Unit, create: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val background = when {
        create -> scheme.primaryContainer
        selected -> scheme.surfaceContainerHighest
        else -> Color.Transparent
    }
    val color = if (create) scheme.onPrimaryContainer else scheme.onSurface
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(13.dp))
        .background(background).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .heightIn(min = 45.dp).padding(horizontal = 11.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) ChatSymbol(icon, 19.dp, color)
        Text(title, style = MaterialTheme.typography.bodyMedium, color = color,
            fontWeight = if (create || selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun ChatWelcome(presets: List<PromptPreset>, onSelect: (String) -> Unit, onPresets: () -> Unit,
                         needsModel: Boolean, onChooseModel: () -> Unit, enabled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.widthIn(max = 530.dp).fillMaxWidth().padding(horizontal = 8.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("С чего начнём?", style = MaterialTheme.typography.displaySmall,
            fontFamily = dev.wintr.suite.TerraFont, letterSpacing = (-1.6).sp,
            textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(18.dp))
        if (needsModel) {
            OutlinedButton(onClick = onChooseModel, enabled = enabled) {
                ChatSymbol(ChatIcon.Gallery, 17.dp)
                Spacer(Modifier.width(8.dp))
                Text("Выбрать модель")
            }
            Spacer(Modifier.height(16.dp))
        }
        val context = androidx.compose.ui.platform.LocalContext.current
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("IDE", "Телефон").forEach { tool ->
                FilledTonalButton(onClick = { openTerraTool(context, tool) }, enabled = enabled,
                    modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp)) {
                    ChatSymbol(if (tool == "IDE") ChatIcon.Code else ChatIcon.Tools, 18.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(tool, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val icons = listOf(ChatIcon.Book, ChatIcon.Summary, ChatIcon.Code, ChatIcon.Plan)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
            val perRow = if (maxWidth / fontScale < 255.dp) 1 else 2
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.take(4).chunked(perRow).forEachIndexed { rowIndex, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEachIndexed { col, preset ->
                            Surface(onClick = { onSelect(preset.id) }, enabled = enabled, modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(17.dp), color = scheme.surface,
                                border = BorderStroke(1.dp, scheme.outlineVariant)) {
                                Row(Modifier.heightIn(min = 60.dp).padding(horizontal = 11.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ChatSymbol(icons[rowIndex * perRow + col], 18.dp, scheme.primary)
                                    Text(preset.title, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        if (row.size < perRow) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        TextButton(onClick = onPresets, enabled = enabled) { Text("Все пресеты") }
    }
}

@Composable
internal fun ChatComposer(
    draft: String, onDraft: (String) -> Unit, limit: Int, budgetHint: String?, compact: Boolean,
    web: Boolean, onWeb: () -> Unit, onPresets: () -> Unit, onCanvas: () -> Unit, busy: Boolean,
    generating: Boolean, canSend: Boolean, onSend: () -> Unit, onStop: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val overLimit = draft.length > limit
    val active = generating || canSend && draft.isNotBlank() && !overLimit
    val sendLabel = if (generating) "Стоп" else "Отправить"
    Surface(shape = RoundedCornerShape(27.dp), modifier = Modifier.fillMaxWidth(),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (overLimit) scheme.error else scheme.outlineVariant)) {
        Column(Modifier.padding(start = 15.dp, end = 7.dp, top = 9.dp, bottom = 5.dp)) {
            BasicTextField(value = draft, onValueChange = onDraft, maxLines = if (compact) 2 else 4,
                modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp)
                    .padding(end = 9.dp).semantics { contentDescription = "Сообщение" },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                decorationBox = { input -> Box(Modifier.padding(vertical = 8.dp)) {
                    if (draft.isEmpty()) Text("Сообщение", style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                    input()
                } })
            if (web || overLimit || budgetHint != null) {
                val note = when {
                    overLimit -> "Лимит запроса — $limit символов"
                    web -> "В поисковик уйдёт текущий вопрос."
                    else -> budgetHint.orEmpty()
                }
                Text(note, style = MaterialTheme.typography.labelSmall,
                    color = if (overLimit) scheme.error else scheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                    ChatGlyphButton(ChatIcon.Presets, "Пресеты", onPresets, !busy)
                    ChatGlyphButton(ChatIcon.Canvas, "Холст и файлы", onCanvas, !busy)
                    Surface(onClick = onWeb, enabled = !busy, shape = CircleShape,
                        color = if (web) scheme.primaryContainer else Color.Transparent,
                        contentColor = if (web) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                        modifier = Modifier.semantics {
                            contentDescription = "Поиск в интернете"
                            stateDescription = if (web) "Включён" else "Выключен"
                        }) {
                        Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            ChatSymbol(ChatIcon.Search, 18.dp)
                            Text("Поиск", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                if (draft.isNotEmpty()) Text("${draft.length}/$limit", style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.semantics { contentDescription = "${draft.length} из $limit символов" },
                    color = if (overLimit) scheme.error else scheme.onSurfaceVariant)
                IconButton(onClick = if (generating) onStop else onSend, enabled = active,
                    modifier = Modifier.padding(start = 3.dp).semantics { contentDescription = sendLabel }) {
                    Box(Modifier.size(37.dp).background(if (active) scheme.onSurface else scheme.surfaceContainerHighest, CircleShape),
                        contentAlignment = Alignment.Center) {
                        ChatSymbol(if (generating) ChatIcon.Stop else ChatIcon.Send, 18.dp,
                            if (active) scheme.surface else scheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
