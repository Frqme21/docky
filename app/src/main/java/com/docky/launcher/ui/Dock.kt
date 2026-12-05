package com.docky.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import android.content.ComponentName
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.docky.launcher.data.AppInfo
import com.docky.launcher.data.DockStore
import com.docky.launcher.data.LauncherSettingsController
import com.docky.launcher.data.WallpaperController
import com.docky.launcher.data.WidgetStore
import com.docky.launcher.data.launchApp
import com.docky.launcher.widgets.SystemWidgetHost
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private sealed interface DockEntry {
    data class Installed(val app: AppInfo) : DockEntry

    data class Demo(
        val label: String,
        val icon: ImageVector,
        val colors: List<Color>
    ) : DockEntry
}

/** Which panel the dock morphs into. */
private enum class Panel { Drawer, Wallpapers, Settings, Widgets }

/**
 * Circular/pill iris reveal expanding radially from the top-resting dock pill
 * until it covers the full screen.
 */
private class IrisRevealShape(
    private val progress: Float,
    private val originCenterYPx: Float,
    private val originWidthPx: Float,
    private val originHeightPx: Float,
    private val originCornerRadiusPx: Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        if (progress >= 0.995f) {
            return Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        }
        val cx = size.width / 2f
        val cy = originCenterYPx
        val fullRadius = hypot(cx, maxOf(cy, size.height - cy)) * 1.06f
        val halfW = (originWidthPx / 2f) + (fullRadius - originWidthPx / 2f) * progress
        val halfH = (originHeightPx / 2f) + (fullRadius - originHeightPx / 2f) * progress
        val radiusProgress = (progress * 1.6f).coerceIn(0f, 1f)
        val radius = originCornerRadiusPx + (fullRadius - originCornerRadiusPx) * radiusProgress
        val clampedRadius = CornerRadius(minOf(radius, halfW), minOf(radius, halfH))
        return Outline.Rounded(
            RoundRect(
                left = cx - halfW,
                top = cy - halfH,
                right = cx + halfW,
                bottom = cy + halfH,
                topLeftCornerRadius = clampedRadius,
                topRightCornerRadius = clampedRadius,
                bottomRightCornerRadius = clampedRadius,
                bottomLeftCornerRadius = clampedRadius
            )
        )
    }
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
    wallpaperController: WallpaperController,
    dockStore: DockStore,
    widgetStore: WidgetStore,
    systemWidgetHost: SystemWidgetHost,
    settings: LauncherSettingsController,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val dark = isSystemInDarkTheme()

    var drawerOpen by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf(Panel.Drawer) }
    var pendingPanel by remember { mutableStateOf<Panel?>(null) }
    var query by remember { mutableStateOf("") }

    // Dock editing draft state, seeded from the visible/stored dock when opened.
    var editingDock by remember { mutableStateOf(false) }
    var draftPackages by remember { mutableStateOf<List<ComponentName>>(emptyList()) }
    var draftSlotCount by remember { mutableStateOf(5) }

    fun openDockEditor() {
        val installed = allApps.mapTo(HashSet()) { it.componentName }
        val initialPackages = if (!dockStore.isCustomized) {
            dockApps.map { it.componentName }
        } else {
            dockStore.packages.filter { it in installed }
        }
        draftPackages = initialPackages
        draftSlotCount = maxOf(dockStore.slotCount, initialPackages.size).coerceIn(3, 8)
        editingDock = true
    }

    // Staged morph animation. The app drawer (swipe up) uses the classic
    // "rise to the middle, then expand" motion. The side panels (swipe left =
    // wallpapers, swipe right = settings) do the swap: the icon dock slides out
    // left/right, a fresh empty dock slides in, pauses, then expands. Swiping
    // down (widgets) drops the dock off the bottom, enters from the top, then
    // expands via an iris reveal.
    val swap = remember { Animatable(0f) }      // 0 = icon dock, 1 = empty dock (side panels only)
    val dropSwap = remember { Animatable(0f) }  // 0 = bottom dock, 1 = top empty pill (widgets only)
    val lift = remember { Animatable(0f) }      // rises from the dock slot to the middle (drawer only)
    val hExpand = remember { Animatable(0f) }   // horizontal expansion (unrounds corners)
    val vExpand = remember { Animatable(0f) }   // vertical / iris expansion to full screen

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

    // A HOME intent means "go to the home screen": close any open panel or
    // editor instead of resuming it, like a stock launcher.
    val homeRequests = HomeIntentBus.homeRequests
    LaunchedEffect(homeRequests) {
        if (homeRequests <= 0) return@LaunchedEffect
        pendingPanel = null
        drawerOpen = false
        editingDock = false
        query = ""
        keyboardController?.hide()
    }

    LaunchedEffect(drawerOpen, panel) {
        val sidePanel = panel == Panel.Wallpapers || panel == Panel.Settings
        val widgetsPanel = panel == Panel.Widgets
        if (drawerOpen) {
            when {
                widgetsPanel -> {
                    if (swap.value != 0f) swap.snapTo(0f)
                    if (lift.value != 0f) lift.snapTo(0f)
                    if (hExpand.value != 0f) hExpand.snapTo(0f)
                    dropSwap.animateTo(
                        targetValue = 1f,
                        animationSpec = springAt(dampingRatio = 0.90f, stiffness = 420f)
                    )
                    delay(swapBeatMillis)
                    vExpand.animateTo(
                        targetValue = 1f,
                        animationSpec = springAt(dampingRatio = 0.88f, stiffness = 260f)
                    )
                }
                sidePanel -> {
                    // Side panels: old dock exits left/right, fresh empty dock
                    // enters from the opposite side, then a tiny beat once landed.
                    if (lift.value != 0f) lift.snapTo(0f)
                    if (dropSwap.value != 0f) dropSwap.snapTo(0f)
                    swap.animateTo(
                        targetValue = 1f,
                        animationSpec = springAt(dampingRatio = 0.90f, stiffness = 420f)
                    )
                    delay(swapBeatMillis)
                    hExpand.animateTo(
                        targetValue = 1f,
                        animationSpec = springAt(dampingRatio = 0.86f, stiffness = 340f)
                    )
                    vExpand.animateTo(
                        targetValue = 1f,
                        animationSpec = springAt(dampingRatio = 0.86f, stiffness = 300f)
                    )
                }
                else -> {
                    // App drawer: no side swap, just rise to the middle.
                    if (swap.value != 0f) swap.snapTo(0f)
                    if (dropSwap.value != 0f) dropSwap.snapTo(0f)
                    lift.animateTo(
                        targetValue = 1f,
                        animationSpec = springAt(dampingRatio = 0.90f, stiffness = 900f)
                    )
                    delay(liftBeatMillis)
                    hExpand.animateTo(
                        targetValue = 1f,
                        animationSpec = springAt(dampingRatio = 0.86f, stiffness = 340f)
                    )
                    vExpand.animateTo(
                        targetValue = 1f,
                        animationSpec = springAt(dampingRatio = 0.86f, stiffness = 300f)
                    )
                }
            }
        } else {
            // Reverse the morph back into the dock pill.
            vExpand.animateTo(
                targetValue = 0f,
                animationSpec = springAt(dampingRatio = 0.92f, stiffness = 520f)
            )
            if (widgetsPanel) {
                if (hExpand.value != 0f) hExpand.snapTo(0f)
                dropSwap.animateTo(
                    targetValue = 0f,
                    animationSpec = springAt(dampingRatio = 0.95f, stiffness = 480f)
                )
            } else {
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
    }

    val swapProgress = swap.value.coerceIn(0f, 1f)
    val dropProgress = dropSwap.value.coerceIn(0f, 1f)
    val liftProgress = lift.value.coerceIn(0f, 1f)
    val hExpandProgress = hExpand.value.coerceIn(0f, 1f)
    val vExpandProgress = vExpand.value.coerceIn(0f, 1f)

    BackHandler(enabled = drawerOpen || editingDock) {
        if (editingDock) editingDock = false else drawerOpen = false
    }

    val dockEntries = remember(dockApps, dockStore.isCustomized) {
        if (!dockStore.isCustomized && dockApps.isEmpty()) {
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

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    BoxWithConstraints(
        modifier = modifier.clipToBounds(),
        contentAlignment = Alignment.TopCenter
    ) {
        val closedWidth = minOf(maxWidth * 0.94f, 520.dp)
        val closedHeight = settings.dockHeight.dp
        val tileSize = (closedHeight - 24.dp)
        val tileRadius = tileSize * (0.5f * settings.iconRoundness)
        // The dock can be nudged up or down from its normal resting spot.
        val closedCenterY = maxHeight - 24.dp - closedHeight / 2f - settings.dockOffset.dp
        val topCenterY = statusBarTop + 20.dp + closedHeight / 2f
        val isWidgetsPanel = panel == Panel.Widgets
        val isWidgetsIris = isWidgetsPanel && vExpandProgress > 0.001f

        val widgetCenterY = if (dropProgress < 0.5f) {
            val t = dropProgress / 0.5f
            closedCenterY + (maxHeight + closedHeight - closedCenterY) * t
        } else {
            val t = (dropProgress - 0.5f) / 0.5f
            -closedHeight + (topCenterY + closedHeight) * t
        }

        val panelWidth = when {
            isWidgetsIris -> maxWidth
            isWidgetsPanel -> closedWidth
            else -> closedWidth + (maxWidth - closedWidth) * hExpandProgress
        }
        val panelHeight = when {
            isWidgetsIris -> maxHeight
            isWidgetsPanel -> closedHeight
            else -> closedHeight + (maxHeight - closedHeight) * vExpandProgress
        }
        // The drawer first rises to the middle (lift) and then expands; the
        // side panels expand straight to the middle; widgets drop & enter from top.
        val centerProgress = maxOf(liftProgress, vExpandProgress)
        val centerY = closedCenterY +
            (maxHeight / 2f - closedCenterY) * centerProgress
        val panelTop = when {
            isWidgetsIris -> 0.dp
            isWidgetsPanel -> widgetCenterY - closedHeight / 2f
            else -> centerY - panelHeight / 2f
        }
        // Unround the corners as the panel expands (or use the iris shape for widgets).
        val cornerRadius =
            settings.dockRoundness.dp * (1f - maxOf(hExpandProgress, vExpandProgress))
        val shape: Shape = if (isWidgetsIris) {
            with(density) {
                IrisRevealShape(
                    progress = vExpandProgress,
                    originCenterYPx = topCenterY.toPx(),
                    originWidthPx = closedWidth.toPx(),
                    originHeightPx = closedHeight.toPx(),
                    originCornerRadiusPx = settings.dockRoundness.dp.toPx()
                )
            }
        } else {
            RoundedCornerShape(cornerRadius)
        }
        // The side swap mirrors depending on the gesture: swiping left (wallpapers)
        // sends the icon dock off to the LEFT and brings the fresh empty dock in
        // from the RIGHT; swiping right (settings) does the opposite. At the
        // midpoint the dock is fully off-screen, which is where the content
        // swaps. Closing runs this backwards.
        val swapDirection = if (panel == Panel.Settings) 1f else -1f
        val swapOffset = if (isWidgetsPanel) {
            0.dp
        } else if (swapProgress < 0.5f) {
            maxWidth * swapDirection * (swapProgress / 0.5f)
        } else {
            maxWidth * (-swapDirection) * (1f - (swapProgress - 0.5f) / 0.5f)
        }
        val panelAlpha = if (dark) 0.16f else 0.42f
        val dockAlpha = settings.dockOpacity
        val tintAlpha = dockAlpha + (maxOf(dockAlpha, panelAlpha) - dockAlpha) * vExpandProgress
        val opacityScale = (tintAlpha / 0.42f).coerceIn(0f, 1f)
        val style = remember(tintAlpha, settings.blurRadius) {
            HazeStyle(
                backgroundColor = Color.Transparent,
                tints = listOf(
                    HazeTint(
                        Color.White.copy(alpha = tintAlpha)
                    )
                ),
                blurRadius = settings.blurRadius.dp,
                noiseFactor = if (tintAlpha > 0.01f) 0.02f else 0f
            )
        }
        val blurEnabled = settings.blurRadius > 0f &&
            (vExpandProgress < 0.02f || vExpandProgress > 0.95f)
        val shadowElevation = (24.dp + 10.dp * liftProgress) * (dockAlpha / 0.35f).coerceIn(0f, 1f)
        val shadowModifier = if (vExpandProgress < 0.001f && hExpandProgress < 0.001f && shadowElevation > 0.5.dp) {
            Modifier.shadow(
                elevation = shadowElevation,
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
                    color = Color.White.copy(alpha = (0.18f * (0.35f + 0.65f * opacityScale)) + 0.18f * vExpandProgress),
                    shape = shape
                )
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.12f * opacityScale),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.05f * opacityScale)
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
                            detectTapGestures(
                                onLongPress = {
                                    if (!drawerOpen && !editingDock) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        openDockEditor()
                                    }
                                }
                            )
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
                                    if (!drawerOpen && !editingDock) {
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
                                        } else if (dy > 48f) {
                                            // Swipe down opens the widgets menu.
                                            pendingPanel = Panel.Widgets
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
                    if (swapProgress < 0.5f && dropProgress < 0.5f) {
                        if (dockEntries.isEmpty()) {
                            Text(
                                text = "Long-press to edit dock",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        } else {
                            val count = dockEntries.size
                            val horizontalPadding = tileSize * 0.31f
                            val baseGap = tileSize * 0.23f
                            val available = (closedWidth - horizontalPadding * 2).coerceAtLeast(tileSize)
                            val needed = tileSize * count + baseGap * (count - 1).coerceAtLeast(0)
                            val fitScale = if (needed > available) available / needed else 1f
                            val effectiveTileSize = tileSize * fitScale
                            val effectiveGap = baseGap * fitScale
                            val effectiveTileRadius = effectiveTileSize * (0.5f * settings.iconRoundness)

                            DockRow(
                                entries = dockEntries,
                                tileSize = effectiveTileSize,
                                tileRadius = effectiveTileRadius,
                                gap = effectiveGap,
                                horizontalPadding = horizontalPadding,
                                onAppClick = { app ->
                                    keyboardController?.hide()
                                    launchApp(context, app)
                                    drawerOpen = false
                                },
                                onLongPress = {
                                    if (!drawerOpen && !editingDock) {
                                        openDockEditor()
                                    }
                                }
                            )
                        }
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
                            wallpaper = wallpaperController.selectedItem(),
                            onClose = { drawerOpen = false },
                            modifier = Modifier.weight(1f)
                        )
                        Panel.Widgets -> WidgetsPanel(
                            placedCount = widgetStore.widgets.size,
                            wallpaper = wallpaperController.selectedItem(),
                            systemWidgetHost = systemWidgetHost,
                            onAddWidget = { type ->
                                widgetStore.addWidget(type)
                                drawerOpen = false
                            },
                            onAddSystemWidget = { id, info, cols, rows ->
                                widgetStore.addSystemWidget(
                                    appWidgetId = id,
                                    provider = info.provider.flattenToString(),
                                    colSpan = cols,
                                    rowSpan = rows
                                )
                                drawerOpen = false
                            },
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
                                        inDock = dockApps.any { it.componentName == app.componentName },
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

        // Dock edit overlay: slides up over everything when the dock pill is
        // long-pressed. Cancel discards the draft; Save commits to DockStore.
        if (editingDock) {
            DockEditOverlay(
                allApps = allApps,
                draftPackages = draftPackages,
                draftSlotCount = draftSlotCount,
                onToggle = { app ->
                    val cn = app.componentName
                    val existingIndex = draftPackages.indexOf(cn)
                    if (existingIndex >= 0) {
                        draftPackages = draftPackages.toMutableList().apply { removeAt(existingIndex) }.toList()
                    } else if (draftPackages.size < draftSlotCount) {
                        draftPackages = draftPackages + cn
                    }
                },
                onRemove = { index ->
                    if (index in draftPackages.indices) {
                        draftPackages = draftPackages.toMutableList().apply { removeAt(index) }.toList()
                    }
                },
                onMove = { from, to ->
                    if (from in draftPackages.indices && to in draftPackages.indices) {
                        val list = draftPackages.toMutableList()
                        val item = list.removeAt(from)
                        list.add(to, item)
                        draftPackages = list.toList()
                    }
                },
                onSlotCountChange = { newCount ->
                    val clamped = newCount.coerceIn(3, 8)
                    draftSlotCount = clamped
                    if (draftPackages.size > clamped) {
                        draftPackages = draftPackages.take(clamped)
                    }
                },
                onSave = {
                    keyboardController?.hide()
                    dockStore.commit(draftPackages, draftSlotCount)
                    editingDock = false
                },
                onCancel = {
                    keyboardController?.hide()
                    editingDock = false
                },
                modifier = Modifier.fillMaxSize()
            )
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
    onAppClick: (AppInfo) -> Unit,
    onLongPress: () -> Unit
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
                },
                onLongPress = onLongPress
            )
        }
    }
}

@Composable
private fun DockTile(
    entry: DockEntry,
    size: Dp,
    radius: Dp,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val shape = RoundedCornerShape(radius)
    val haptic = LocalHapticFeedback.current
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongPress by rememberUpdatedState(onLongPress)

    // Short tap launches; long-press opens the dock edit overlay. Cancels
    // cleanly if the finger moves past touch slop so dock swipes still work.
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "tileScale"
    )

    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    val touchSlop = viewConfiguration.touchSlop
                    val longPressMs = viewConfiguration.longPressTimeoutMillis
                    var movedTooFar = false
                    var lifted = false
                    try {
                        val timedOut = withTimeoutOrNull(longPressMs) {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    lifted = true
                                    break
                                }
                                if ((change.position - down.position).getDistance() > touchSlop) {
                                    movedTooFar = true
                                    break
                                }
                            }
                        } == null

                        if (lifted && !movedTooFar) {
                            pressed = false
                            currentOnClick()
                        } else if (timedOut && !movedTooFar && !lifted) {
                            pressed = false
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnLongPress()
                            // Swallow remaining events until lift so parent swipe doesn't fire.
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                if (!change.pressed) break
                            }
                        }
                    } finally {
                        pressed = false
                    }
                }
            }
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
    inDock: Boolean = false,
    onClick: () -> Unit
) {
    // Short tap launches; no long-press here (dock editing is triggered from
    // the dock pill, not app icons).
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "appScale"
    )

    Column(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(onClick = { pressed = true; onClick() })
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = app.icon,
                contentDescription = app.label,
                modifier = Modifier.matchParentSize()
            )
            if (inDock) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "In dock",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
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

/**
 * Dock editor sheet: long-press the dock pill to open this slide-up overlay.
 * Draft state (add / remove / drag-to-reorder / slot count) is held locally
 * until the user taps Save (commits to DockStore) or Cancel (discards).
 */
@Composable
private fun DockEditOverlay(
    allApps: List<AppInfo>,
    draftPackages: List<ComponentName>,
    draftSlotCount: Int,
    onToggle: (AppInfo) -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onSlotCountChange: (Int) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val dark = isSystemInDarkTheme()
    val byComponent = remember(allApps) { allApps.associateBy { it.componentName } }

    val cardBg = if (dark) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val textPrimary = if (dark) Color.White else Color(0xFF0F172A)
    val textSecondary = textPrimary.copy(alpha = 0.65f)
    val surfaceSubtle = textPrimary.copy(alpha = if (dark) 0.10f else 0.07f)
    val surfaceSelected = textPrimary.copy(alpha = if (dark) 0.18f else 0.12f)
    val borderSubtle = textPrimary.copy(alpha = 0.14f)
    val saveBg = if (dark) Color.White else Color(0xFF0F172A)
    val saveText = if (dark) Color(0xFF0F172A) else Color.White

    var query by remember { mutableStateOf("") }
    val filteredApps = remember(query, allApps) {
        if (query.isBlank()) {
            allApps
        } else {
            allApps.filter { it.label.contains(query, ignoreCase = true) }
        }
    }
    val inDraft = remember(draftPackages) { draftPackages.toSet() }
    val full = draftPackages.size >= draftSlotCount

    // Slide up over the wallpaper & dock.
    val slide = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        slide.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f)
        )
    }

    val gridState = rememberLazyGridState()

    Box(modifier.fillMaxSize()) {
        // Dim background: tapping outside the card cancels the edit.
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f * slide.value))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCancel
                )
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .graphicsLayer {
                    translationY = (1f - slide.value) * 320f
                    alpha = slide.value
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(0.88f)
                    .clip(RoundedCornerShape(28.dp))
                    .background(cardBg)
                    .border(1.dp, borderSubtle, RoundedCornerShape(28.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(20.dp)
            ) {
                // ---- Cancel / Save pills ----
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onCancel)
                            .background(surfaceSubtle)
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Cancel",
                            color = textPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "Edit Dock",
                        color = textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onSave)
                            .background(saveBg)
                            .padding(horizontal = 24.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Save",
                            color = saveText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                // ---- Slot count ----
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Slots (${draftPackages.size}/$draftSlotCount)",
                        color = textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val canDecrease = draftSlotCount > 3
                        val canIncrease = draftSlotCount < 8
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(surfaceSubtle)
                                .clickable(enabled = canDecrease) {
                                    onSlotCountChange((draftSlotCount - 1).coerceAtLeast(3))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "−",
                                color = textPrimary.copy(alpha = if (canDecrease) 1f else 0.35f),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = draftSlotCount.toString(),
                            color = textPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(26.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(surfaceSubtle)
                                .clickable(enabled = canIncrease) {
                                    onSlotCountChange((draftSlotCount + 1).coerceAtMost(8))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+",
                                color = textPrimary.copy(alpha = if (canIncrease) 1f else 0.35f),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // ---- Draft pill ----
                Text(
                    text = "Drag icons to reorder • Tap X to remove",
                    color = textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))

                var draggedKey by remember { mutableStateOf<ComponentName?>(null) }
                var dragOffset by remember { mutableFloatStateOf(0f) }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(surfaceSubtle, RoundedCornerShape(18.dp))
                        .padding(10.dp)
                ) {
                    val gap = 8.dp
                    val slotSize = minOf(
                        56.dp,
                        ((maxWidth - gap * (draftSlotCount - 1)) / draftSlotCount).coerceAtLeast(32.dp)
                    )
                    val iconSize = slotSize * 0.72f
                    val pitchPx = with(density) { (slotSize + gap).toPx() }
                    val currentOnMove by rememberUpdatedState(onMove)
                    val currentCount by rememberUpdatedState(draftPackages.size)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Filled slots: drag to reorder, tap X to remove.
                        draftPackages.forEachIndexed { index, cn ->
                            val app = byComponent[cn] ?: return@forEachIndexed
                            key(cn) {
                                val currentIndex by rememberUpdatedState(index)
                                val isDragging = draggedKey == cn
                                Box(
                                    modifier = Modifier
                                        .size(slotSize)
                                        .zIndex(if (isDragging) 1f else 0f)
                                        .pointerInput(cn) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    draggedKey = cn
                                                    dragOffset = 0f
                                                },
                                                onDragEnd = {
                                                    if (draggedKey == cn) {
                                                        val move = (dragOffset / pitchPx).roundToInt()
                                                        val targetIndex = (currentIndex + move)
                                                            .coerceIn(0, (currentCount - 1).coerceAtLeast(0))
                                                        if (targetIndex != currentIndex) {
                                                            currentOnMove(currentIndex, targetIndex)
                                                        }
                                                    }
                                                    draggedKey = null
                                                    dragOffset = 0f
                                                },
                                                onDragCancel = {
                                                    draggedKey = null
                                                    dragOffset = 0f
                                                }
                                            ) { change, dragAmount ->
                                                change.consume()
                                                dragOffset += dragAmount.x
                                            }
                                        }
                                        .graphicsLayer {
                                            translationX = if (isDragging) dragOffset else 0f
                                            scaleX = if (isDragging) 1.08f else 1f
                                            scaleY = if (isDragging) 1.08f else 1f
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = app.icon,
                                        contentDescription = app.label,
                                        modifier = Modifier
                                            .size(iconSize)
                                            .clip(RoundedCornerShape(iconSize * 0.28f))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFEF4444))
                                            .clickable { onRemove(currentIndex) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove from dock",
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Empty-slot placeholders.
                        val emptyCount = (draftSlotCount - draftPackages.size).coerceAtLeast(0)
                        repeat(emptyCount) {
                            Box(
                                modifier = Modifier
                                    .size(slotSize)
                                    .background(surfaceSubtle, RoundedCornerShape(12.dp))
                                    .border(1.dp, borderSubtle, RoundedCornerShape(12.dp))
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // ---- Search + app picker ----
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    placeholder = { Text("Search apps", color = textSecondary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = textSecondary
                        )
                    },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = surfaceSelected,
                        unfocusedContainerColor = surfaceSubtle,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        cursorColor = textPrimary,
                        focusedTextColor = textPrimary,
                        unfocusedTextColor = textPrimary,
                        focusedPlaceholderColor = textSecondary,
                        unfocusedPlaceholderColor = textSecondary
                    )
                )

                Spacer(Modifier.height(14.dp))

                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 76.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredApps.isEmpty()) {
                        item {
                            Text(
                                text = "No apps found",
                                color = textSecondary,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        items(filteredApps, key = { it.componentName }) { app ->
                            val selected = inDraft.contains(app.componentName)
                            val enabled = selected || !full
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) surfaceSelected else surfaceSubtle)
                                    .clickable(enabled = enabled) { onToggle(app) }
                                    .alpha(if (enabled) 1f else 0.45f)
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = app.icon,
                                        contentDescription = app.label,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF10B981)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "In dock",
                                                tint = Color.White,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = app.label,
                                    color = textPrimary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                if (full) {
                    Text(
                        text = "Dock is full ($draftSlotCount slots) — tap an app with ✓ or X to remove",
                        color = textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                }
            }
        }
    }
}
