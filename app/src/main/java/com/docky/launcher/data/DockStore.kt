package com.docky.launcher.data

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Remembers the ordered list of dock apps and the slot count, identified by
 * component name so it survives app updates.
 */
class DockStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("docky_dock", Context.MODE_PRIVATE)
    private val KEY_ORDER = "dock_order"
    private val KEY_SLOTS = "dock_slots"
    private val KEY_CUSTOMIZED = "dock_customized"

    /** Ordered component names currently committed to the dock. */
    var packages by mutableStateOf<List<ComponentName>>(emptyList())
        private set

    /** How many slots the dock has (empty slots show as placeholders). */
    var slotCount by mutableStateOf(5)
        private set

    /** Whether the user has explicitly saved a dock layout. */
    var isCustomized by mutableStateOf(false)
        private set

    init {
        packages = (prefs.getString(KEY_ORDER, "") ?: "")
            .split("|").filter { it.isNotEmpty() }
            .mapNotNull { ComponentName.unflattenFromString(it) }
        slotCount = prefs.getInt(KEY_SLOTS, 5).coerceIn(3, 8)
        isCustomized = prefs.getBoolean(KEY_CUSTOMIZED, false) || packages.isNotEmpty()
    }

    /** Persist a new package order + slot count. */
    fun commit(packages: List<ComponentName>, slotCount: Int) {
        this.packages = packages.toList()
        this.slotCount = slotCount.coerceIn(3, 8)
        this.isCustomized = true
        prefs.edit()
            .putString(KEY_ORDER, this.packages.joinToString("|") { it.flattenToString() })
            .putInt(KEY_SLOTS, this.slotCount)
            .putBoolean(KEY_CUSTOMIZED, true)
            .apply()
    }

    fun contains(app: AppInfo): Boolean = packages.contains(app.componentName)

    fun reset() {
        packages = emptyList()
        slotCount = 5
        isCustomized = false
        prefs.edit()
            .remove(KEY_ORDER)
            .remove(KEY_SLOTS)
            .remove(KEY_CUSTOMIZED)
            .apply()
    }
}
