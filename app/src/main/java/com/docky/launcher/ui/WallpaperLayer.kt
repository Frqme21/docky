package com.docky.launcher.ui

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

// getDrawable() needs a privileged wallpaper permission that normal apps don't
// get, so the call can throw SecurityException on modern Android. It is wrapped
// in runCatching below and falls back to a gradient, so the missing permission
// is safe here.
@SuppressLint("MissingPermission")
@Composable
fun WallpaperLayer(
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val wallpaper = remember(context) {
        runCatching {
            val drawable = WallpaperManager.getInstance(context).drawable ?: return@runCatching null
            val width = drawable.intrinsicWidth.coerceAtLeast(1)
            val height = drawable.intrinsicHeight.coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, width, height)
            drawable.draw(canvas)
            bitmap.asImageBitmap()
        }.getOrNull()
    }

    if (wallpaper != null) {
        Image(
            bitmap = wallpaper,
            contentDescription = null,
            modifier = modifier.hazeSource(hazeState),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = modifier
                .background(Brush.linearGradient(listOf(Color(0xFF101010), Color(0xFF303030))))
                .hazeSource(hazeState)
        )
    }
}
