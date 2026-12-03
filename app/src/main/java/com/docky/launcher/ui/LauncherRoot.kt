package com.docky.launcher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.docky.launcher.data.pickDockApps
import com.docky.launcher.data.rememberInstalledApps
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun LauncherRoot() {
    val hazeState = rememberHazeState()
    val apps = rememberInstalledApps()
    val dockApps = remember(apps) { pickDockApps(apps) }

    Box(modifier = Modifier.fillMaxSize()) {
        WallpaperLayer(
            hazeState = hazeState,
            modifier = Modifier.fillMaxSize()
        )

        Dock(
            hazeState = hazeState,
            dockApps = dockApps,
            allApps = apps,
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        )
    }
}
