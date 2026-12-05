package com.docky.launcher.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * User-tunable launcher look and feel. Every value is persisted in
 * SharedPreferences so it survives restarts, and is exposed as Compose state so
 * the dock updates live while the settings panel is open.
 */
class LauncherSettingsController(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Height of the closed dock, in dp. */
    var dockHeight by mutableFloatStateOf(
        prefs.getFloat(KEY_DOCK_HEIGHT, DOCK_HEIGHT_DEFAULT)
    )
        private set

    /** 0 = square icons, 1 = fully circular icons. */
    var iconRoundness by mutableFloatStateOf(
        prefs.getFloat(KEY_ICON_ROUNDNESS, ICON_ROUNDNESS_DEFAULT)
    )
        private set

    /** Corner radius of the closed dock, in dp. */
    var dockRoundness by mutableFloatStateOf(
        prefs.getFloat(KEY_DOCK_ROUNDNESS, DOCK_ROUNDNESS_DEFAULT)
    )
        private set

    /** How far the dock sits above its normal spot, in dp (positive = higher). */
    var dockOffset by mutableFloatStateOf(
        prefs.getFloat(KEY_DOCK_OFFSET, DOCK_OFFSET_DEFAULT)
    )
        private set

    /** Multiplier for the open/close morph animation (0.5x = slower, 2x = faster). */
    var animationSpeed by mutableFloatStateOf(
        prefs.getFloat(KEY_ANIMATION_SPEED, ANIMATION_SPEED_DEFAULT)
    )
        private set

    /** Backdrop blur radius of the dock/panel, in dp. */
    var blurRadius by mutableFloatStateOf(
        prefs.getFloat(KEY_BLUR_RADIUS, BLUR_RADIUS_DEFAULT)
    )
        private set

    /** Black overlay on top of the wallpaper, 0..1. */
    var wallpaperDim by mutableFloatStateOf(
        prefs.getFloat(KEY_WALLPAPER_DIM, WALLPAPER_DIM_DEFAULT)
    )
        private set

    /** White glass tint opacity of the closed dock, 0..1. */
    var dockOpacity by mutableFloatStateOf(
        prefs.getFloat(KEY_DOCK_OPACITY, DOCK_OPACITY_DEFAULT)
    )
        private set

    /** Whether to render app icons with Android's wallpaper-themed monochrome style. */
    var themedIcons by mutableStateOf(
        prefs.getBoolean(KEY_THEMED_ICONS, THEMED_ICONS_DEFAULT)
    )
        private set

    fun updateDockHeight(value: Float) {
        dockHeight = value.coerceIn(DOCK_HEIGHT_MIN, DOCK_HEIGHT_MAX)
        prefs.edit().putFloat(KEY_DOCK_HEIGHT, dockHeight).apply()
    }

    fun updateIconRoundness(value: Float) {
        iconRoundness = value.coerceIn(ICON_ROUNDNESS_MIN, ICON_ROUNDNESS_MAX)
        prefs.edit().putFloat(KEY_ICON_ROUNDNESS, iconRoundness).apply()
    }

    fun updateDockRoundness(value: Float) {
        dockRoundness = value.coerceIn(DOCK_ROUNDNESS_MIN, DOCK_ROUNDNESS_MAX)
        prefs.edit().putFloat(KEY_DOCK_ROUNDNESS, dockRoundness).apply()
    }

    fun updateDockOffset(value: Float) {
        dockOffset = value.coerceIn(DOCK_OFFSET_MIN, DOCK_OFFSET_MAX)
        prefs.edit().putFloat(KEY_DOCK_OFFSET, dockOffset).apply()
    }

    fun updateAnimationSpeed(value: Float) {
        animationSpeed = value.coerceIn(ANIMATION_SPEED_MIN, ANIMATION_SPEED_MAX)
        prefs.edit().putFloat(KEY_ANIMATION_SPEED, animationSpeed).apply()
    }

    fun updateBlurRadius(value: Float) {
        blurRadius = value.coerceIn(BLUR_RADIUS_MIN, BLUR_RADIUS_MAX)
        prefs.edit().putFloat(KEY_BLUR_RADIUS, blurRadius).apply()
    }

    fun updateWallpaperDim(value: Float) {
        wallpaperDim = value.coerceIn(WALLPAPER_DIM_MIN, WALLPAPER_DIM_MAX)
        prefs.edit().putFloat(KEY_WALLPAPER_DIM, wallpaperDim).apply()
    }

    fun updateDockOpacity(value: Float) {
        dockOpacity = value.coerceIn(DOCK_OPACITY_MIN, DOCK_OPACITY_MAX)
        prefs.edit().putFloat(KEY_DOCK_OPACITY, dockOpacity).apply()
    }

    fun updateThemedIcons(enabled: Boolean) {
        themedIcons = enabled
        prefs.edit().putBoolean(KEY_THEMED_ICONS, themedIcons).apply()
    }

    fun reset() {
        updateDockHeight(DOCK_HEIGHT_DEFAULT)
        updateIconRoundness(ICON_ROUNDNESS_DEFAULT)
        updateDockRoundness(DOCK_ROUNDNESS_DEFAULT)
        updateDockOffset(DOCK_OFFSET_DEFAULT)
        updateAnimationSpeed(ANIMATION_SPEED_DEFAULT)
        updateBlurRadius(BLUR_RADIUS_DEFAULT)
        updateWallpaperDim(WALLPAPER_DIM_DEFAULT)
        updateDockOpacity(DOCK_OPACITY_DEFAULT)
        updateThemedIcons(THEMED_ICONS_DEFAULT)
    }

    companion object {
        private const val PREFS = "docky_settings"

        private const val KEY_DOCK_HEIGHT = "dock_height"
        private const val KEY_ICON_ROUNDNESS = "icon_roundness"
        private const val KEY_DOCK_ROUNDNESS = "dock_roundness"
        private const val KEY_DOCK_OFFSET = "dock_offset"
        private const val KEY_ANIMATION_SPEED = "animation_speed"
        private const val KEY_BLUR_RADIUS = "blur_radius"
        private const val KEY_WALLPAPER_DIM = "wallpaper_dim"
        private const val KEY_DOCK_OPACITY = "dock_opacity"
        private const val KEY_THEMED_ICONS = "themed_icons"

        const val DOCK_HEIGHT_MIN = 56f
        const val DOCK_HEIGHT_MAX = 104f
        const val DOCK_HEIGHT_DEFAULT = 76f

        const val ICON_ROUNDNESS_MIN = 0f
        const val ICON_ROUNDNESS_MAX = 1f
        const val ICON_ROUNDNESS_DEFAULT = 0.62f

        const val DOCK_ROUNDNESS_MIN = 0f
        const val DOCK_ROUNDNESS_MAX = 40f
        const val DOCK_ROUNDNESS_DEFAULT = 26f

        const val DOCK_OFFSET_MIN = -40f
        const val DOCK_OFFSET_MAX = 160f
        const val DOCK_OFFSET_DEFAULT = 0f

        const val ANIMATION_SPEED_MIN = 0.5f
        const val ANIMATION_SPEED_MAX = 2f
        const val ANIMATION_SPEED_DEFAULT = 1f

        const val BLUR_RADIUS_MIN = 0f
        const val BLUR_RADIUS_MAX = 50f
        const val BLUR_RADIUS_DEFAULT = 30f

        const val WALLPAPER_DIM_MIN = 0f
        const val WALLPAPER_DIM_MAX = 0.6f
        const val WALLPAPER_DIM_DEFAULT = 0f

        const val DOCK_OPACITY_MIN = 0f
        const val DOCK_OPACITY_MAX = 1f
        const val DOCK_OPACITY_DEFAULT = 0.24f

        const val THEMED_ICONS_DEFAULT = false
    }
}
