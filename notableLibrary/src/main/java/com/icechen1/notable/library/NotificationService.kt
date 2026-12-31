package com.icechen1.notable.library

import android.app.NotificationManager
import android.content.Context
import android.os.Bundle
import android.util.Log
import com.icechen1.notable.library.utils.NotificationBuilder
import com.icechen1.notable.library.utils.NotificationDataSource
import com.icechen1.notable.library.utils.NotificationItem
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Helper for notification work. It no longer runs as a Service, so Android background
 * service limits cannot block it. Tasks run one at a time on a background thread.
 */
object NotificationService {
    const val ACTION = "action"
    private const val TAG = "Notable"

    private val EXECUTOR: ExecutorService = Executors.newSingleThreadExecutor()

    private fun runAsync(context: Context, errorMessage: String, task: (Context) -> Unit) {
        val appContext = context.applicationContext
        EXECUTOR.execute {
            try {
                task(appContext)
            } catch (t: Throwable) {
                Log.e(TAG, errorMessage, t)
            }
        }
    }

    fun addAsync(context: Context, action: Bundle?) {
        runAsync(context, "Error adding notification") { appContext ->
            addSync(appContext, action)
        }
    }

    fun dismissAsync(context: Context, id: Int) {
        runAsync(context, "Error dismissing notification") { appContext ->
            dismissSync(appContext, id)
        }
    }

    fun restoreItemAsync(context: Context, item: NotificationItem?) {
        runAsync(context, "Error restoring notification") { appContext ->
            restoreItem(appContext, item)
        }
    }

    private fun restoreItem(context: Context, item: NotificationItem?) {
        if (item == null) {
            return
        }
        val datasource = NotificationDataSource(context)
        val restored: NotificationItem? = try {
            datasource.open()
            datasource.restoreItem(item)
            datasource.getItem(item.id.toLong())
        } finally {
            datasource.close()
        }
        val restoredItem = restored ?: item
        NotificationBuilder(context).buildNotif(restoredItem)
    }

    fun restoreAsync(context: Context) {
        runAsync(context, "Error restoring notifications") { appContext ->
            restoreNotifications(appContext)
        }
    }

    fun refreshQuickAddAsync(context: Context) {
        runAsync(context, "Error updating quick add notification") { appContext ->
            refreshQuickAdd(appContext)
        }
    }

    fun refreshQuickAdd(context: Context) {
        if (defaultSharedPreferences(context).getBoolean("shortcut", true)) {
            NotificationBuilder(context).buildShortCutNotif()
        } else {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (notificationManager != null) {
                try {
                    notificationManager.cancel(-1)
                } catch (e: Exception) {
                    Log.w(TAG, "Could not cancel quick add notification", e)
                }
            }
        }
    }

    fun addSync(context: Context, action: Bundle?) {
        if (action == null) {
            return
        }
        val title = action.getString("title")
        val longtext = action.getString("longtext")
        val icon = action.getString("icon")

        val notif: NotificationItem?
        val datasource = NotificationDataSource(context)
        try {
            datasource.open()
            notif = datasource.createNotif(title, longtext, icon, 0L)
        } finally {
            datasource.close()
        }
        if (notif == null) {
            return
        }

        NotificationBuilder(context).buildNotif(notif)

        // Remove the old item when editing. It is not a completed reminder, so it must not
        // appear in the history.
        val oldNoifId = action.getInt("old_noif_id", -1)
        if (oldNoifId != -1) {
            val oldDs = NotificationDataSource(context)
            try {
                oldDs.open()
                oldDs.deleteItem(oldNoifId)
            } finally {
                oldDs.close()
            }
            val oldNm =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (oldNm != null) {
                oldNm.cancel(oldNoifId)
            }
            NotificationBuilder.updateSummary(context)
        }
    }

    /**
     * Dismisses a reminder and shows an undo notification in the notification shade.
     */
    fun dismissWithUndoSync(context: Context, id: Int) {
        if (id < 0) {
            return
        }
        val item: NotificationItem?
        val datasource = NotificationDataSource(context)
        try {
            datasource.open()
            item = datasource.getItem(id.toLong())
        } finally {
            datasource.close()
        }
        dismissSync(context, id)
        if (item != null) {
            item.dismissed = false
            NotificationBuilder(context).buildUndoNotif(item)
        }
    }

    /**
     * Undoes a dismissal made from the notification shade.
     */
    fun undoDismissSync(context: Context, item: NotificationItem?) {
        if (item == null) {
            return
        }
        NotificationBuilder(context).cancelUndoNotif()
        restoreItem(context, item)
    }

    fun dismissSync(context: Context, id: Int) {
        if (id < 0) {
            return
        }
        NotificationBuilder(context).cancelUndoNotif()
        val datasource = NotificationDataSource(context)
        try {
            datasource.open()
            if (defaultSharedPreferences(context).getBoolean("enable_history", true)) {
                datasource.dismissItem(id)
            } else {
                datasource.deleteItem(id)
            }
        } finally {
            datasource.close()
        }

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (notificationManager != null) {
            notificationManager.cancel(id)
        }
        NotificationBuilder.updateSummary(context)
    }

    /**
     * Recreates all pending notifications. Runs synchronously, so call it
     * from a worker thread or through restoreAsync().
     */
    fun restoreNotifications(context: Context) {
        Log.d(TAG, "Notable Booting")
        val datasource = NotificationDataSource(context)
        val notif: List<NotificationItem>
        try {
            datasource.open()
            notif = datasource.getAllItems()
        } finally {
            datasource.close()
        }

        val build = NotificationBuilder(context)
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        for (i in notif) {
            if (i.dismissed) {
                // Remove old notifications of dismissed reminders, for example after a
                // backup import replaced an active reminder with a dismissed one.
                notificationManager?.cancel(i.id)
                continue
            }
            build.buildNotif(i)
        }
        NotificationBuilder.updateSummary(context)

        refreshQuickAdd(context)
    }
}
