package com.docky.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.BlendModeColorFilter
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

data class AppInfo(
    val label: String,
    val componentName: ComponentName,
    val icon: ImageBitmap
)

@Composable
fun rememberInstalledApps(
    themedIcons: Boolean = false,
    wallpaper: WallpaperItem? = null
): List<AppInfo> {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()

    var apps by remember(context) { mutableStateOf(emptyList<AppInfo>()) }
    LaunchedEffect(context, themedIcons, wallpaper?.id, dark) {
        apps = withContext(Dispatchers.IO) {
            loadInstalledApps(
                context = context,
                themedIcons = themedIcons,
                wallpaper = wallpaper,
                dark = dark
            )
        }
    }
    return apps
}

fun pickDockApps(apps: List<AppInfo>): List<AppInfo> {
    val preferredKeys = listOf(
        "phone",
        "dialer",
        "browser",
        "chrome",
        "messages",
        "sms",
        "camera",
        "settings"
    )
    val picks = LinkedHashSet<AppInfo>()

    preferredKeys.forEach { key ->
        apps.firstOrNull { app ->
            app.label.contains(key, ignoreCase = true) ||
                app.componentName.packageName.contains(key, ignoreCase = true)
        }?.let(picks::add)
    }

    return (picks + apps)
        .distinctBy { it.componentName }
        .take(5)
}

fun launchApp(context: Context, app: AppInfo) {
    val launcherApps = context.getSystemService(LauncherApps::class.java)

    runCatching {
        launcherApps.startMainActivity(
            app.componentName,
            Process.myUserHandle(),
            null,
            null
        )
    }.onFailure {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(app.componentName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

private fun loadInstalledApps(
    context: Context,
    themedIcons: Boolean,
    wallpaper: WallpaperItem?,
    dark: Boolean
): List<AppInfo> {
    val launcherApps = context.getSystemService(LauncherApps::class.java)
    val user = Process.myUserHandle()
    val density = context.resources.displayMetrics.densityDpi
    val appsByComponent = LinkedHashMap<ComponentName, AppInfo>()
    val (themedBg, themedFg) = if (themedIcons) {
        themedIconColors(context, wallpaper, dark)
    } else {
        0 to 0
    }

    runCatching {
        launcherApps.getActivityList(null, user).forEach { info ->
            runCatching {
                AppInfo(
                    label = info.label.toString(),
                    componentName = info.componentName,
                    icon = info.getIcon(density).toImageBitmap(themedIcons, themedBg, themedFg)
                )
            }.onSuccess { app ->
                appsByComponent[app.componentName] = app
            }
        }
    }

    val packageManager = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER)

    runCatching {
        packageManager
            .queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
            .forEach { resolveInfo ->
                val activityInfo = resolveInfo.activityInfo ?: return@forEach
                val componentName = ComponentName(
                    activityInfo.packageName,
                    activityInfo.name
                )

                if (appsByComponent.containsKey(componentName)) {
                    return@forEach
                }

                runCatching {
                    val label = resolveInfo
                        .loadLabel(packageManager)
                        ?.toString()
                        ?.takeIf { it.isNotBlank() }
                        ?: activityInfo.packageName

                    AppInfo(
                        label = label,
                        componentName = componentName,
                        icon = resolveInfo.loadIcon(packageManager)
                            .toImageBitmap(themedIcons, themedBg, themedFg)
                    )
                }.onSuccess { app ->
                    appsByComponent[app.componentName] = app
                }
            }
    }

    return appsByComponent.values
        .filter { it.componentName.packageName != context.packageName }
        .sortedBy { it.label.lowercase(Locale.getDefault()) }
}

private fun Drawable.toImageBitmap(
    themed: Boolean,
    bgColor: Int,
    fgColor: Int
): ImageBitmap {
    if (themed && this is AdaptiveIconDrawable) {
        val mono = monochrome
        if (mono != null) {
            val size = 192
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(bgColor)
            val tinted = (mono.constantState?.newDrawable()?.mutate() ?: mono.mutate()).apply {
                colorFilter = BlendModeColorFilter(fgColor, BlendMode.SRC_IN)
            }
            val inset = (size * 0.25f).roundToInt()
            tinted.setBounds(-inset, -inset, size + inset, size + inset)
            tinted.draw(canvas)
            return bitmap.asImageBitmap()
        }
    }

    val intrinsicSize = maxOf(intrinsicWidth, intrinsicHeight)
    val size = (if (intrinsicSize > 0) intrinsicSize else 96).coerceAtMost(192)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, size, size)
    draw(canvas)
    return bitmap.asImageBitmap()
}
