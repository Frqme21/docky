package com.docky.launcher.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * Thin wrapper around [AppWidgetHost] that lets the launcher host real
 * Android app widgets next to its own built-in widgets.
 *
 * A single host (and stable host id) is shared by the whole process so that
 * widget ids stay bound to this launcher across restarts.
 */
class SystemWidgetHost(context: Context) {
    private val appContext = context.applicationContext
    private val host = AppWidgetHost(appContext, HOST_ID)
    private val manager = AppWidgetManager.getInstance(appContext)

    fun startListening() {
        runCatching { host.startListening() }
    }

    fun stopListening() {
        runCatching { host.stopListening() }
    }

    /** Widgets that can be placed on the home screen. */
    fun providers(): List<AppWidgetProviderInfo> = runCatching {
        manager.installedProviders.filter { info ->
            val category = info.widgetCategory
            category == 0 || category and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0
        }
    }.getOrDefault(emptyList())

    fun allocateId(): Int = host.allocateAppWidgetId()

    fun bind(id: Int, provider: ComponentName): Boolean =
        runCatching { manager.bindAppWidgetIdIfAllowed(id, provider) }.getOrDefault(false)

    /** Intent that asks the system to grant this launcher access to a provider. */
    fun bindIntent(id: Int, provider: ComponentName): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)

    /** Intent for a provider's configuration activity, if it has one. */
    fun configureIntent(info: AppWidgetProviderInfo, id: Int): Intent? {
        val configure = info.configure ?: return null
        return Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
            .setComponent(configure)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
    }

    fun providerInfo(id: Int): AppWidgetProviderInfo? =
        runCatching { manager.getAppWidgetInfo(id) }.getOrNull()

    fun createView(id: Int): AppWidgetHostView? {
        val info = providerInfo(id) ?: return null
        return runCatching { host.createView(appContext, id, info) }.getOrNull()
    }

    /** Deletes the binding; call when a widget is removed from the home screen. */
    fun deleteWidget(id: Int) {
        if (id < 0) return
        runCatching { host.deleteAppWidgetId(id) }
    }

    /**
     * Tells the provider how much room it has, in dp. Providers use this to
     * pick a layout instead of being scaled like a bitmap.
     */
    fun updateSize(id: Int, widthDp: Int, heightDp: Int) {
        if (id < 0 || widthDp <= 0 || heightDp <= 0) return
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
        }
        runCatching { manager.updateAppWidgetOptions(id, options) }
    }

    private companion object {
        const val HOST_ID = 0x0D0C
    }
}
