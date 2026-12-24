package com.icechen1.notable.library.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

import com.icechen1.notable.library.NotificationService

/**
 * Handles notification actions and alarm alarms without starting a background Service.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_DISMISS = "com.icechen1.notable.action.DISMISS"
        const val ACTION_ALARM = "com.icechen1.notable.action.ALARM"
        const val ACTION_UNDO = "com.icechen1.notable.action.UNDO"
        const val ACTION_REFRESH_QUICKADD = "com.icechen1.notable.action.REFRESH_QUICKADD"

        private fun readItem(intent: Intent): NotificationItem? {
            val id = intent.getIntExtra("id", -1)
            if (id < 0) {
                return null
            }
            val item = NotificationItem()
            item.id = id
            item.title = intent.getStringExtra("title")
            item.longText = intent.getStringExtra("longtext")
            item.icon = intent.getStringExtra("icon")
            item.time = intent.getLongExtra("time", 0)
            item.reminderTime = intent.getLongExtra("reminder_time", 0)
            item.dismissed = false
            return item
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null || intent.action == null) {
            return
        }
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val action = intent.action
        val id = intent.getIntExtra("id", -1)
        val undoItem = if (ACTION_UNDO == action) readItem(intent) else null

        Thread {
            try {
                when (action) {
                    ACTION_DISMISS -> NotificationService.dismissWithUndoSync(appContext, id)
                    ACTION_ALARM -> NotificationService.createAlarmNotificationSync(appContext, id)
                    ACTION_UNDO -> NotificationService.undoDismissSync(appContext, undoItem)
                    ACTION_REFRESH_QUICKADD -> NotificationService.refreshQuickAdd(appContext)
                }
            } catch (t: Throwable) {
                Log.e("NOTABLE", "Error handling notification action", t)
            } finally {
                pendingResult.finish()
            }
        }.start()
    }
}
