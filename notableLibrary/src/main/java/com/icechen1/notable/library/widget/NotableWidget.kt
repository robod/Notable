package com.icechen1.notable.library.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.icechen1.notable.library.DetailActivity
import com.icechen1.notable.library.MainActivity
import com.icechen1.notable.library.R
import com.icechen1.notable.library.utils.NotificationDataSource
import com.icechen1.notable.library.utils.NotificationItem

/**
 * Builds the home screen widget. It shows the active reminders, pinned first,
 * and lets the user open a reminder or add a new one.
 */
object NotableWidget {
    const val MAX_ROWS = 5
    const val ACTION_DATABASE_CHANGED = "com.icechen1.notable.DATABASE_CHANGED"
    private const val CHROME_DP = 90
    private const val ROW_HEIGHT_DP = 30

    private const val REQUEST_OPEN = 1000
    private const val REQUEST_ADD = 1001
    private const val REQUEST_NOTE = 2000

    /**
     * Active reminders in display order: pinned first, then newest first.
     */
    fun activeItems(items: List<NotificationItem>): List<NotificationItem> {
        return items
            .filter { !it.dismissed }
            .sortedWith(
                compareByDescending<NotificationItem> { it.pinned }
                    .thenByDescending { it.time }
            )
    }

    /**
     * Number of reminder rows that fit in a widget of the given height.
     */
    fun maxRowsForHeight(heightDp: Int): Int {
        if (heightDp <= 0) {
            return MAX_ROWS
        }
        return ((heightDp - CHROME_DP) / ROW_HEIGHT_DP).coerceIn(0, MAX_ROWS)
    }

    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = manager.getAppWidgetIds(
            ComponentName(context, NotableWidgetProvider::class.java)
        )
        if (ids == null || ids.isEmpty()) {
            return
        }
        val items = loadItems(context)
        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            val heightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
            manager.updateAppWidget(id, buildViews(context, items, maxRowsForHeight(heightDp)))
        }
    }

    private fun loadItems(context: Context): List<NotificationItem> {
        val datasource = NotificationDataSource(context)
        return try {
            datasource.open()
            datasource.getAllItems()
        } finally {
            datasource.close()
        }
    }

    fun buildViews(
        context: Context,
        allItems: List<NotificationItem>,
        maxRows: Int = MAX_ROWS
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_notable)
        val active = activeItems(allItems)
        val total = active.size

        val openIntent = Intent(context, MainActivity::class.java).apply {
            data = Uri.parse("notable://widget/open")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        views.setOnClickPendingIntent(
            R.id.widget_root,
            PendingIntent.getActivity(
                context, REQUEST_OPEN, openIntent, pendingFlags()
            )
        )

        val addIntent = Intent(context, MainActivity::class.java).apply {
            data = Uri.parse("notable://widget/add")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        views.setOnClickPendingIntent(
            R.id.widget_add,
            PendingIntent.getActivity(
                context, REQUEST_ADD, addIntent, pendingFlags()
            )
        )

        val countText = context.resources
            .getQuantityString(R.plurals.notification_count, total, total)
        views.setTextViewText(R.id.widget_count, countText)
        views.setViewVisibility(
            R.id.widget_empty,
            if (total == 0) View.VISIBLE else View.GONE
        )

        for (item in active.take(maxRows.coerceIn(0, MAX_ROWS))) {
            val row = RemoteViews(context.packageName, R.layout.widget_note_row)
            val title = item.title?.takeIf { it.isNotEmpty() }
                ?: context.getString(R.string.app_name)
            row.setTextViewText(R.id.widget_note_title, title)
            row.setImageViewResource(R.id.widget_note_icon, iconRes(item.icon))
            val noteIntent = Intent(context, DetailActivity::class.java).apply {
                data = Uri.parse("notable://widget/note/${item.id}")
                putExtra("id", item.id)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            row.setOnClickPendingIntent(
                R.id.widget_note_row,
                PendingIntent.getActivity(
                    context, REQUEST_NOTE + item.id, noteIntent, pendingFlags()
                )
            )
            views.addView(R.id.widget_rows, row)
        }
        return views
    }

    private fun pendingFlags(): Int {
        return PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }

    private fun iconRes(icon: String?): Int {
        return when (icon) {
            NotificationItem.CHECKMARK_GREEN -> R.drawable.ic_checkmark_green
            NotificationItem.CHECKMARK_ORANGE -> R.drawable.ic_checkmark_orange
            NotificationItem.CHECKMARK_RED -> R.drawable.ic_checkmark_red
            else -> R.drawable.ic_checkmark_gray
        }
    }
}
