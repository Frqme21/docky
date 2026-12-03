package com.docky.launcher.data

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/** One entry in the wallpaper manager. */
data class WallpaperItem(
    val id: String,
    val label: String,
    val file: File? = null,
    /** Two or more ARGB colors used to draw a built-in gradient wallpaper. */
    val gradient: List<Int>? = null,
    val removable: Boolean = false
)

private val BuiltInWallpapers = listOf(
    WallpaperItem(
        id = "preset:aurora",
        label = "Aurora",
        gradient = listOf(0xFF0F2027.toInt(), 0xFF2C5364.toInt()),
        removable = true
    ),
    WallpaperItem(
        id = "preset:sunset",
        label = "Sunset",
        gradient = listOf(0xFFFF7E5F.toInt(), 0xFFFEB47B.toInt()),
        removable = true
    ),
    WallpaperItem(
        id = "preset:ocean",
        label = "Ocean",
        gradient = listOf(0xFF2193B0.toInt(), 0xFF6DD5ED.toInt()),
        removable = true
    ),
    WallpaperItem(
        id = "preset:grape",
        label = "Grape",
        gradient = listOf(0xFF41295A.toInt(), 0xFF2F0743.toInt()),
        removable = true
    ),
    WallpaperItem(
        id = "preset:forest",
        label = "Forest",
        gradient = listOf(0xFF134E5E.toInt(), 0xFF71B280.toInt()),
        removable = true
    ),
    WallpaperItem(
        id = "preset:mono",
        label = "Mono",
        gradient = listOf(0xFF232526.toInt(), 0xFF414345.toInt()),
        removable = true
    )
)

/** Shown when the collection is completely empty. */
private val FallbackWallpaper = WallpaperItem(
    id = "preset:default",
    label = "Default",
    gradient = listOf(0xFF101010.toInt(), 0xFF303030.toInt())
)

private const val PREFS = "docky_wallpapers"
private const val KEY_SELECTED = "selected_wallpaper"
private const val KEY_HIDDEN = "hidden_wallpapers"

/**
 * Holds the user's wallpaper collection (built-in gradients + imported images)
 * and the current selection, persisted across launches.
 */
class WallpaperController(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dir: File
        get() = File(context.filesDir, "wallpapers").apply { mkdirs() }

    var items by mutableStateOf<List<WallpaperItem>>(emptyList())
        private set

    var selectedId by mutableStateOf<String?>(null)
        private set

    /** True when at least one built-in preset has been removed and can be restored. */
    var canRestorePresets by mutableStateOf(false)
        private set

    init {
        selectedId = prefs.getString(KEY_SELECTED, null)
        refresh()
    }

    fun selectedItem(): WallpaperItem =
        items.firstOrNull { it.id == selectedId } ?: items.firstOrNull() ?: FallbackWallpaper

    fun isSelected(item: WallpaperItem): Boolean = item.id == selectedId

    fun refresh() {
        val hidden = prefs.getStringSet(KEY_HIDDEN, emptySet()).orEmpty()
        canRestorePresets = hidden.isNotEmpty()

        val uploaded = dir.listFiles { f -> f.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?.map {
                WallpaperItem(
                    id = "file:${it.name}",
                    label = it.nameWithoutExtension,
                    file = it,
                    removable = true
                )
            }
            ?: emptyList()

        val all = BuiltInWallpapers.filter { it.id !in hidden } + uploaded
        items = all

        if (all.isEmpty()) {
            selectedId = null
            prefs.edit().remove(KEY_SELECTED).apply()
        } else if (all.none { it.id == selectedId }) {
            selectedId = all.first().id
            prefs.edit().putString(KEY_SELECTED, selectedId).apply()
        }
    }

    /** Select a wallpaper for the launcher (and push imported ones to the system). */
    fun select(item: WallpaperItem) {
        selectedId = item.id
        prefs.edit().putString(KEY_SELECTED, item.id).apply()
        applyToSystem(item)
    }

    /** Copy an image picked via the document picker into app storage. */
    fun add(uri: Uri): WallpaperItem? {
        return try {
            val target = File(dir, "wallpaper_${System.currentTimeMillis()}.img")
            val stream = context.contentResolver.openInputStream(uri) ?: return null
            stream.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            refresh()
            items.firstOrNull { it.file == target }
        } catch (t: Throwable) {
            null
        }
    }

    /**
     * Remove a wallpaper. Imported images are deleted from app storage; built-in
     * presets are just hidden (they can be brought back with [restorePresets]).
     */
    fun remove(item: WallpaperItem) {
        if (!item.removable) return
        val file = item.file
        if (file != null) {
            file.delete()
        } else {
            val hidden = prefs.getStringSet(KEY_HIDDEN, emptySet()).orEmpty().toMutableSet()
            hidden.add(item.id)
            prefs.edit().putStringSet(KEY_HIDDEN, hidden).apply()
        }
        if (item.id == selectedId) selectedId = null
        refresh()
    }

    /** Bring back every built-in preset the user removed. */
    fun restorePresets() {
        prefs.edit().remove(KEY_HIDDEN).apply()
        refresh()
    }

    private fun applyToSystem(item: WallpaperItem) {
        val file = item.file ?: return
        scope.launch {
            runCatching {
                val bitmap = decodeSampled(file, 2048) ?: return@runCatching
                WallpaperManager.getInstance(context).setBitmap(bitmap)
            }
        }
    }
}

/** Decode an image file, downsampling so its largest side is at most [maxSizePx]. */
fun decodeSampled(file: File, maxSizePx: Int): Bitmap? {
    return try {
        if (maxSizePx <= 0) {
            BitmapFactory.decodeFile(file.absolutePath)
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            var sample = 1
            if (maxDim > 0) {
                while (maxDim / sample > maxSizePx) sample *= 2
            }
            BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )
        }
    } catch (t: Throwable) {
        null
    }
}
