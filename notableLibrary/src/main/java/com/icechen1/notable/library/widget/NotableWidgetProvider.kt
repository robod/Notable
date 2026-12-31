package com.icechen1.notable.library.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log

/**
 * Keeps the home screen widget in sync with the reminders in the database.
 */
class NotableWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == NotableWidget.ACTION_DATABASE_CHANGED) {
            updateAsync(context)
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateAsync(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        updateAsync(context)
    }

    private fun updateAsync(context: Context) {
        val pending = goAsync()
        val appContext = context.applicationContext
        Thread {
            try {
                NotableWidget.updateAll(appContext)
            } catch (e: Exception) {
                Log.w("Notable", "Could not update widget", e)
            } finally {
                pending.finish()
            }
        }.start()
    }
}
