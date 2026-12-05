package com.docky.launcher.ui

import android.app.Activity
import android.appwidget.AppWidgetProviderInfo
import android.widget.ImageView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.docky.launcher.data.MonetPalette
import com.docky.launcher.data.PlacedWidget
import com.docky.launcher.data.WallpaperItem
import com.docky.launcher.data.WidgetStyle
import com.docky.launcher.data.WidgetType
import com.docky.launcher.data.WidgetStore
import com.docky.launcher.data.monetWidgetPalette
import com.docky.launcher.widgets.SystemWidgetHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil

@Composable
fun WidgetsPanel(
    placedCount: Int,
    wallpaper: WallpaperItem?,
    systemWidgetHost: SystemWidgetHost,
    onAddWidget: (WidgetType) -> Unit,
    onAddSystemWidget: (Int, AppWidgetProviderInfo, Int, Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val onSurface = MaterialTheme.colorScheme.onSurface
    val configuration = LocalConfiguration.current

    var monetPalette by remember { mutableStateOf<MonetPalette?>(null) }
    LaunchedEffect(context, wallpaper?.id, dark) {
        monetPalette = withContext(Dispatchers.IO) {
            monetWidgetPalette(context, wallpaper, dark)
        }
    }

    var showSystemPicker by remember { mutableStateOf(false) }
    val systemWidgetCount = remember { systemWidgetHost.providers().size }

    // Map a provider's minimum dp size onto the launcher grid.
    val cellWidthDp = ((configuration.screenWidthDp - 62) / WidgetStore.GRID_COLS.toFloat())
        .coerceAtLeast(56f)
    val cellHeightDp = ((configuration.screenHeightDp - 220).coerceAtLeast(360) / 6f)
        .coerceAtLeast(48f)
    fun spansFor(info: AppWidgetProviderInfo): Pair<Int, Int> {
        val cols = ceil(info.minWidth / cellWidthDp).toInt().coerceIn(2, WidgetStore.GRID_COLS)
        val rows = ceil(info.minHeight / cellHeightDp).toInt().coerceIn(1, WidgetStore.GRID_ROWS)
        return cols to rows
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Widgets",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = onSurface
                )
                Text(
                    text = if (placedCount == 0) {
                        "Tap a widget to place it on your home page"
                    } else {
                        "$placedCount placed • Long-press on home to move or resize"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = onSurface.copy(alpha = 0.70f)
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close widgets")
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White.copy(alpha = if (dark) 0.08f else 0.34f))
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.24f),
                    shape = RoundedCornerShape(22.dp)
                )
                .clickable { showSystemPicker = true }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "System widgets",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = onSurface
                )
                Text(
                    text = if (systemWidgetCount == 0) {
                        "No widgets from other apps yet"
                    } else {
                        "Add a widget from another app ($systemWidgetCount available)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = onSurface.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "Browse",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                WidgetType.entries.filter { it != WidgetType.SystemWidget },
                key = { it.name }
            ) { type ->
                val preview = remember(type) {
                    PlacedWidget(
                        id = "preview_${type.name}",
                        type = type,
                        col = 0,
                        row = 0,
                        style = WidgetStyle.Monet,
                        opacity = 0.55f,
                        cornerRadius = 20f
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = if (dark) 0.08f else 0.34f))
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(22.dp)
                        )
                        .clickable { onAddWidget(type) }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WidgetCard(
                        widget = preview,
                        hazeState = null,
                        blurRadius = 0f,
                        monetPalette = monetPalette,
                        interactive = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = type.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = onSurface
                            )
                            Text(
                                text = "${type.defaultCols}×${type.defaultRows} • ${type.subtitle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = onSurface.copy(alpha = 0.68f),
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add ${type.title}",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSystemPicker) {
        SystemWidgetPickerDialog(
            host = systemWidgetHost,
            onAdd = { id, info ->
                showSystemPicker = false
                val (cols, rows) = spansFor(info)
                onAddSystemWidget(id, info, cols, rows)
            },
            onDismiss = { showSystemPicker = false }
        )
    }
}

@Composable
private fun SystemWidgetPickerDialog(
    host: SystemWidgetHost,
    onAdd: (Int, AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val providers = remember { host.providers() }
    var pendingId by remember { mutableIntStateOf(-1) }
    var pendingInfo by remember { mutableStateOf<AppWidgetProviderInfo?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }

    val entries = remember(providers) {
        providers.map { info ->
            val label = runCatching { info.loadLabel(context.packageManager) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: info.provider.flattenToShortString()
            label to info
        }
    }
    val filtered = remember(entries, query) {
        val needle = query.trim()
        if (needle.isEmpty()) {
            entries
        } else {
            entries.filter { (label, info) ->
                label.contains(needle, ignoreCase = true) ||
                    info.provider.packageName.contains(needle, ignoreCase = true) ||
                    info.provider.flattenToShortString().contains(needle, ignoreCase = true)
            }
        }
    }

    fun finishAdd(id: Int, info: AppWidgetProviderInfo) {
        pendingId = -1
        pendingInfo = null
        onAdd(id, info)
    }

    fun dismiss() {
        if (pendingId >= 0) {
            host.deleteWidget(pendingId)
            pendingId = -1
            pendingInfo = null
        }
        onDismiss()
    }

    val configLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val id = pendingId
        val info = pendingInfo
        pendingId = -1
        pendingInfo = null
        if (id >= 0 && info != null) {
            if (result.resultCode == Activity.RESULT_CANCELED) {
                host.deleteWidget(id)
            } else {
                finishAdd(id, info)
            }
        }
    }

    fun launchConfigure(id: Int, info: AppWidgetProviderInfo): Boolean {
        val configure = host.configureIntent(info, id) ?: return false
        return runCatching { configLauncher.launch(configure) }.isSuccess
    }

    val bindLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val id = pendingId
        val info = pendingInfo
        if (id >= 0 && info != null) {
            val bound = host.providerInfo(id) != null || host.bind(id, info.provider)
            if (result.resultCode == Activity.RESULT_OK && bound) {
                if (!launchConfigure(id, info)) {
                    finishAdd(id, info)
                }
            } else {
                host.deleteWidget(id)
                pendingId = -1
                pendingInfo = null
                error = "Couldn't add ${info.loadLabel(context.packageManager)}"
            }
        }
    }

    fun startAdd(info: AppWidgetProviderInfo) {
        if (pendingId >= 0) return
        error = null
        val id = host.allocateId()
        pendingId = id
        pendingInfo = info
        if (host.bind(id, info.provider)) {
            if (!launchConfigure(id, info)) {
                finishAdd(id, info)
            }
        } else {
            val launched = runCatching {
                bindLauncher.launch(host.bindIntent(id, info.provider))
            }.isSuccess
            if (!launched) {
                host.deleteWidget(id)
                pendingId = -1
                pendingInfo = null
                error = "This device doesn't allow granting widget access"
            }
        }
    }

    Dialog(onDismissRequest = { dismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.20f),
                    shape = RoundedCornerShape(28.dp)
                )
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "System widgets",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Choose a widget from an installed app",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f)
                    )
                }
                IconButton(onClick = { dismiss() }) {
                    Icon(Icons.Filled.Close, contentDescription = "Close system widgets")
                }
            }

            if (error != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = error.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(10.dp))

            if (providers.isEmpty()) {
                Text(
                    text = "No app widgets are installed",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    placeholder = {
                        Text(
                            text = "Search widgets",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                    }
                )

                Spacer(Modifier.height(8.dp))

                if (filtered.isEmpty()) {
                    Text(
                        text = "No widgets match “${query.trim()}”",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 480.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(
                            filtered,
                            key = { index, entry -> "${entry.second.provider.flattenToString()}#$index" }
                        ) { _, entry ->
                            ProviderRow(info = entry.second, onAdd = { startAdd(entry.second) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderRow(
    info: AppWidgetProviderInfo,
    onAdd: () -> Unit
) {
    val context = LocalContext.current
    val title = remember(info.provider) {
        runCatching { info.loadLabel(context.packageManager) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: info.provider.flattenToShortString()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onAdd)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ProviderIcon(info)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = info.provider.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = "Add $title",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun ProviderIcon(info: AppWidgetProviderInfo) {
    val context = LocalContext.current
    val drawable = remember(info.provider) {
        runCatching {
            val resources = context.packageManager
                .getResourcesForApplication(info.provider.packageName)
            if (info.icon != 0) resources.getDrawable(info.icon, context.theme) else null
        }.getOrNull() ?: runCatching {
            context.packageManager.getApplicationIcon(info.provider.packageName)
        }.getOrNull()
    }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center
    ) {
        if (drawable != null) {
            AndroidView(
                factory = { ctx ->
                    ImageView(ctx).apply {
                        setImageDrawable(drawable)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                    }
                },
                modifier = Modifier.size(26.dp)
            )
        }
    }
}
