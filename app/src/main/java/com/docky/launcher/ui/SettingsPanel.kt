package com.docky.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.docky.launcher.data.LauncherSettingsController
import com.docky.launcher.data.WallpaperItem
import com.docky.launcher.data.themedIconColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.docky.launcher.data.LauncherSettingsController.Companion.ANIMATION_SPEED_MAX
import com.docky.launcher.data.LauncherSettingsController.Companion.ANIMATION_SPEED_MIN
import com.docky.launcher.data.LauncherSettingsController.Companion.BLUR_RADIUS_MAX
import com.docky.launcher.data.LauncherSettingsController.Companion.BLUR_RADIUS_MIN
import com.docky.launcher.data.LauncherSettingsController.Companion.DOCK_HEIGHT_MAX
import com.docky.launcher.data.LauncherSettingsController.Companion.DOCK_HEIGHT_MIN
import com.docky.launcher.data.LauncherSettingsController.Companion.DOCK_OFFSET_MAX
import com.docky.launcher.data.LauncherSettingsController.Companion.DOCK_OFFSET_MIN
import com.docky.launcher.data.LauncherSettingsController.Companion.DOCK_OPACITY_MAX
import com.docky.launcher.data.LauncherSettingsController.Companion.DOCK_OPACITY_MIN
import com.docky.launcher.data.LauncherSettingsController.Companion.DOCK_ROUNDNESS_MAX
import com.docky.launcher.data.LauncherSettingsController.Companion.DOCK_ROUNDNESS_MIN
import com.docky.launcher.data.LauncherSettingsController.Companion.ICON_ROUNDNESS_MAX
import com.docky.launcher.data.LauncherSettingsController.Companion.ICON_ROUNDNESS_MIN
import com.docky.launcher.data.LauncherSettingsController.Companion.WALLPAPER_DIM_MAX
import com.docky.launcher.data.LauncherSettingsController.Companion.WALLPAPER_DIM_MIN
import kotlin.math.roundToInt

@Composable
fun SettingsPanel(
    settings: LauncherSettingsController,
    wallpaper: WallpaperItem? = null,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { settings.reset() }) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Reset settings"
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close settings")
            }
        }

        DockPreview(settings = settings, wallpaper = wallpaper)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            IconStyleRow(
                themedIcons = settings.themedIcons,
                onSelect = settings::updateThemedIcons
            )
            SliderRow(
                label = "Dock height",
                valueLabel = "${settings.dockHeight.roundToInt()} dp",
                value = settings.dockHeight,
                range = DOCK_HEIGHT_MIN..DOCK_HEIGHT_MAX,
                onChange = settings::updateDockHeight
            )
            SliderRow(
                label = "Icon roundness",
                valueLabel = "${(settings.iconRoundness * 100).roundToInt()}%",
                value = settings.iconRoundness,
                range = ICON_ROUNDNESS_MIN..ICON_ROUNDNESS_MAX,
                onChange = settings::updateIconRoundness
            )
            SliderRow(
                label = "Dock roundness",
                valueLabel = "${settings.dockRoundness.roundToInt()} dp",
                value = settings.dockRoundness,
                range = DOCK_ROUNDNESS_MIN..DOCK_ROUNDNESS_MAX,
                onChange = settings::updateDockRoundness
            )
            SliderRow(
                label = "Dock position",
                valueLabel = if (settings.dockOffset >= 0f) {
                    "+${settings.dockOffset.roundToInt()} dp"
                } else {
                    "${settings.dockOffset.roundToInt()} dp"
                },
                value = settings.dockOffset,
                range = DOCK_OFFSET_MIN..DOCK_OFFSET_MAX,
                onChange = settings::updateDockOffset
            )
            SliderRow(
                label = "Animation speed",
                valueLabel = "${"%.1f".format(settings.animationSpeed)}x",
                value = settings.animationSpeed,
                range = ANIMATION_SPEED_MIN..ANIMATION_SPEED_MAX,
                onChange = settings::updateAnimationSpeed
            )
            SliderRow(
                label = "Blur",
                valueLabel = "${settings.blurRadius.roundToInt()} dp",
                value = settings.blurRadius,
                range = BLUR_RADIUS_MIN..BLUR_RADIUS_MAX,
                onChange = settings::updateBlurRadius
            )
            SliderRow(
                label = "Dock opacity",
                valueLabel = "${(settings.dockOpacity * 100).roundToInt()}%",
                value = settings.dockOpacity,
                range = DOCK_OPACITY_MIN..DOCK_OPACITY_MAX,
                onChange = settings::updateDockOpacity
            )
            SliderRow(
                label = "Wallpaper dim",
                valueLabel = "${(settings.wallpaperDim * 100).roundToInt()}%",
                value = settings.wallpaperDim,
                range = WALLPAPER_DIM_MIN..WALLPAPER_DIM_MAX,
                onChange = settings::updateWallpaperDim
            )
        }
    }
}

@Composable
private fun IconStyleRow(
    themedIcons: Boolean,
    onSelect: (Boolean) -> Unit
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val trackColor = onSurface.copy(alpha = 0.10f)
    val selectedColor = MaterialTheme.colorScheme.primary
    val selectedTextColor = MaterialTheme.colorScheme.onPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Icons",
            style = MaterialTheme.typography.bodyMedium,
            color = onSurface.copy(alpha = 0.82f)
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(trackColor)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(false to "Default", true to "Wallpaper").forEach { (isThemed, label) ->
                val selected = themedIcons == isThemed
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) selectedColor else Color.Transparent)
                        .clickable { onSelect(isThemed) }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) selectedTextColor else onSurface.copy(alpha = 0.78f)
                    )
                }
            }
        }
    }
}

/** Live little dock so the sliders above have something to show off. */
@Composable
private fun DockPreview(
    settings: LauncherSettingsController,
    wallpaper: WallpaperItem?
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    var themedColors by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(context, wallpaper?.id, dark, settings.themedIcons) {
        themedColors = if (settings.themedIcons) {
            withContext(Dispatchers.IO) {
                themedIconColors(context, wallpaper, dark)
            }
        } else {
            null
        }
    }
    val tileSize = (settings.dockHeight - 24f).coerceAtLeast(32f).dp
    val tileShape = RoundedCornerShape(tileSize * (0.5f * settings.iconRoundness))
    val dockShape = RoundedCornerShape(settings.dockRoundness.dp)
    // Show the vertical offset by moving the mini dock up/down from the baseline.
    val shift = (-settings.dockOffset * 0.35f).coerceIn(-48f, 48f).dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Baseline showing where the dock normally sits.
        Box(
            modifier = Modifier
                .fillMaxWidth(0.62f)
                .height(1.dp)
                .align(Alignment.BottomCenter)
                .background(Color.White.copy(alpha = 0.18f))
        )
        Box(
            modifier = Modifier
                .offset(y = shift)
                .width(300.dp)
                .height(settings.dockHeight.dp)
                .clip(dockShape)
                .background(Color.White.copy(alpha = settings.dockOpacity))
                .border(1.dp, Color.White.copy(alpha = 0.28f), dockShape),
            contentAlignment = Alignment.Center
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(tileSize * 0.22f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(5) {
                    val colors = themedColors
                    Box(
                        modifier = Modifier
                            .size(tileSize)
                            .clip(tileShape)
                            .background(
                                if (colors != null) Color(colors.first)
                                else Color.White.copy(alpha = 0.38f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (colors != null) {
                            Box(
                                modifier = Modifier
                                    .size(tileSize * 0.42f)
                                    .clip(CircleShape)
                                    .background(Color(colors.second))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
        )
    }
}
