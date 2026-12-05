package com.docky.launcher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.docky.launcher.data.DockStore
import com.docky.launcher.data.LauncherSettingsController
import com.docky.launcher.data.WallpaperController
import com.docky.launcher.data.pickDockApps
import com.docky.launcher.data.rememberInstalledApps
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun LauncherRoot() {
    val hazeState = rememberHazeState()
    val context = LocalContext.current
    val wallpaperController = remember(context) {
        WallpaperController(context.applicationContext)
    }
    val settings = remember(context) {
        LauncherSettingsController(context.applicationContext)
    }
    val dockStore = remember(context) {
        DockStore(context.applicationContext)
    }
    val apps = rememberInstalledApps(
        themedIcons = settings.themedIcons,
        wallpaper = wallpaperController.selectedItem()
    )

    // User-chosen dock apps, falling back to the auto-picked ones until the
    // user edits the dock.
    val dockApps = remember(dockStore.isCustomized, dockStore.packages, apps) {
        if (!dockStore.isCustomized) {
            pickDockApps(apps)
        } else {
            val byComponent = apps.associateBy { it.componentName }
            dockStore.packages.mapNotNull { byComponent[it] }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        WallpaperLayer(
            hazeState = hazeState,
            wallpaper = wallpaperController.selectedItem(),
            dim = settings.wallpaperDim,
            modifier = Modifier.fillMaxSize()
        )

        Dock(
            hazeState = hazeState,
            dockApps = dockApps,
            allApps = apps,
            wallpaperController = wallpaperController,
            dockStore = dockStore,
            settings = settings,
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        )
    }
}
