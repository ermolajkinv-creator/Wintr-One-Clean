package com.example.liquidlauncher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

@Composable
internal fun AppBrowser(apps: List<LauncherApp>, spotlight: Boolean, onClose: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val results = remember(apps, query) {
        val term = query.trim()
        apps.filter { it.name.contains(term, ignoreCase = true) ||
            it.component.packageName.contains(term, ignoreCase = true) }
    }
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (spotlight) "Spotlight" else "Библиотека приложений",
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall,
                color = Color.White)
            if (spotlight) TextButton(onClick = onClose) { Text("Закрыть") }
        }
        OutlinedTextField(query, { query = it }, singleLine = true,
            label = { Text("Поиск приложений") }, shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).focusRequester(focus),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { results.firstOrNull()?.let { context.openApp(it) } }))
        if (results.isEmpty()) Text("Приложения не найдены", color = Color.White)
        LazyVerticalGrid(GridCells.Adaptive(76.dp), contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(results, key = { it.component.flattenToString() }) {
                AppTile(it, 52.dp, true, Modifier.fillMaxWidth())
            }
        }
    }
    if (spotlight) LaunchedEffect(Unit) { focus.requestFocus() }
}

