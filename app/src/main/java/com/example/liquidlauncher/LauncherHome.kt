package com.example.liquidlauncher

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import kotlinx.coroutines.launch

@Composable
internal fun LauncherHome(catalog: AppCatalog?, fold: FoldingFeature?, homeRequest: Int) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("liquid_prefs", Context.MODE_PRIVATE) }
    var style by remember { mutableIntStateOf(prefs.getInt("wallpaper", 0)) }
    var photo by remember { mutableStateOf(prefs.getString("photo", null)) }
    var wallpapers by remember { mutableStateOf(false) }
    var spotlight by rememberSaveable { mutableStateOf(false) }
    var dockBounds by remember { mutableStateOf<Rect?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            photo = uri.toString()
            style = 3
            prefs.edit().putInt("wallpaper", style).putString("photo", photo).apply()
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF171830))) {
        val book = fold?.orientation == FoldingFeature.Orientation.VERTICAL
        val wide = book || minOf(maxWidth, maxHeight) >= 600.dp
        val dockIconSize = if (maxHeight < 460.dp) 36.dp else 50.dp
        val dockWidth by animateDpAsState(
            targetValue = minOf((maxWidth - 24.dp).coerceAtLeast(0.dp), if (wide) 650.dp else 410.dp),
            animationSpec = spring(dampingRatio = .85f, stiffness = Spring.StiffnessMediumLow),
            label = "Ширина дока"
        )
        val cols = if (wide) 6 else 4
        val rows = if (wide) 5 else 6
        val apps = catalog?.all.orEmpty()
        val pageSize = cols * rows
        val homeCount = maxOf(1, (apps.size + pageSize - 1) / pageSize)
        val dockCount = if (!wide) 4 else if (maxWidth >= 700.dp) 8 else 6
        val hingeGap = with(LocalDensity.current) { (if (book) fold?.bounds?.width() ?: 0 else 0).toDp() }
        val pager = rememberPagerState { homeCount + 1 }
        val scope = rememberCoroutineScope()
        val onHome = {
            wallpapers = false
            spotlight = false
            scope.launch { pager.animateScrollToPage(0) }
            Unit
        }
        LaunchedEffect(homeRequest) { if (homeRequest > 0) onHome() }
        BackHandler {
            when {
                wallpapers -> wallpapers = false
                spotlight -> spotlight = false
                pager.currentPage != 0 -> onHome()
                else -> Unit
            }
        }
        Wallpaper(style, photo, if (spotlight || catalog == null) null else dockBounds)
        if (catalog == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        } else {
            AnimatedContent(
                targetState = spotlight, modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    if (targetState) {
                        (slideInVertically(tween(310)) { -it / 6 } + fadeIn(tween(230)))
                            .togetherWith(scaleOut(tween(260), targetScale = .93f) + fadeOut(tween(200)))
                    } else {
                        (scaleIn(tween(290), initialScale = .93f) + fadeIn(tween(230)))
                            .togetherWith(slideOutVertically(tween(260)) { -it / 6 } + fadeOut(tween(190)))
                    }
                },
                label = "Spotlight"
            ) { searching ->
                if (searching) {
                    Box(Modifier.fillMaxSize().background(Color(0xEA201F30)).safeDrawingPadding().imePadding()) {
                        AppBrowser(apps, true) { spotlight = false }
                    }
                } else {
                    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { spotlight = true }) { Text("Поиск", color = Color.White) }
                            Box {
                                TextButton(onClick = { wallpapers = true }) { Text("Обои", color = Color.White) }
                                DropdownMenu(wallpapers, { wallpapers = false }) {
                                    listOf("Ирис", "Лагуна", "Рассвет").forEachIndexed { i, name ->
                                        DropdownMenuItem(text = { Text(name) }, onClick = {
                                            style = i
                                            prefs.edit().putInt("wallpaper", i).apply()
                                            wallpapers = false
                                        })
                                    }
                                    DropdownMenuItem(text = { Text("Выбрать фото") }, onClick = {
                                        wallpapers = false
                                        picker.launch(arrayOf("image/*"))
                                    })
                                }
                            }
                        }
                        HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth(),
                            key = { if (it == homeCount) "library" else "home-$it" },
                            flingBehavior = PagerDefaults.flingBehavior(state = pager,
                                snapAnimationSpec = spring(dampingRatio = .86f, stiffness = Spring.StiffnessMediumLow))
                        ) { page ->
                            Box(Modifier.fillMaxSize().graphicsLayer {
                                val distance = abs(pager.currentPage - page + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                                scaleX = 1f - .12f * distance
                                scaleY = scaleX
                                alpha = 1f - .38f * distance
                            }) {
                                if (page == homeCount) {
                                    AppBrowser(apps, false) {}
                                } else {
                                    Box(Modifier.fillMaxSize().pointerInput(Unit) {
                                        var distance = 0f
                                        var central = false
                                        detectVerticalDragGestures(
                                            onDragStart = { start ->
                                                central = start.x in size.width * .12f..size.width * .88f
                                                distance = 0f
                                            },
                                            onVerticalDrag = { _, amount -> distance += amount },
                                            onDragEnd = { if (central && distance > 48.dp.toPx()) spotlight = true }
                                        )
                                    }) {
                                        Crossfade(targetState = cols, label = "Размер сетки") { columns ->
                                            val lines = if (columns == 4) 6 else 5
                                            val first = page * columns * lines
                                            HomeGrid(apps.subList(first.coerceAtMost(apps.size),
                                                (first + columns * lines).coerceAtMost(apps.size)), columns, lines, hingeGap)
                                        }
                                    }
                                }
                            }
                        }
                        Text(if (pager.currentPage == homeCount) "Библиотека" else "${pager.currentPage + 1} / $homeCount",
                            color = Color.White, style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(vertical = 4.dp))
                        val dock = catalog.dock.take(dockCount)
                        val dockShape = RoundedCornerShape(28.dp)
                        Row(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
                            .width(dockWidth)
                            .onGloballyPositioned { dockBounds = it.boundsInRoot() }
                            .background(Color.White.copy(alpha = .24f), dockShape)
                            .border(1.dp, Color.White.copy(alpha = .40f), dockShape)
                            .animateContentSize().padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            dock.forEachIndexed { index, app ->
                                if (index == dock.size / 2 && hingeGap > 0.dp) Spacer(Modifier.width(hingeGap))
                                key(app.component) {
                                    AppTile(app, dockIconSize, false, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

