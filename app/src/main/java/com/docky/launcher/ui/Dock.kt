package com.docky.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.docky.launcher.data.AppInfo
import com.docky.launcher.data.launchApp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot

private sealed interface DockEntry {
    data class Installed(val app: AppInfo) : DockEntry

    data class Demo(
        val label: String,
        val icon: ImageVector,
        val colors: List<Color>
    ) : DockEntry
}

private val DemoDockApps = listOf(
    DockEntry.Demo(
        label = "Phone",
        icon = Icons.Filled.Call,
        colors = listOf(Color(0xFF4ADE80), Color(0xFF0F766E))
    ),
    DockEntry.Demo(
        label = "Email",
        icon = Icons.Filled.Email,
        colors = listOf(Color(0xFF60A5FA), Color(0xFF2563EB))
    ),
    DockEntry.Demo(
        label = "Search",
        icon = Icons.Filled.Search,
        colors = listOf(Color(0xFFA78BFA), Color(0xFF6D28D9))
    ),
    DockEntry.Demo(
        label = "Media",
        icon = Icons.Filled.PlayArrow,
        colors = listOf(Color(0xFFFB7185), Color(0xFFBE123C))
    ),
    DockEntry.Demo(
        label = "Settings",
        icon = Icons.Filled.Settings,
        colors = listOf(Color(0xFF94A3B8), Color(0xFF334155))
    )
)

@Composable
fun Dock(
    hazeState: HazeState,
    dockApps: List<AppInfo>,
    allApps: List<AppInfo>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val dark = isSystemInDarkTheme()

    var drawerOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val lift = remember { Animatable(0f) }
    val expand = remember { Animatable(0f) }

    // Grid scroll state, used to only allow pull-to-close when at the top.
    val gridState = rememberLazyGridState()
    val atTop = remember(gridState) {
        derivedStateOf {
            gridState.firstVisibleItemIndex == 0 &&
                gridState.firstVisibleItemScrollOffset == 0
        }
    }

    // Pull-down-to-close. This runs on the ancestor of the grid in the Initial
    // pointer pass, so it sees the touch before the LazyVerticalGrid's own scroll
    // handling. That's what lets us claim a downward pull over the app icons
    // (the grid would otherwise consume it as a scroll/overscroll). Only a
    // downward, mostly-vertical pull while the grid is at the very top is claimed;
    // everything else is left to the grid so normal scrolling still works.
    val closeThresholdPx = with(density) { 64.dp.toPx() }
    val pullToCloseModifier = Modifier.pointerInput(closeThresholdPx) {
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial
            )
            var totalDx = 0f
            var totalDy = 0f
            var claimed = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val dx = change.position.x - change.previousPosition.x
                val dy = change.position.y - change.previousPosition.y

                if (!claimed) {
                    // Leave everything to the grid unless it's at the top.
                    if (!atTop.value) break
                    totalDx += dx
                    totalDy += dy
                    // Wait until the gesture clears touch slop, then decide
                    // whether it's a downward vertical pull worth claiming.
                    if (hypot(totalDx, totalDy) > viewConfiguration.touchSlop) {
                        if (totalDy > 0f && abs(totalDy) >= abs(totalDx)) {
                            claimed = true
                        } else {
                            break
                        }
                    }
                } else {
                    totalDy += dy
                }

                if (claimed) {
                    // Stop the grid from scrolling/stretching under the pull.
                    change.consume()
                    if (totalDy > closeThresholdPx) {
                        drawerOpen = false
                        break
                    }
                }
            }
        }
    }

    LaunchedEffect(drawerOpen) {
        if (drawerOpen) {
            lift.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.90f,
                    stiffness = 900f
                )
            )
            delay(120)
            expand.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = 320f
                )
            )
        } else {
            expand.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.90f,
                    stiffness = 550f
                )
            )
            lift.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.90f,
                    stiffness = 550f
                )
            )
        }
    }

    val liftProgress = lift.value.coerceIn(0f, 1f)
    val expandProgress = expand.value.coerceIn(0f, 1f)

    BackHandler(enabled = drawerOpen) {
        drawerOpen = false
    }

    val dockEntries = remember(dockApps) {
        if (dockApps.isEmpty()) {
            DemoDockApps
        } else {
            dockApps.map { DockEntry.Installed(it) }
        }
    }
    val filteredApps = remember(query, allApps) {
        if (query.isBlank()) {
            allApps
        } else {
            allApps.filter { it.label.contains(query, ignoreCase = true) }
        }
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter
    ) {
        val closedWidth = minOf(maxWidth * 0.94f, 520.dp)
        val compact = closedWidth < 380.dp
        val closedHeight = if (compact) 66.dp else 76.dp
        val panelWidth = closedWidth + (maxWidth - closedWidth) * expandProgress
        val panelHeight = closedHeight + (maxHeight - closedHeight) * expandProgress
        val closedCenterY = maxHeight - 24.dp - closedHeight / 2f
        val centerY = closedCenterY +
            (maxHeight / 2f - closedCenterY) * liftProgress
        val panelTop = centerY - panelHeight / 2f
        val cornerRadius = 26.dp * (1f - expandProgress)
        val shape = RoundedCornerShape(cornerRadius)
        val style = remember(dark) {
            HazeStyle(
                backgroundColor = Color.Transparent,
                tints = listOf(
                    HazeTint(
                        Color.White.copy(alpha = if (dark) 0.16f else 0.42f)
                    )
                ),
                blurRadius = 30.dp,
                noiseFactor = 0.02f
            )
        }
        val blurEnabled = expandProgress < 0.02f || expandProgress > 0.95f
        val shadowModifier = if (expandProgress < 0.001f) {
            Modifier.shadow(
                elevation = 24.dp + 10.dp * liftProgress,
                shape = shape,
                clip = false
            )
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .offset(y = panelTop)
                .width(panelWidth)
                .height(panelHeight)
                .then(shadowModifier)
                .clip(shape)
                .hazeEffect(state = hazeState, style = style) {
                    this.blurEnabled = blurEnabled
                }
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.18f + 0.18f * expandProgress),
                    shape = shape
                )
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.12f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.05f)
                            )
                        )
                    )
            )

            if (expandProgress < 0.99f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(1f - expandProgress)
                        .graphicsLayer {
                            val scale = 1f + 0.04f * liftProgress
                            scaleX = scale
                            scaleY = scale
                        }
                        .pointerInput(Unit) {
                            var dragY = 0f
                            detectVerticalDragGestures(
                                onDragStart = { dragY = 0f },
                                onDragEnd = {
                                    if (dragY < -56f) drawerOpen = true
                                }
                            ) { _, dragAmount ->
                                dragY += dragAmount
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    DockRow(
                        entries = dockEntries,
                        tileSize = if (compact) 44.dp else 52.dp,
                        tileRadius = if (compact) 13.dp else 16.dp,
                        gap = if (compact) 8.dp else 12.dp,
                        horizontalPadding = if (compact) 12.dp else 16.dp,
                        onAppClick = { app ->
                            keyboardController?.hide()
                            launchApp(context, app)
                            drawerOpen = false
                        }
                    )
                }
            }

            if (expandProgress > 0.01f) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(expandProgress)
                        .graphicsLayer {
                            val scale = 0.96f + 0.04f * expandProgress
                            scaleX = scale
                            scaleY = scale
                            translationY = (1f - expandProgress) * 16f
                        }
                        .statusBarsPadding()
                        .then(pullToCloseModifier)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.55f))
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(18.dp),
                                singleLine = true,
                                placeholder = { Text("Search apps") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = null
                                    )
                                },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.White.copy(
                                        alpha = if (dark) 0.10f else 0.42f
                                    ),
                                    unfocusedContainerColor = Color.White.copy(
                                        alpha = if (dark) 0.08f else 0.32f
                                    ),
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    disabledIndicatorColor = Color.Transparent,
                                    cursorColor = MaterialTheme.colorScheme.onSurface,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurface.copy(
                                        alpha = 0.62f
                                    ),
                                    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurface.copy(
                                        alpha = 0.62f
                                    )
                                )
                            )
                            IconButton(onClick = { drawerOpen = false }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close drawer"
                                )
                            }
                        }
                    }

                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = 76.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            horizontal = 16.dp,
                            vertical = 8.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (filteredApps.isEmpty()) {
                            item {
                                Text(
                                    text = "No launchable apps found",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            items(filteredApps, key = { it.componentName }) { app ->
                                AppGridItem(
                                    app = app,
                                    onClick = {
                                        keyboardController?.hide()
                                        launchApp(context, app)
                                        drawerOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockRow(
    entries: List<DockEntry>,
    tileSize: Dp,
    tileRadius: Dp,
    gap: Dp,
    horizontalPadding: Dp,
    onAppClick: (AppInfo) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(
            space = gap,
            alignment = Alignment.CenterHorizontally
        ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        entries.forEach { entry ->
            DockTile(
                entry = entry,
                size = tileSize,
                radius = tileRadius,
                onClick = {
                    if (entry is DockEntry.Installed) {
                        onAppClick(entry.app)
                    }
                }
            )
        }
    }
}

@Composable
private fun DockTile(
    entry: DockEntry,
    size: Dp,
    radius: Dp,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(radius)

    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .clickable(onClick = onClick)
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.24f),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        when (entry) {
            is DockEntry.Installed -> Image(
                bitmap = entry.app.icon,
                contentDescription = entry.app.label,
                modifier = Modifier.matchParentSize()
            )

            is DockEntry.Demo -> Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Brush.linearGradient(entry.colors)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = entry.label,
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.46f)
                )
            }
        }
    }
}

@Composable
private fun AppGridItem(
    app: AppInfo,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Image(
            bitmap = app.icon,
            contentDescription = app.label,
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.08f))
        )
        Text(
            text = app.label,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
