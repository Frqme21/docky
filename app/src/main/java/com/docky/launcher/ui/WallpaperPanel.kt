package com.docky.launcher.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.docky.launcher.data.WallpaperController
import com.docky.launcher.data.WallpaperItem
import kotlinx.coroutines.delay

@Composable
fun WallpaperManager(
    controller: WallpaperController,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val added = controller.add(uri)
            if (added != null) controller.select(added)
        }
    }

    // Let a tile shrink away before it's actually removed from the collection,
    // so removals animate instead of just blinking out.
    var removingId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(removingId) {
        val id = removingId ?: return@LaunchedEffect
        delay(240)
        controller.items.firstOrNull { it.id == id }?.let { controller.remove(it) }
        removingId = null
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Wallpapers",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (controller.canRestorePresets) {
                IconButton(onClick = { controller.restorePresets() }) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Restore built-in wallpapers"
                    )
                }
            }
            IconButton(onClick = { picker.launch("image/*") }) {
                Icon(Icons.Filled.Add, contentDescription = "Add wallpaper")
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close")
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 108.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(controller.items, key = { _, item -> item.id }) { index, item ->
                WallpaperTile(
                    item = item,
                    selected = controller.isSelected(item),
                    removing = item.id == removingId,
                    animateInDelayMillis = minOf(index, 10) * 28L,
                    onClick = { controller.select(item) },
                    onRemove = { if (removingId == null) removingId = item.id },
                    modifier = Modifier.animateItem(
                        fadeInSpec = null,
                        placementSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = 380f
                        ),
                        fadeOutSpec = null
                    )
                )
            }
            item(key = "add-tile") {
                AddWallpaperTile(
                    onClick = { picker.launch("image/*") },
                    modifier = Modifier.animateItem(
                        fadeInSpec = null,
                        placementSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = 380f
                        ),
                        fadeOutSpec = null
                    )
                )
            }
        }
    }
}

@Composable
private fun WallpaperTile(
    item: WallpaperItem,
    selected: Boolean,
    removing: Boolean,
    animateInDelayMillis: Long,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bitmap = rememberWallpaperBitmap(item, maxSizePx = 420)

    // Tiles pop in (slightly staggered across the grid) and shrink away when
    // they're removed.
    var appeared by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (animateInDelayMillis > 0) delay(animateInDelayMillis)
        appeared = true
    }
    val visibility by animateFloatAsState(
        targetValue = if (appeared && !removing) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (removing) 220 else 300,
            easing = FastOutSlowInEasing
        ),
        label = "tileVisibility"
    )

    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.White.copy(alpha = 0.18f)
        },
        animationSpec = tween(180),
        label = "tileBorderColor"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 2.dp else 1.dp,
        animationSpec = tween(180),
        label = "tileBorderWidth"
    )

    val gradient = item.gradient
    val tileShape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.68f)
            .graphicsLayer {
                alpha = visibility
                val scale = 0.82f + 0.18f * visibility
                scaleX = scale
                scaleY = scale
            }
            .clip(tileShape)
            .border(borderWidth, borderColor, tileShape)
            .clickable(onClick = onClick)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = item.label,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
        } else if (gradient != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Brush.linearGradient(gradient.map { Color(it) }))
            )
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(0xFF202020))
            )
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                    )
                )
        )

        Text(
            text = item.label,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        )

        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(tween(140)) + scaleIn(
                initialScale = 0.4f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 700f)
            ),
            exit = fadeOut(tween(120)) + scaleOut(
                targetScale = 0.4f,
                animationSpec = tween(120)
            ),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selected",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        if (item.removable) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Remove wallpaper",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun AddWallpaperTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tileShape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.68f)
            .clip(tileShape)
            .border(1.dp, Color.White.copy(alpha = 0.28f), tileShape)
            .background(Color.White.copy(alpha = 0.06f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Add wallpaper",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = "Add",
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}
