package com.docky.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.docky.launcher.ui.DockyTheme
import com.docky.launcher.ui.HomeIntentBus
import com.docky.launcher.ui.LauncherRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleHomeIntent(intent)
        setContent {
            DockyTheme {
                LauncherRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleHomeIntent(intent)
    }

    /**
     * A launcher receives ACTION_MAIN + CATEGORY_HOME every time the user goes
     * home. Use it to dismiss open panels and return to the home screen the
     * same way a stock launcher does.
     */
    private fun handleHomeIntent(intent: Intent?) {
        val categories = intent?.categories ?: return
        if (categories.contains(Intent.CATEGORY_HOME)) {
            HomeIntentBus.requestHome()
        }
    }
}
