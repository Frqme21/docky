package com.docky.launcher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.docky.launcher.audio.VISUALIZER_BANDS
import com.docky.launcher.audio.VisualizerState
import com.docky.launcher.audio.VisualizerStatus
import com.docky.launcher.data.MonetPalette
import com.docky.launcher.data.PlacedWidget
import com.docky.launcher.data.VisualizerShape
import com.docky.launcher.data.WallpaperItem
import com.docky.launcher.data.WidgetStore
import com.docky.launcher.data.WidgetStyle
import com.docky.launcher.data.WidgetType
import com.docky.launcher.data.monetWidgetPalette
import com.docky.launcher.widgets.SystemWidgetHost
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

@Composable
fun HomeWidgetsLayer(
    widgetStore: WidgetStore,
    visualizerState: VisualizerState,
    systemWidgetHost: SystemWidgetHost,
    hazeState: HazeState,
    wallpaper: WallpaperItem?,
    bottomClearance: Dp,
    blurRadius: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    var selectedId by remember { mutableStateOf<String?>(null) }
    var customizingId by remember { mutableStateOf<String?>(null) }

    fun removeWidget(widget: PlacedWidget) {
        if (widget.type == WidgetType.SystemWidget && widget.appWidgetId >= 0) {
            systemWidgetHost.deleteWidget(widget.appWidgetId)
        }
        widgetStore.removeWidget(widget.id)
    }

    // Drop entries that were never bound (or were saved incompletely).
    LaunchedEffect(widgetStore.widgets) {
        widgetStore.widgets
            .filter {
                it.type == WidgetType.SystemWidget &&
                    (it.appWidgetId < 0 || it.appWidgetProvider.isBlank())
            }
            .forEach { widgetStore.removeWidget(it.id) }
    }

    // Going home clears any widget selection or open customize sheet.
    val homeRequests = HomeIntentBus.homeRequests
    LaunchedEffect(homeRequests) {
        if (homeRequests <= 0) return@LaunchedEffect
        selectedId = null
        customizingId = null
    }

    var monetPalette by remember { mutableStateOf<MonetPalette?>(null) }
    LaunchedEffect(context, wallpaper?.id, dark) {
        monetPalette = withContext(Dispatchers.IO) {
            monetWidgetPalette(context, wallpaper, dark)
        }
    }

    BackHandler(enabled = selectedId != null || customizingId != null) {
        if (customizingId != null) {
            customizingId = null
        } else {
            selectedId = null
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = bottomClearance)
            .pointerInput(selectedId) {
                if (selectedId != null) {
                    detectTapGestures(onTap = { selectedId = null })
                }
            }
    ) {
        val gap = 10.dp
        val cellWidth = ((maxWidth - gap * (WidgetStore.GRID_COLS - 1)) / WidgetStore.GRID_COLS)
            .coerceAtLeast(48.dp)
        val cellHeight = ((maxHeight - gap * (WidgetStore.GRID_ROWS - 1)) / WidgetStore.GRID_ROWS)
            .coerceAtLeast(48.dp)

        val cellWidthPx = with(density) { cellWidth.toPx() }
        val cellHeightPx = with(density) { cellHeight.toPx() }
        val gapPx = with(density) { gap.toPx() }
        val stepXPx = cellWidthPx + gapPx
        val stepYPx = cellHeightPx + gapPx

        widgetStore.widgets.forEach { widget ->
            key(widget.id) {
                val isSelected = selectedId == widget.id
                val currentWidget by rememberUpdatedState(widget)

                var dragDx by remember { mutableFloatStateOf(0f) }
                var dragDy by remember { mutableFloatStateOf(0f) }
                var isDragging by remember { mutableStateOf(false) }

                var resizeDx by remember { mutableFloatStateOf(0f) }
                var resizeDy by remember { mutableFloatStateOf(0f) }
                var isResizing by remember { mutableStateOf(false) }

                val baseWidth = cellWidth * widget.colSpan + gap * (widget.colSpan - 1)
                val baseHeight = cellHeight * widget.rowSpan + gap * (widget.rowSpan - 1)
                val previewWidth = if (isResizing) {
                    with(density) { (baseWidth.toPx() + resizeDx).coerceAtLeast(cellWidthPx).toDp() }
                } else {
                    baseWidth
                }
                val previewHeight = if (isResizing) {
                    with(density) { (baseHeight.toPx() + resizeDy).coerceAtLeast(cellHeightPx).toDp() }
                } else {
                    baseHeight
                }

                val originX = (widget.col * stepXPx).roundToInt()
                val originY = (widget.row * stepYPx).roundToInt()

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = originX + (if (isDragging) dragDx.roundToInt() else 0),
                                y = originY + (if (isDragging) dragDy.roundToInt() else 0)
                            )
                        }
                        .size(width = previewWidth, height = previewHeight)
                        .zIndex(if (isSelected || isDragging || isResizing) 2f else 0f)
                        .graphicsLayer {
                            val s = if (isDragging) 1.03f else 1f
                            scaleX = s
                            scaleY = s
                        }
                        .pointerInput(widget.id) {
                            detectTapGestures(
                                onLongPress = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectedId = currentWidget.id
                                },
                                onTap = {
                                    if (selectedId != null) {
                                        selectedId = if (selectedId == currentWidget.id) {
                                            customizingId = currentWidget.id
                                            currentWidget.id
                                        } else {
                                            null
                                        }
                                    } else if (currentWidget.type == WidgetType.Note) {
                                        customizingId = currentWidget.id
                                    }
                                }
                            )
                        }
                        .then(
                            if (isSelected) {
                                Modifier.pointerInput(widget.id, stepXPx, stepYPx) {
                                    detectDragGestures(
                                        onDragStart = {
                                            isDragging = true
                                            dragDx = 0f
                                            dragDy = 0f
                                        },
                                        onDragEnd = {
                                            val w = currentWidget
                                            val targetCol = (w.col + (dragDx / stepXPx).roundToInt())
                                                .coerceIn(0, WidgetStore.GRID_COLS - w.colSpan)
                                            val targetRow = (w.row + (dragDy / stepYPx).roundToInt())
                                                .coerceIn(0, WidgetStore.GRID_ROWS - w.rowSpan)
                                            widgetStore.moveWidget(w.id, targetCol, targetRow)
                                            isDragging = false
                                            dragDx = 0f
                                            dragDy = 0f
                                        },
                                        onDragCancel = {
                                            isDragging = false
                                            dragDx = 0f
                                            dragDy = 0f
                                        }
                                    ) { change, dragAmount ->
                                        change.consume()
                                        dragDx += dragAmount.x
                                        dragDy += dragAmount.y
                                    }
                                }
                            } else {
                                Modifier
                            }
                        )
                ) {
                    WidgetCard(
                        widget = widget,
                        hazeState = hazeState,
                        blurRadius = blurRadius,
                        monetPalette = monetPalette,
                        visualizerState = visualizerState,
                        systemWidgetHost = systemWidgetHost,
                        interactive = !isSelected,
                        isSelected = isSelected,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (widget.type == WidgetType.SystemWidget) {
                        if (isSelected) {
                            // Block the hosted view while it is being moved so
                            // widget-internal scrolling doesn't eat the drag.
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {}
                                    )
                            )
                        } else {
                            // Small grip: hosted widgets consume their own
                            // touches, so this is the reliable way to grab one.
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x990F172A))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedId = widget.id
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "Edit ${widget.title}",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    if (isSelected) {
                        // Top-right Edit + Remove controls
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xCC0F172A))
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable { customizingId = widget.id },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Customize widget",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (selectedId == widget.id) selectedId = null
                                        removeWidget(widget)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Remove widget",
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        // Bottom-right corner resize handle
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(0xCC0F172A))
                                .pointerInput(widget.id, stepXPx, stepYPx) {
                                    detectDragGestures(
                                        onDragStart = {
                                            isResizing = true
                                            resizeDx = 0f
                                            resizeDy = 0f
                                        },
                                        onDragEnd = {
                                            val w = currentWidget
                                            val newCols = (w.colSpan + (resizeDx / stepXPx).roundToInt())
                                                .coerceIn(w.type.minCols, minOf(w.type.maxCols, WidgetStore.GRID_COLS))
                                            val newRows = (w.rowSpan + (resizeDy / stepYPx).roundToInt())
                                                .coerceIn(w.type.minRows, minOf(w.type.maxRows, WidgetStore.GRID_ROWS))
                                            widgetStore.resizeWidget(w.id, newCols, newRows)
                                            isResizing = false
                                            resizeDx = 0f
                                            resizeDy = 0f
                                        },
                                        onDragCancel = {
                                            isResizing = false
                                            resizeDx = 0f
                                            resizeDy = 0f
                                        }
                                    ) { change, dragAmount ->
                                        change.consume()
                                        resizeDx += dragAmount.x
                                        resizeDy += dragAmount.y
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(12.dp)) {
                                drawLine(
                                    color = Color.White,
                                    start = Offset(size.width * 0.25f, size.height),
                                    end = Offset(size.width, size.height * 0.25f),
                                    strokeWidth = 2.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = Color.White,
                                    start = Offset(size.width * 0.65f, size.height),
                                    end = Offset(size.width, size.height * 0.65f),
                                    strokeWidth = 2.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val editingWidget = widgetStore.widgets.firstOrNull { it.id == customizingId }
    if (editingWidget != null) {
        WidgetCustomizeSheet(
            widget = editingWidget,
            visualizerState = visualizerState,
            onUpdate = { transform -> widgetStore.updateWidget(editingWidget.id, transform) },
            onResize = { cols, rows -> widgetStore.resizeWidget(editingWidget.id, cols, rows) },
            onDelete = {
                customizingId = null
                if (selectedId == editingWidget.id) selectedId = null
                removeWidget(editingWidget)
            },
            onDismiss = { customizingId = null }
        )
    }
}

@Composable
fun WidgetCard(
    widget: PlacedWidget,
    hazeState: HazeState?,
    blurRadius: Float,
    monetPalette: MonetPalette?,
    visualizerState: VisualizerState? = null,
    systemWidgetHost: SystemWidgetHost? = null,
    interactive: Boolean,
    isSelected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(widget.cornerRadius.dp)

    val bgColor: Color
    val primaryText: Color
    val secondaryText: Color
    val accentColor: Color
    val useHaze: Boolean

    when (widget.style) {
        WidgetStyle.Glass -> {
            bgColor = Color.White.copy(alpha = widget.opacity)
            primaryText = if (dark) Color.White else Color(0xFF0F172A)
            secondaryText = primaryText.copy(alpha = 0.72f)
            accentColor = if (monetPalette != null) Color(monetPalette.accentRgb) else primaryText
            useHaze = hazeState != null
        }
        WidgetStyle.Monet -> {
            val container = monetPalette?.containerRgb ?: if (dark) 0xFF1E293B.toInt() else 0xFFE2E8F0.toInt()
            val onContainer = monetPalette?.onContainerRgb ?: if (dark) 0xFFF8FAFC.toInt() else 0xFF0F172A.toInt()
            val accent = monetPalette?.accentRgb ?: onContainer
            val monetAlpha = (0.30f + 0.70f * widget.opacity).coerceIn(0f, 1f)
            bgColor = Color(container).copy(alpha = monetAlpha)
            primaryText = Color(onContainer)
            secondaryText = primaryText.copy(alpha = 0.76f)
            accentColor = Color(accent)
            useHaze = false
        }
        WidgetStyle.Minimal -> {
            bgColor = Color.Transparent
            primaryText = Color.White
            secondaryText = Color.White.copy(alpha = 0.80f)
            accentColor = if (monetPalette != null) Color(monetPalette.accentRgb) else Color.White
            useHaze = false
        }
    }

    val hazeStyle = remember(bgColor, blurRadius) {
        HazeStyle(
            backgroundColor = Color.Transparent,
            tints = listOf(HazeTint(bgColor)),
            blurRadius = blurRadius.dp,
            noiseFactor = if (widget.opacity > 0.01f) 0.02f else 0f
        )
    }

    val borderColor = when {
        isSelected -> Color.White.copy(alpha = 0.85f)
        widget.style == WidgetStyle.Minimal -> Color.Transparent
        else -> Color.White.copy(alpha = (0.14f + 0.16f * widget.opacity).coerceIn(0.08f, 0.35f))
    }

    val cardModifier = modifier
        .clip(shape)
        .then(
            if (useHaze && hazeState != null) {
                Modifier.hazeEffect(state = hazeState, style = hazeStyle) {
                    this.blurEnabled = blurRadius > 0f
                }
            } else {
                Modifier.background(bgColor, shape)
            }
        )
        .then(
            if (borderColor != Color.Transparent) {
                Modifier.border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = borderColor,
                    shape = shape
                )
            } else {
                Modifier
            }
        )

    if (widget.type == WidgetType.SystemWidget) {
        Box(
            modifier = modifier
                .clip(shape)
                .then(
                    if (isSelected) {
                        Modifier.border(2.dp, Color.White.copy(alpha = 0.85f), shape)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (systemWidgetHost == null || widget.appWidgetId < 0) {
                Text(
                    text = "Widget unavailable",
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                SystemWidgetContent(
                    widget = widget,
                    host = systemWidgetHost,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    } else if (widget.type == WidgetType.Visualizer) {
        Box(
            modifier = cardModifier,
            contentAlignment = Alignment.Center
        ) {
            VisualizerWidgetContent(
                widget = widget,
                accent = accentColor,
                state = visualizerState,
                interactive = interactive
            )
        }
    } else {
        Box(
            modifier = cardModifier.padding(14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            when (widget.type) {
                WidgetType.Clock -> ClockWidgetContent(widget, primaryText, secondaryText)
                WidgetType.Calendar -> CalendarWidgetContent(primaryText, secondaryText, accentColor)
                WidgetType.Battery -> BatteryWidgetContent(primaryText, secondaryText, accentColor)
                WidgetType.Note -> NoteWidgetContent(widget, primaryText, secondaryText)
                WidgetType.Countdown -> CountdownWidgetContent(widget, primaryText, secondaryText, accentColor)
                WidgetType.Timer -> TimerWidgetContent(widget, primaryText, secondaryText, accentColor, interactive)
                WidgetType.Visualizer, WidgetType.SystemWidget -> Unit
            }
        }
    }
}

@Composable
private fun SystemWidgetContent(
    widget: PlacedWidget,
    host: SystemWidgetHost,
    modifier: Modifier = Modifier
) {
    val id = widget.appWidgetId
    val density = LocalDensity.current
    var lastWidth by remember(id) { mutableIntStateOf(0) }
    var lastHeight by remember(id) { mutableIntStateOf(0) }

    AndroidView(
        modifier = modifier.onSizeChanged { size ->
            if (size.width <= 0 || size.height <= 0) return@onSizeChanged
            val widthDp = with(density) { size.width.toDp().value.roundToInt() }
            val heightDp = with(density) { size.height.toDp().value.roundToInt() }
            if (widthDp != lastWidth || heightDp != lastHeight) {
                lastWidth = widthDp
                lastHeight = heightDp
                host.updateSize(id, widthDp, heightDp)
            }
        },
        factory = { ctx ->
            host.createView(id) ?: android.widget.TextView(ctx).apply {
                text = "Widget unavailable"
                gravity = android.view.Gravity.CENTER
                setTextColor(android.graphics.Color.WHITE)
                textSize = 12f
            }
        }
    )
}

@Composable
private fun ClockWidgetContent(
    widget: PlacedWidget,
    primaryText: Color,
    secondaryText: Color
) {
    var now by remember { mutableStateOf(LocalTime.now()) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(widget.showSeconds) {
        while (true) {
            now = LocalTime.now()
            today = LocalDate.now()
            delay(if (widget.showSeconds) 1000L else 5000L)
        }
    }

    val timePattern = remember(widget.use24Hour, widget.showSeconds) {
        when {
            widget.use24Hour && widget.showSeconds -> "HH:mm:ss"
            widget.use24Hour -> "HH:mm"
            widget.showSeconds -> "h:mm:ss a"
            else -> "h:mm a"
        }
    }
    val timeText = remember(now, timePattern) {
        now.format(DateTimeFormatter.ofPattern(timePattern))
    }
    val dateText = remember(today) {
        today.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compact = maxHeight < 96.dp
        val timeSize = if (compact) 28.sp else if (maxWidth > 220.dp) 44.sp else 32.sp
        val showDate = !compact || maxWidth > 180.dp
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = timeText,
                color = primaryText,
                fontSize = timeSize,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            if (showDate) {
                Text(
                    text = dateText,
                    color = secondaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CalendarWidgetContent(
    primaryText: Color,
    secondaryText: Color,
    accentColor: Color
) {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            delay(60_000L)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compact = maxHeight < 90.dp
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = today.format(DateTimeFormatter.ofPattern("EEEE")).uppercase(),
                color = accentColor,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = today.dayOfMonth.toString(),
                color = primaryText,
                fontSize = if (compact) 26.sp else 40.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (!compact) {
                Text(
                    text = today.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                    color = secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BatteryWidgetContent(
    primaryText: Color,
    secondaryText: Color,
    accentColor: Color
) {
    val context = LocalContext.current
    var level by remember { mutableIntStateOf(100) }
    var charging by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent == null) return
                val rawLevel = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                if (rawLevel >= 0 && scale > 0) {
                    level = ((rawLevel * 100f) / scale).roundToInt().coerceIn(0, 100)
                }
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
            }
        }
        val sticky = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        receiver.onReceive(context, sticky)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = "$level%",
                color = primaryText,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = if (charging) "Charging" else "Battery",
                color = secondaryText,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(primaryText.copy(alpha = 0.16f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((level / 100f).coerceIn(0.04f, 1f))
                    .clip(RoundedCornerShape(50))
                    .background(accentColor)
            )
        }
    }
}

@Composable
private fun NoteWidgetContent(
    widget: PlacedWidget,
    primaryText: Color,
    secondaryText: Color
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Top
    ) {
        Text(
            text = widget.title.ifBlank { "Note" },
            color = primaryText,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = widget.body.ifBlank { "Tap to write a note" },
            color = secondaryText,
            style = MaterialTheme.typography.bodySmall,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CountdownWidgetContent(
    widget: PlacedWidget,
    primaryText: Color,
    secondaryText: Color,
    accentColor: Color
) {
    val today = LocalDate.now()
    val target = LocalDate.ofEpochDay(widget.targetEpochDay)
    val days = ChronoUnit.DAYS.between(today, target)

    val countLabel = when {
        days > 0L -> "${days}d"
        days == 0L -> "Today"
        else -> "+${-days}d"
    }
    val subtitle = when {
        days > 1L -> "$days days left"
        days == 1L -> "Tomorrow"
        days == 0L -> "Happening today"
        else -> "${-days} days ago"
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = widget.title.ifBlank { "Countdown" },
            color = accentColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = countLabel,
            color = primaryText,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = subtitle,
            color = secondaryText,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TimerWidgetContent(
    widget: PlacedWidget,
    primaryText: Color,
    secondaryText: Color,
    accentColor: Color,
    interactive: Boolean
) {
    val totalSeconds = (widget.timerMinutes.coerceIn(1, 120)) * 60
    var remaining by remember(widget.id, widget.timerMinutes) { mutableIntStateOf(totalSeconds) }
    var running by remember(widget.id) { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running && remaining > 0) {
            delay(1000L)
            remaining--
            if (remaining <= 0) {
                running = false
            }
        }
    }

    val mins = remaining / 60
    val secs = remaining % 60
    val formatted = remember(mins, secs) { "%02d:%02d".format(mins, secs) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (running) "Focusing" else "Focus Timer",
            color = accentColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = formatted,
            color = primaryText,
            fontSize = 28.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accentColor.copy(alpha = 0.22f))
                    .clickable(enabled = interactive) {
                        if (remaining <= 0) remaining = totalSeconds
                        running = !running
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!running) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Start timer",
                            tint = primaryText,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = if (running) "Pause" else "Start",
                        color = primaryText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(primaryText.copy(alpha = 0.12f))
                    .clickable(enabled = interactive) {
                        running = false
                        remaining = totalSeconds
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Reset timer",
                    tint = secondaryText,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

private val PreviewVisualizerBands = FloatArray(VISUALIZER_BANDS) { i ->
    val center = (VISUALIZER_BANDS - 1) / 2f
    val dist = kotlin.math.abs(i - center) / center
    val wave = 0.35f + 0.35f * kotlin.math.cos(i * 0.7f)
    ((1f - dist * 0.65f) * wave).coerceIn(0.08f, 0.92f)
}

@Composable
private fun VisualizerWidgetContent(
    widget: PlacedWidget,
    accent: Color,
    state: VisualizerState?,
    interactive: Boolean
) {
    val bands = state?.bands ?: PreviewVisualizerBands
    val peaks = state?.peaks ?: PreviewVisualizerBands
    val bass = state?.bass ?: 0.35f

    Box(modifier = Modifier.fillMaxSize()) {
        if (widget.visualizerGlow && widget.style != WidgetStyle.Minimal) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val radius = size.minDimension * (0.55f + bass * 0.6f)
                val center = Offset(size.width / 2f, size.height + radius * 0.35f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.12f + bass * 0.32f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            when (widget.visualizerShape) {
                VisualizerShape.Bars -> drawVisualizerBars(bands, peaks, accent)
                VisualizerShape.Mirror -> drawVisualizerMirror(bands, accent)
                VisualizerShape.Wave -> drawVisualizerWave(bands, accent)
            }
        }

        val prompt: Pair<String, () -> Unit>? = if (state != null) {
            when {
                state.status == VisualizerStatus.NO_PERMISSION ->
                    "Tap for audio access" to state::enableAudio
                state.projectionNeeded && !state.projectionActive ->
                    "Enable system audio" to state::enableSystemAudio
                else -> null
            }
        } else {
            null
        }
        if (prompt != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.50f))
                    .clickable(enabled = interactive, onClick = prompt.second)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = prompt.first,
                    color = Color.White.copy(alpha = 0.90f),
                    fontSize = 11.sp
                )
            }
        }
    }
}

private fun DrawScope.visualizerBarGeometry(): Pair<Float, Float> {
    val inset = 10.dp.toPx()
    val width = (size.width - inset * 2f).coerceAtLeast(1f)
    val slot = width / VISUALIZER_BANDS
    return inset to slot
}

private fun DrawScope.drawVisualizerBars(
    bands: FloatArray,
    peaks: FloatArray,
    accent: Color
) {
    val (left, slot) = visualizerBarGeometry()
    val top = 14.dp.toPx()
    val bottom = size.height
    val usable = (bottom - top).coerceAtLeast(1f)
    val barWidth = (slot * 0.62f).coerceAtLeast(1.5f)
    val brush = Brush.verticalGradient(
        colors = listOf(accent, accent.copy(alpha = 0.34f)),
        startY = top,
        endY = bottom
    )
    for (i in bands.indices) {
        val height = bands[i] * usable
        if (height <= 0f) continue
        val x = left + i * slot + (slot - barWidth) / 2f
        drawRoundRect(
            brush = brush,
            topLeft = Offset(x, bottom - height),
            size = Size(barWidth, height),
            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
        )
        val peak = peaks[i]
        if (peak > 0.02f) {
            val dotY = bottom - (peak * usable).coerceAtMost(usable) - 4.dp.toPx()
            drawCircle(
                color = accent.copy(alpha = 0.9f),
                radius = (barWidth * 0.34f).coerceAtLeast(1f),
                center = Offset(x + barWidth / 2f, dotY)
            )
        }
    }
}

private fun DrawScope.drawVisualizerMirror(bands: FloatArray, accent: Color) {
    val (left, slot) = visualizerBarGeometry()
    val middle = size.height / 2f
    val halfHeight = (middle - 14.dp.toPx()).coerceAtLeast(1f)
    val barWidth = (slot * 0.62f).coerceAtLeast(1.5f)
    val brush = Brush.verticalGradient(
        colors = listOf(
            accent.copy(alpha = 0.42f),
            accent,
            accent.copy(alpha = 0.42f)
        ),
        startY = middle - halfHeight,
        endY = middle + halfHeight
    )
    for (i in bands.indices) {
        val height = bands[i] * halfHeight
        if (height <= 0f) continue
        val x = left + i * slot + (slot - barWidth) / 2f
        drawRoundRect(
            brush = brush,
            topLeft = Offset(x, middle - height),
            size = Size(barWidth, height * 2f),
            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
        )
    }
}

private fun DrawScope.drawVisualizerWave(bands: FloatArray, accent: Color) {
    if (bands.isEmpty()) return
    val inset = 10.dp.toPx()
    val top = 14.dp.toPx()
    val bottom = size.height
    val usable = (bottom - top).coerceAtLeast(1f)
    val span = (size.width - inset * 2f).coerceAtLeast(1f)
    val step = span / bands.size

    val points = ArrayList<Offset>(bands.size + 2)
    points.add(Offset(inset, bottom - bands[0] * usable))
    bands.forEachIndexed { index, value ->
        points.add(Offset(inset + (index + 0.5f) * step, bottom - value * usable))
    }
    points.add(Offset(inset + span, bottom - bands[bands.size - 1] * usable))

    val ridge = ridgePath(points, baseline = null)
    val fill = ridgePath(points, baseline = bottom)
    drawPath(
        path = fill,
        brush = Brush.verticalGradient(
            colors = listOf(accent.copy(alpha = 0.45f), accent.copy(alpha = 0.02f)),
            startY = bottom - usable,
            endY = bottom
        )
    )
    drawPath(
        path = ridge,
        color = accent.copy(alpha = 0.95f),
        style = Stroke(
            width = 1.6.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

private fun ridgePath(points: List<Offset>, baseline: Float?): Path = Path().apply {
    moveTo(points[0].x, points[0].y)
    for (i in 0 until points.size - 1) {
        val p0 = points[(i - 1).coerceAtLeast(0)]
        val p1 = points[i]
        val p2 = points[i + 1]
        val p3 = points[(i + 2).coerceAtMost(points.size - 1)]
        cubicTo(
            p1.x + (p2.x - p0.x) / 6f,
            p1.y + (p2.y - p0.y) / 6f,
            p2.x - (p3.x - p1.x) / 6f,
            p2.y - (p3.y - p1.y) / 6f,
            p2.x,
            p2.y
        )
    }
    if (baseline != null) {
        lineTo(points.last().x, baseline)
        lineTo(points.first().x, baseline)
        close()
    }
}

@Composable
private fun WidgetCustomizeSheet(
    widget: PlacedWidget,
    visualizerState: VisualizerState? = null,
    onUpdate: ((PlacedWidget) -> PlacedWidget) -> Unit,
    onResize: (Int, Int) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val cardBg = if (dark) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val textPrimary = if (dark) Color.White else Color(0xFF0F172A)
    val textSecondary = textPrimary.copy(alpha = 0.65f)
    val surfaceSubtle = textPrimary.copy(alpha = if (dark) 0.10f else 0.07f)
    val borderSubtle = textPrimary.copy(alpha = 0.14f)
    val doneBg = if (dark) Color.White else Color(0xFF0F172A)
    val doneText = if (dark) Color(0xFF0F172A) else Color.White

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(cardBg)
                    .border(1.dp, borderSubtle, RoundedCornerShape(28.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444).copy(alpha = 0.16f))
                            .clickable(onClick = onDelete),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete widget",
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "Customize ${widget.type.title}",
                        color = textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(doneBg)
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Done",
                            color = doneText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Style selector (system widgets draw their own background)
                if (widget.type != WidgetType.SystemWidget) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Style",
                            color = textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(surfaceSubtle)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            WidgetStyle.entries.forEach { option ->
                                val selected = widget.style == option
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) doneBg else Color.Transparent)
                                        .clickable { onUpdate { it.copy(style = option) } }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = option.label,
                                        color = if (selected) doneText else textPrimary,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }

                // Size steppers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SizeStepper(
                        label = "Width",
                        value = widget.colSpan,
                        min = widget.type.minCols,
                        max = minOf(widget.type.maxCols, WidgetStore.GRID_COLS),
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        surfaceSubtle = surfaceSubtle,
                        onChange = { onResize(it, widget.rowSpan) },
                        modifier = Modifier.weight(1f)
                    )
                    SizeStepper(
                        label = "Height",
                        value = widget.rowSpan,
                        min = widget.type.minRows,
                        max = minOf(widget.type.maxRows, WidgetStore.GRID_ROWS),
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        surfaceSubtle = surfaceSubtle,
                        onChange = { onResize(widget.colSpan, it) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Opacity & roundness
                if (widget.type != WidgetType.SystemWidget) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Opacity", color = textSecondary, style = MaterialTheme.typography.bodySmall)
                            Text("${(widget.opacity * 100).roundToInt()}%", color = textPrimary, style = MaterialTheme.typography.labelMedium)
                        }
                        Slider(
                            value = widget.opacity,
                            onValueChange = { value -> onUpdate { it.copy(opacity = value) } },
                            valueRange = 0f..1f
                        )
                    }
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Roundness", color = textSecondary, style = MaterialTheme.typography.bodySmall)
                        Text("${widget.cornerRadius.roundToInt()} dp", color = textPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                    Slider(
                        value = widget.cornerRadius,
                        onValueChange = { value -> onUpdate { it.copy(cornerRadius = value) } },
                        valueRange = 8f..36f
                    )
                }

                // Type-specific options
                when (widget.type) {
                    WidgetType.Clock -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("24-hour clock", color = textPrimary, style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = widget.use24Hour,
                                onCheckedChange = { checked -> onUpdate { it.copy(use24Hour = checked) } }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Show seconds", color = textPrimary, style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = widget.showSeconds,
                                onCheckedChange = { checked -> onUpdate { it.copy(showSeconds = checked) } }
                            )
                        }
                    }

                    WidgetType.Note -> {
                        TextField(
                            value = widget.title,
                            onValueChange = { value -> onUpdate { it.copy(title = value) } },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            label = { Text("Title") },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = surfaceSubtle,
                                unfocusedContainerColor = surfaceSubtle,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedTextColor = textPrimary,
                                unfocusedTextColor = textPrimary
                            )
                        )
                        TextField(
                            value = widget.body,
                            onValueChange = { value -> onUpdate { it.copy(body = value) } },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            label = { Text("Note text") },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = surfaceSubtle,
                                unfocusedContainerColor = surfaceSubtle,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedTextColor = textPrimary,
                                unfocusedTextColor = textPrimary
                            )
                        )
                    }

                    WidgetType.Countdown -> {
                        TextField(
                            value = widget.title,
                            onValueChange = { value -> onUpdate { it.copy(title = value) } },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            label = { Text("Event name") },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = surfaceSubtle,
                                unfocusedContainerColor = surfaceSubtle,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedTextColor = textPrimary,
                                unfocusedTextColor = textPrimary
                            )
                        )
                        val targetDate = LocalDate.ofEpochDay(widget.targetEpochDay)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = targetDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy")),
                                color = textPrimary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(-7L to "-7d", -1L to "-1d", 1L to "+1d", 7L to "+7d").forEach { (delta, label) ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(surfaceSubtle)
                                            .clickable {
                                                onUpdate { it.copy(targetEpochDay = it.targetEpochDay + delta) }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            color = textPrimary,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }

                    WidgetType.Timer -> {
                        Text(
                            text = "Duration",
                            color = textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(5, 15, 25, 45, 60).forEach { mins ->
                                val selected = widget.timerMinutes == mins
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) doneBg else surfaceSubtle)
                                        .clickable { onUpdate { it.copy(timerMinutes = mins) } }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "${mins}m",
                                        color = if (selected) doneText else textPrimary,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }

                    WidgetType.Visualizer -> {
                        Text(
                            text = "Shape",
                            color = textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VisualizerShape.entries.forEach { shapeOption ->
                                val selected = widget.visualizerShape == shapeOption
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) doneBg else surfaceSubtle)
                                        .clickable { onUpdate { it.copy(visualizerShape = shapeOption) } }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = shapeOption.label,
                                        color = if (selected) doneText else textPrimary,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Bass glow", color = textPrimary, style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = widget.visualizerGlow,
                                onCheckedChange = { checked -> onUpdate { it.copy(visualizerGlow = checked) } }
                            )
                        }
                        if (visualizerState != null) {
                            when {
                                visualizerState.status == VisualizerStatus.NO_PERMISSION -> {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(surfaceSubtle)
                                            .clickable { visualizerState.enableAudio() }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "Grant audio access",
                                            color = textPrimary,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                                !visualizerState.projectionActive -> {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(surfaceSubtle)
                                            .clickable { visualizerState.enableSystemAudio() }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "Enable system audio capture",
                                            color = textPrimary,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    WidgetType.SystemWidget -> {
                        Text(
                            text = "This widget is provided by another app. Resize it here or open the app to configure it.",
                            color = textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    WidgetType.Calendar, WidgetType.Battery -> Unit
                }
            }
        }
    }
}

@Composable
private fun SizeStepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    textPrimary: Color,
    textSecondary: Color,
    surfaceSubtle: Color,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = textSecondary, style = MaterialTheme.typography.bodySmall)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val canDec = value > min
            val canInc = value < max
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(surfaceSubtle)
                    .clickable(enabled = canDec) { onChange(value - 1) },
                contentAlignment = Alignment.Center
            ) {
                Text("−", color = textPrimary.copy(alpha = if (canDec) 1f else 0.35f))
            }
            Text(
                text = value.toString(),
                color = textPrimary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.width(18.dp),
                textAlign = TextAlign.Center
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(surfaceSubtle)
                    .clickable(enabled = canInc) { onChange(value + 1) },
                contentAlignment = Alignment.Center
            ) {
                Text("+", color = textPrimary.copy(alpha = if (canInc) 1f else 0.35f))
            }
        }
    }
}
