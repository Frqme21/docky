package com.docky.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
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
import com.docky.launcher.data.LauncherSettingsController
import com.docky.launcher.data.WallpaperController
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

/** Which panel the dock morphs into. */
private enum class Panel { Drawer, Wallpapers, Settings }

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
    wallpaperController: WallpaperController,
    settings: LauncherSettingsController,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val dark = isSystemInDarkTheme()

    var drawerOpen by remember { mutableStateOf(false) }
    // Which panel the expanded dock turns into.
    var panel by remember { mutableStateOf(Panel.Drawer) }
    // Set by the dock gesture, applied a frame later so the finishing pointer
    // events of the swipe can't land on the panel that's opening.
    var pendingPanel by remember { mutableStateOf<Panel?>(null) }
    var query by remember { mutableStateOf("") }

    // Staged morph animation. The app drawer (swipe up) uses the classic
    // "rise to the middle, then expand" motion. The side panels (swipe left =
    // wallpapers, swipe right = settings) do the swap: the icon dock slides out
    // left, a fresh empty dock slides in from the right, pauses, then expands.
    val swap = remember { Animatable(0f) }      // 0 = icon dock, 1 = empty dock (side panels only)
    val lift = remember { Animatable(0f) }      // rises from the dock slot to the middle (drawer only)
    val hExpand = remember { Animatable(0f) }   // horizontal expansion (unrounds corners)
    val vExpand = remember { Animatable(0f) }   // vertical expansion to full screen

    // Speed multiplier from settings: spring stiffness scales with speed², so
    // 2x feels twice as quick, 0.5x twice as slow.
    val speed = settings.animationSpeed.coerceIn(0.4f, 2.5f)
    val stiffnessScale = speed * speed
    fun springAt(dampingRatio: Float, stiffness: Float): SpringSpec<Float> =
        spring(dampingRatio = dampingRatio, stiffness = stiffness * stiffnessScale)
    val swapBeatMillis = (140f / speed).toLong()
    val liftBeatMillis = (120f / speed).toLong()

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

    LaunchedEffect(pendingPanel) {
        val next = pendingPanel ?: return@LaunchedEffect
        pendingPanel = null
        panel = next
        drawerOpen = true
    }

    LaunchedEffect(drawerOpen, panel) {
        val sidePanel = panel != Panel.Drawer
        if (drawerOpen) {
            if (sidePanel) {
                // Side panels: old dock exits left, fresh empty dock enters
                // from the right, then a tiny beat once it has landed.
                if (lift.value != 0f) lift.snapTo(0f)
                swap.animateTo(
                    targetValue = 1f,
                    animationSpec = springAt(dampingRatio = 0.90f, stiffness = 420f)
                )
                delay(swapBeatMillis)
            } else {
                // App drawer: no side swap, just rise to the middle.
                if (swap.value != 0f) swap.snapTo(0f)
                lift.animateTo(
                    targetValue = 1f,
                    animationSpec = springAt(dampingRatio = 0.90f, stiffness = 900f)
                )
                delay(liftBeatMillis)
            }
            // Unround the corners and expand horizontally to the edges.
            hExpand.animateTo(
                targetValue = 1f,
                animationSpec = springAt(dampingRatio = 0.86f, stiffness = 340f)
            )
            // Then expand vertically into the full-screen panel.
            vExpand.animateTo(
                targetValue = 1f,
                animationSpec = springAt(dampingRatio = 0.86f, stiffness = 300f)
            )
        } else {
            // Reverse the morph back down into the dock, then swap the icons
            // back in (empty dock slides out right, icon dock comes back in).
            vExpand.animateTo(
                targetValue = 0f,
                animationSpec = springAt(dampingRatio = 0.92f, stiffness = 550f)
            )
            hExpand.animateTo(
                targetValue = 0f,
                animationSpec = springAt(dampingRatio = 0.92f, stiffness = 550f)
            )
            if (sidePanel) {
                swap.animateTo(
                    targetValue = 0f,
                    animationSpec = springAt(dampingRatio = 0.95f, stiffness = 500f)
                )
            } else {
                lift.animateTo(
                    targetValue = 0f,
                    animationSpec = springAt(dampingRatio = 0.90f, stiffness = 550f)
                )
            }
        }
    }

    val swapProgress = swap.value.coerceIn(0f, 1f)
    val liftProgress = lift.value.coerceIn(0f, 1f)
    val hExpandProgress = hExpand.value.coerceIn(0f, 1f)
    val vExpandProgress = vExpand.value.coerceIn(0f, 1f)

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
        val closedHeight = settings.dockHeight.dp
        val tileSize = (closedHeight - 24.dp)
        val tileRadius = tileSize * (0.5f * settings.iconRoundness)
        val panelWidth = closedWidth + (maxWidth - closedWidth) * hExpandProgress
        val panelHeight = closedHeight + (maxHeight - closedHeight) * vExpandProgress
        // The dock can be nudged up or down from its normal resting spot.
        val closedCenterY = maxHeight - 24.dp - closedHeight / 2f - settings.dockOffset.dp
        // The drawer first rises to the middle (lift) and then expands; the
        // side panels expand straight to the middle.
        val centerProgress = maxOf(liftProgress, vExpandProgress)
        val centerY = closedCenterY +
            (maxHeight / 2f - closedCenterY) * centerProgress
        val panelTop = centerY - panelHeight / 2f
        // Unround the corners as the panel expands.
        val cornerRadius =
            settings.dockRoundness.dp * (1f - maxOf(hExpandProgress, vExpandProgress))
        val shape = RoundedCornerShape(cornerRadius)
        // The side swap mirrors depending on the gesture: swiping left (wallpapers)
        // sends the icon dock off to the LEFT and brings the fresh empty dock in
        // from the RIGHT; swiping right (settings) does the opposite. At the
        // midpoint the dock is fully off-screen, which is where the content
        // swaps. Closing runs this backwards.
        val swapDirection = if (panel == Panel.Settings) 1f else -1f
        val swapOffset = if (swapProgress < 0.5f) {
            maxWidth * swapDirection * (swapProgress / 0.5f)
        } else {
            maxWidth * (-swapDirection) * (1f - (swapProgress - 0.5f) / 0.5f)
        }
        val style = remember(dark, settings.blurRadius) {
            HazeStyle(
                backgroundColor = Color.Transparent,
                tints = listOf(
                    HazeTint(
                        Color.White.copy(alpha = if (dark) 0.16f else 0.42f)
                    )
                ),
                blurRadius = settings.blurRadius.dp,
                noiseFactor = 0.02f
            )
        }
        val blurEnabled = settings.blurRadius > 0f &&
            (vExpandProgress < 0.02f || vExpandProgress > 0.95f)
        val shadowModifier = if (vExpandProgress < 0.001f && hExpandProgress < 0.001f) {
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
                .offset(x = swapOffset, y = panelTop)
                .width(panelWidth)
                .height(panelHeight)
                .then(shadowModifier)
                .clip(shape)
                .hazeEffect(state = hazeState, style = style) {
                    this.blurEnabled = blurEnabled
                }
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.18f + 0.18f * vExpandProgress),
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

            if (vExpandProgress < 0.99f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(1f - vExpandProgress)
                        .graphicsLayer {
                            val scale = 1f + 0.04f * vExpandProgress
                            scaleX = scale
                            scaleY = scale
                        }
                        .pointerInput(Unit) {
                            var dx = 0f
                            var dy = 0f
                            detectDragGestures(
                                onDragStart = {
                                    dx = 0f
                                    dy = 0f
                                },
                                onDragEnd = {
                                    if (!drawerOpen) {
                                        if (abs(dx) > abs(dy)) {
                                            if (dx < -48f) {
                                                // Swipe left opens the wallpaper manager.
                                                pendingPanel = Panel.Wallpapers
                                            } else if (dx > 48f) {
                                                // Swipe right opens the settings panel.
                                                pendingPanel = Panel.Settings
                                            }
                                        } else if (dy < -56f) {
                                            // Swipe up opens the app drawer.
                                            pendingPanel = Panel.Drawer
                                        }
                                    }
                                }
                            ) { _, dragAmount ->
                                dx += dragAmount.x
                                dy += dragAmount.y
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // Icons are shown only for the original dock; once the
                    // swapped-in dock arrives it is intentionally empty.
                    if (swapProgress < 0.5f) {
                        DockRow(
                            entries = dockEntries,
                            tileSize = tileSize,
                            tileRadius = tileRadius,
                            gap = tileSize * 0.23f,
                            horizontalPadding = tileSize * 0.31f,
                            onAppClick = { app ->
                                keyboardController?.hide()
                                launchApp(context, app)
                                drawerOpen = false
                            }
                        )
                    }
                }
            }

            if (vExpandProgress > 0.01f) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(vExpandProgress)
                        .graphicsLayer {
                            val scale = 0.96f + 0.04f * vExpandProgress
                            scaleX = scale
                            scaleY = scale
                            translationY = (1f - vExpandProgress) * 16f
                        }
                        .statusBarsPadding()
                        .then(pullToCloseModifier)
                ) {
                    // Shared drag handle at the top of the panel.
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
                        if (panel == Panel.Drawer) {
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
                    }

                    when (panel) {
                        Panel.Wallpapers -> WallpaperManager(
                            controller = wallpaperController,
                            onClose = { drawerOpen = false },
                            modifier = Modifier.weight(1f)
                        )
                        Panel.Settings -> SettingsPanel(
                            settings = settings,
                            onClose = { drawerOpen = false },
                            modifier = Modifier.weight(1f)
                        )
                        Panel.Drawer -> LazyVerticalGrid(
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
