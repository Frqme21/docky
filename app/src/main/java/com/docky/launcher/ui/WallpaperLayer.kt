package com.docky.launcher.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.docky.launcher.data.WallpaperItem
import com.docky.launcher.data.decodeSampled
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val DefaultGradient = listOf(0xFF101010.toInt(), 0xFF303030.toInt())

@Composable
fun WallpaperLayer(
    hazeState: HazeState,
    wallpaper: WallpaperItem?,
    modifier: Modifier = Modifier,
    dim: Float = 0f
) {
    var bitmap by remember(wallpaper?.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(wallpaper?.id) {
        bitmap = null
        val file = wallpaper?.file
        if (file != null) {
            bitmap = withContext(Dispatchers.IO) { decodeSampled(file, 2600) }
        }
    }

    val gradient = wallpaper?.gradient ?: DefaultGradient

    Box(modifier = modifier.hazeSource(hazeState)) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Brush.linearGradient(gradient.map { Color(it) }))
            )
        }

        if (dim > 0f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = dim.coerceIn(0f, 1f)))
            )
        }
    }
}

/** Decode a wallpaper image off the main thread, for previews and thumbnails. */
@Composable
fun rememberWallpaperBitmap(item: WallpaperItem?, maxSizePx: Int): ImageBitmap? {
    var bitmap by remember(item?.id, maxSizePx) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(item?.id, maxSizePx) {
        bitmap = null
        val file = item?.file
        if (file != null) {
            bitmap = withContext(Dispatchers.IO) {
                decodeSampled(file, maxSizePx)?.asImageBitmap()
            }
        }
    }
    return bitmap
}
