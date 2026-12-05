package com.docky.launcher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * Emits a signal whenever the system delivers a HOME intent to the launcher
 * (for example when the user presses the Home button or gesture while a panel
 * is open). Compose layers listen to this to return to the home screen.
 */
object HomeIntentBus {
    var homeRequests by mutableIntStateOf(0)
        private set

    fun requestHome() {
        homeRequests++
    }
}
