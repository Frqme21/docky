package com.docky.launcher.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

enum class WidgetType(
    val title: String,
    val subtitle: String,
    val defaultCols: Int,
    val defaultRows: Int,
    val minCols: Int,
    val maxCols: Int,
    val minRows: Int,
    val maxRows: Int
) {
    Clock("Clock", "Live time & date", 4, 2, 2, 4, 1, 3),
    Calendar("Calendar", "Day & date card", 2, 2, 1, 4, 1, 3),
    Battery("Battery", "Power & charging", 2, 1, 2, 4, 1, 2),
    Note("Quick Note", "Pin a note or reminder", 2, 2, 2, 4, 1, 4),
    Countdown("Countdown", "Days until an event", 2, 2, 2, 4, 1, 3),
    Timer("Focus Timer", "Tap to start or pause", 2, 2, 2, 4, 1, 3),
    Visualizer("Visualizer", "Live system audio", 4, 2, 2, 4, 1, 3),
    SystemWidget("System widget", "From another app", 2, 2, 1, 4, 1, 4)
}

enum class WidgetStyle(val label: String) {
    Glass("Glass"),
    Monet("Monet"),
    Minimal("Minimal")
}

enum class VisualizerShape(val label: String) {
    Bars("Bars"),
    Mirror("Mirror"),
    Wave("Wave")
}

data class PlacedWidget(
    val id: String,
    val type: WidgetType,
    val col: Int,
    val row: Int,
    val colSpan: Int = type.defaultCols,
    val rowSpan: Int = type.defaultRows,
    val style: WidgetStyle = WidgetStyle.Glass,
    val opacity: Float = 0.24f,
    val cornerRadius: Float = 24f,
    val title: String = defaultTitleFor(type),
    val body: String = defaultBodyFor(type),
    val targetEpochDay: Long = LocalDate.now().plusDays(7).toEpochDay(),
    val use24Hour: Boolean = true,
    val showSeconds: Boolean = false,
    val timerMinutes: Int = 25,
    val visualizerShape: VisualizerShape = VisualizerShape.Bars,
    val visualizerGlow: Boolean = true,
    val appWidgetId: Int = -1,
    val appWidgetProvider: String = ""
)

private fun defaultTitleFor(type: WidgetType): String = when (type) {
    WidgetType.Note -> "Note"
    WidgetType.Countdown -> "Weekend"
    WidgetType.Timer -> "Focus"
    WidgetType.SystemWidget -> "Widget"
    else -> type.title
}

private fun defaultBodyFor(type: WidgetType): String = when (type) {
    WidgetType.Note -> "Tap Customize to write anything here."
    else -> ""
}

class WidgetStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var widgets by mutableStateOf<List<PlacedWidget>>(emptyList())
        private set

    init {
        widgets = load()
    }

    fun addWidget(type: WidgetType): PlacedWidget {
        val (col, row) = findFirstOpenSpot(type.defaultCols, type.defaultRows)
        val created = PlacedWidget(
            id = UUID.randomUUID().toString(),
            type = type,
            col = col,
            row = row
        )
        widgets = widgets + created
        save()
        return created
    }

    /**
     * Places a bound Android app widget on the grid. The id/provider come from
     * [com.docky.launcher.widgets.SystemWidgetHost] once binding succeeds.
     */
    fun addSystemWidget(
        appWidgetId: Int,
        provider: String,
        colSpan: Int,
        rowSpan: Int
    ): PlacedWidget? {
        if (appWidgetId < 0) return null
        val cols = colSpan.coerceIn(
            WidgetType.SystemWidget.minCols,
            minOf(WidgetType.SystemWidget.maxCols, GRID_COLS)
        )
        val rows = rowSpan.coerceIn(
            WidgetType.SystemWidget.minRows,
            minOf(WidgetType.SystemWidget.maxRows, GRID_ROWS)
        )
        val (col, row) = findFirstOpenSpot(cols, rows)
        val created = PlacedWidget(
            id = UUID.randomUUID().toString(),
            type = WidgetType.SystemWidget,
            col = col,
            row = row,
            colSpan = cols,
            rowSpan = rows,
            style = WidgetStyle.Minimal,
            opacity = 0f,
            appWidgetId = appWidgetId,
            appWidgetProvider = provider
        )
        widgets = widgets + created
        save()
        return created
    }

    fun moveWidget(id: String, col: Int, row: Int) {
        updateWidget(id) { w ->
            w.copy(
                col = col.coerceIn(0, (GRID_COLS - w.colSpan).coerceAtLeast(0)),
                row = row.coerceIn(0, (GRID_ROWS - w.rowSpan).coerceAtLeast(0))
            )
        }
    }

    fun resizeWidget(id: String, colSpan: Int, rowSpan: Int) {
        updateWidget(id) { w ->
            val newCols = colSpan.coerceIn(w.type.minCols, minOf(w.type.maxCols, GRID_COLS))
            val newRows = rowSpan.coerceIn(w.type.minRows, minOf(w.type.maxRows, GRID_ROWS))
            w.copy(
                colSpan = newCols,
                rowSpan = newRows,
                col = w.col.coerceIn(0, (GRID_COLS - newCols).coerceAtLeast(0)),
                row = w.row.coerceIn(0, (GRID_ROWS - newRows).coerceAtLeast(0))
            )
        }
    }

    fun updateWidget(id: String, transform: (PlacedWidget) -> PlacedWidget) {
        var changed = false
        val updated = widgets.map { w ->
            if (w.id == id) {
                changed = true
                transform(w)
            } else {
                w
            }
        }
        if (changed) {
            widgets = updated
            save()
        }
    }

    fun removeWidget(id: String) {
        val next = widgets.filterNot { it.id == id }
        if (next.size != widgets.size) {
            widgets = next
            save()
        }
    }

    private fun findFirstOpenSpot(cols: Int, rows: Int): Pair<Int, Int> {
        for (r in 0..(GRID_ROWS - rows)) {
            for (c in 0..(GRID_COLS - cols)) {
                if (!overlapsAny(c, r, cols, rows)) {
                    return c to r
                }
            }
        }
        return 0 to 0
    }

    private fun overlapsAny(col: Int, row: Int, cols: Int, rows: Int): Boolean {
        val right = col + cols
        val bottom = row + rows
        return widgets.any { w ->
            col < w.col + w.colSpan &&
                right > w.col &&
                row < w.row + w.rowSpan &&
                bottom > w.row
        }
    }

    private fun save() {
        val array = JSONArray()
        widgets.forEach { w ->
            array.put(
                JSONObject().apply {
                    put("id", w.id)
                    put("type", w.type.name)
                    put("col", w.col)
                    put("row", w.row)
                    put("colSpan", w.colSpan)
                    put("rowSpan", w.rowSpan)
                    put("style", w.style.name)
                    put("opacity", w.opacity.toDouble())
                    put("cornerRadius", w.cornerRadius.toDouble())
                    put("title", w.title)
                    put("body", w.body)
                    put("targetEpochDay", w.targetEpochDay)
                    put("use24Hour", w.use24Hour)
                    put("showSeconds", w.showSeconds)
                    put("timerMinutes", w.timerMinutes)
                    put("visualizerShape", w.visualizerShape.name)
                    put("visualizerGlow", w.visualizerGlow)
                    put("appWidgetId", w.appWidgetId)
                    put("appWidgetProvider", w.appWidgetProvider)
                }
            )
        }
        prefs.edit().putString(KEY_WIDGETS, array.toString()).apply()
    }

    private fun load(): List<PlacedWidget> {
        val raw = prefs.getString(KEY_WIDGETS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val type = WidgetType.entries.firstOrNull {
                        it.name == obj.optString("type")
                    } ?: continue
                    val style = WidgetStyle.entries.firstOrNull {
                        it.name == obj.optString("style")
                    } ?: WidgetStyle.Glass
                    val visualizerShape = VisualizerShape.entries.firstOrNull {
                        it.name == obj.optString("visualizerShape")
                    } ?: VisualizerShape.Bars
                    val cols = obj.optInt("colSpan", type.defaultCols)
                        .coerceIn(type.minCols, minOf(type.maxCols, GRID_COLS))
                    val rows = obj.optInt("rowSpan", type.defaultRows)
                        .coerceIn(type.minRows, minOf(type.maxRows, GRID_ROWS))
                    add(
                        PlacedWidget(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            type = type,
                            col = obj.optInt("col", 0).coerceIn(0, (GRID_COLS - cols).coerceAtLeast(0)),
                            row = obj.optInt("row", 0).coerceIn(0, (GRID_ROWS - rows).coerceAtLeast(0)),
                            colSpan = cols,
                            rowSpan = rows,
                            style = style,
                            opacity = obj.optDouble("opacity", 0.24).toFloat().coerceIn(0f, 1f),
                            cornerRadius = obj.optDouble("cornerRadius", 24.0).toFloat().coerceIn(8f, 36f),
                            title = obj.optString("title", defaultTitleFor(type)),
                            body = obj.optString("body", defaultBodyFor(type)),
                            targetEpochDay = obj.optLong(
                                "targetEpochDay",
                                LocalDate.now().plusDays(7).toEpochDay()
                            ),
                            use24Hour = obj.optBoolean("use24Hour", true),
                            showSeconds = obj.optBoolean("showSeconds", false),
                            timerMinutes = obj.optInt("timerMinutes", 25).coerceIn(1, 120),
                            visualizerShape = visualizerShape,
                            visualizerGlow = obj.optBoolean("visualizerGlow", true),
                            appWidgetId = obj.optInt("appWidgetId", -1),
                            appWidgetProvider = obj.optString("appWidgetProvider", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        const val GRID_COLS = 4
        const val GRID_ROWS = 6
        private const val PREFS = "docky_widgets"
        private const val KEY_WIDGETS = "placed_widgets"
    }
}
