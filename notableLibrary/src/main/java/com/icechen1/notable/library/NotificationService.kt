package com.icechen1.notable.library

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.preference.PreferenceManager
import android.util.Log
import com.icechen1.notable.library.utils.NotificationActionReceiver
import com.icechen1.notable.library.utils.NotificationBuilder
import com.icechen1.notable.library.utils.NotificationDataSource
import com.icechen1.notable.library.utils.NotificationItem
import java.util.Calendar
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

    @JvmStatic
    fun addAsync(context: Context, action: Bundle?) {
        runAsync(context, "Error adding notification") { appContext ->
            addSync(appContext, action)
        }
    }

    @JvmStatic
    fun dismissAsync(context: Context, id: Int) {
        runAsync(context, "Error dismissing notification") { appContext ->
            dismissSync(appContext, id)
        }
    }

    @JvmStatic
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
        var restored: NotificationItem? = null
        try {
            datasource.open()
            datasource.restoreItem(item)
            restored = datasource.getItem(item.getID().toLong())
        } finally {
            datasource.close()
        }
        val restoredItem = restored ?: item
        val now = Calendar.getInstance().timeInMillis
        if (restoredItem.getReminderTime() > 0 && restoredItem.getReminderTime() > now) {
            setUpNextRun(context, restoredItem)
        }
        val build = NotificationBuilder(context)
        if (restoredItem.getReminderTime() > 0 && restoredItem.getReminderTime() <= now) {
            build.buildNotif(restoredItem, true)
        } else {
            build.buildNotif(restoredItem, false)
        }
    }

    @JvmStatic
    fun restoreAsync(context: Context) {
        runAsync(context, "Error restoring notifications") { appContext ->
            restoreNotifications(appContext)
        }
    }

    @JvmStatic
    fun refreshQuickAddAsync(context: Context) {
        runAsync(context, "Error updating quick add notification") { appContext ->
            refreshQuickAdd(appContext)
        }
    }

    @JvmStatic
    fun refreshQuickAdd(context: Context) {
        if (PreferenceManager.getDefaultSharedPreferences(context).getBoolean("shortcut", true)) {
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

    @JvmStatic
    fun addSync(context: Context, action: Bundle?) {
        if (action == null) {
            return
        }
        val title = action.getString("title")
        val longtext = action.getString("longtext")
        val icon = action.getString("icon")
        val reminderTime = action.getLong("reminder_time", 0)

        val notif: NotificationItem?
        val datasource = NotificationDataSource(context)
        try {
            datasource.open()
            notif = datasource.createNotif(title, longtext, icon, reminderTime)
        } finally {
            datasource.close()
        }
        if (notif == null) {
            return
        }

        NotificationBuilder(context).buildNotif(notif, false)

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

        if (reminderTime > 0) {
            setUpNextRun(context, notif)
        }
    }

    /**
     * Dismisses a reminder and shows an undo notification in the notification shade.
     */
    @JvmStatic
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
            item.setDismissed(false)
            NotificationBuilder(context).buildUndoNotif(item)
        }
    }

    /**
     * Undoes a dismissal made from the notification shade.
     */
    @JvmStatic
    fun undoDismissSync(context: Context, item: NotificationItem?) {
        if (item == null) {
            return
        }
        NotificationBuilder(context).cancelUndoNotif()
        restoreItem(context, item)
    }

    @JvmStatic
    fun dismissSync(context: Context, id: Int) {
        if (id < 0) {
            return
        }
        NotificationBuilder(context).cancelUndoNotif()
        val datasource = NotificationDataSource(context)
        try {
            datasource.open()
            if (PreferenceManager.getDefaultSharedPreferences(context).getBoolean("enable_history", true)) {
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

    @JvmStatic
    fun createAlarmNotificationSync(context: Context, id: Int) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (notificationManager != null) {
            notificationManager.cancel(id)
        }

        val datasource = NotificationDataSource(context)
        try {
            datasource.open()
            val item = datasource.getItem(id.toLong())
            if (item != null) {
                NotificationBuilder(context).buildNotif(item, true)
            }
        } finally {
            datasource.close()
        }
        NotificationBuilder.updateSummary(context)
    }

    private fun setUpNextRun(context: Context, notif: NotificationItem) {
        // Execute the alarms at the right time
        val intent = Intent(context, NotificationActionReceiver::class.java)
        intent.action = NotificationActionReceiver.ACTION_ALARM
        intent.putExtra("id", notif.id)

        val pendingIntent = PendingIntent.getBroadcast(
            context, notif.id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        if (Build.VERSION.SDK_INT >= 19) {
            try {
                if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                    // No exact alarm permission: use an inexact alarm instead of crashing
                    am.set(AlarmManager.RTC_WAKEUP, notif.getReminderTime(), pendingIntent)
                } else {
                    am.setExact(AlarmManager.RTC_WAKEUP, notif.getReminderTime(), pendingIntent)
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "Exact alarm not allowed, using inexact alarm", e)
                am.set(AlarmManager.RTC_WAKEUP, notif.getReminderTime(), pendingIntent)
            }
        } else {
            am.set(AlarmManager.RTC_WAKEUP, notif.getReminderTime(), pendingIntent)
        }

        Log.d(TAG, "Created alarm at: " + notif.getReminderTime())
        Log.d(TAG, "with id: " + notif.id)
    }

    /**
     * Recreates all pending notifications and alarms. Runs synchronously, so call it
     * from a worker thread or through restoreAsync().
     */
    @JvmStatic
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
        for (i in notif) {
            if (i == null || i.getDismissed()) {
                continue // do not recreate dismissed ones
            }

            if (i.getReminderTime() > 0) {
                // (Re)Create the alarms
                if (i.getReminderTime() > Calendar.getInstance().timeInMillis) {
                    setUpNextRun(context, i)
                } else {
                    build.buildNotif(i, true)
                }
            } else {
                build.buildNotif(i, false)
            }
        }

        refreshQuickAdd(context)
    }
}
