package com.example.liquidlauncher

import android.app.ActivityOptions
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

private object Squircle : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        return Outline.Generic(Path().apply {
            moveTo(w * .5f, 0f)
            cubicTo(w * .94f, 0f, w, h * .06f, w, h * .5f)
            cubicTo(w, h * .94f, w * .94f, h, w * .5f, h)
            cubicTo(w * .06f, h, 0f, h * .94f, 0f, h * .5f)
            cubicTo(0f, h * .06f, w * .06f, 0f, w * .5f, 0f)
            close()
        })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppTile(app: LauncherApp, iconSize: Dp, showLabel: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var menu by remember(app.component) { mutableStateOf(false) }
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (menu) 1.06f else if (pressed) .86f else 1f,
        animationSpec = spring(dampingRatio = .65f, stiffness = Spring.StiffnessMedium),
        label = "Нажатие на значок"
    )
    val view = LocalView.current
    var iconPosition by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(
            Modifier.clip(RoundedCornerShape(12.dp))
                .combinedClickable(
                    interactionSource = interactions,
                    indication = null,
                    onLongClickLabel = "Действия с приложением",
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menu = true
                    },
                    onClick = {
                        val bounds = iconPosition?.takeIf { it.isAttached }?.boundsInWindow()
                        val options = bounds?.takeUnless { it.isEmpty }?.let {
                            val origin = IntArray(2)
                            view.getLocationInWindow(origin)
                            ActivityOptions.makeScaleUpAnimation(view, it.left.roundToInt() - origin[0],
                                it.top.roundToInt() - origin[1], it.width.roundToInt().coerceAtLeast(1),
                                it.height.roundToInt().coerceAtLeast(1)).toBundle()
                        }
                        context.openApp(app, options)
                    }
                ).padding(horizontal = 2.dp, vertical = 1.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(app.icon, if (showLabel) null else app.name,
                Modifier.size(iconSize).onGloballyPositioned { iconPosition = it }
                    .graphicsLayer { scaleX = scale; scaleY = scale }.clip(Squircle).background(Color(0xFFEBEAF2)))
            if (showLabel) {
                Text(app.name, Modifier.padding(top = 2.dp), color = Color.White, fontSize = 12.sp,
                    lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false },
            shape = RoundedCornerShape(18.dp), containerColor = Color(0xFF302E3A)) {
            DropdownMenuItem(text = { Text("О приложении") }, onClick = {
                menu = false
                context.showDetails(app)
            })
            HorizontalDivider()
            DropdownMenuItem(text = { Text("Удалить") }, enabled = app.removable,
                colors = MenuDefaults.itemColors(textColor = Color(0xFFFF9999)), onClick = {
                    menu = false
                    context.uninstall(app)
                })
        }
    }
}

@Composable
internal fun HomeGrid(apps: List<LauncherApp>, cols: Int, rows: Int, hingeGap: Dp) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        val iconSize = minOf(62.dp, (maxWidth - hingeGap) / cols - 8.dp, maxHeight / rows - 22.dp)
            .coerceAtLeast(8.dp)
        Column(Modifier.fillMaxSize()) {
            repeat(rows) { row ->
                Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    repeat(cols) { col ->
                        if (col == cols / 2 && hingeGap > 0.dp) Spacer(Modifier.width(hingeGap))
                        val app = apps.getOrNull(row * cols + col)
                        if (app == null) Spacer(Modifier.weight(1f))
                        else key(app.component) {
                            AppTile(app, iconSize, true, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

