package com.icechen1.notable.library.utils

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.icechen1.notable.library.MainActivity
import com.icechen1.notable.library.DetailActivity
import com.icechen1.notable.library.PreferencesActivity
import com.icechen1.notable.library.R
import com.icechen1.notable.library.defaultSharedPreferences
import java.util.ArrayList
import java.util.Calendar

class NotificationBuilder(private val cxt: Context) {

    companion object {
        const val NOTABLE = "Notable"
        const val CHANNEL_ID = "notable_notifications"
        const val GROUP_KEY = "notable"
        const val UNDO_CHANNEL_ID = "notable_undo"
        const val QUICKADD_CHANNEL_ID = "notable_quickadd"
        private const val SUMMARY_NOTIFICATION_ID = 1000000
        private const val UNDO_NOTIFICATION_ID = 2000000
        private const val UNDO_TIMEOUT_MS = 10000L
        private const val SUMMARY_MAX_LINES = 5

        // Key for the string that's delivered in the action's intent
        const val KEY_NEW_NOTIFICATION = "key_new_notificaiton"

        fun ensureChannel(context: Context) {
            ensureChannel(context, CHANNEL_ID, R.string.app_name, NotificationManager.IMPORTANCE_HIGH, true)
        }

        fun ensureUndoChannel(context: Context) {
            ensureChannel(context, UNDO_CHANNEL_ID, R.string.app_name, NotificationManager.IMPORTANCE_LOW, false)
        }

        private fun ensureQuickAddChannel(context: Context) {
            ensureChannel(
                context,
                QUICKADD_CHANNEL_ID,
                R.string.quickadd_channel_name,
                NotificationManager.IMPORTANCE_LOW,
                false
            )
        }

        private fun ensureChannel(
            context: Context,
            channelId: String,
            nameRes: Int,
            importance: Int,
            alert: Boolean
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                if (nm != null && nm.getNotificationChannel(channelId) == null) {
                    val channel = NotificationChannel(
                        channelId,
                        context.getString(nameRes),
                        importance
                    )
                    channel.enableVibration(alert)
                    channel.enableLights(alert)
                    if (!alert) {
                        channel.setSound(null, null)
                        channel.setShowBadge(false)
                    }
                    nm.createNotificationChannel(channel)
                }
            }
        }

        private fun canPostNotifications(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= 33) {
                return context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            }
            return true
        }

        /**
         * Shows one group summary notification with the active reminders, or removes it
         * when there are none left.
         */
        @SuppressLint("MissingPermission")
        fun updateSummary(context: Context) {
            if (!canPostNotifications(context)) {
                return
            }
            ensureChannel(context)

            val notificationManager = NotificationManagerCompat.from(context)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
                // Notification groups with a summary are only used on Android 7+
                return
            }

            val items: List<NotificationItem>
            val datasource = NotificationDataSource(context)
            try {
                datasource.open()
                items = datasource.getAllItems()
            } finally {
                datasource.close()
            }

            var count = 0
            val lines = ArrayList<String>()
            for (item in items) {
                if (item.dismissed) {
                    continue
                }
                count++
                if (lines.size < SUMMARY_MAX_LINES) {
                    val title = item.title
                    lines.add(if (title.isNullOrEmpty()) NOTABLE else title)
                }
            }

            if (count == 0) {
                notificationManager.cancel(SUMMARY_NOTIFICATION_ID)
                return
            }

            val open = Intent(context, MainActivity::class.java)
            val contentIntent = PendingIntent.getActivity(
                context, SUMMARY_NOTIFICATION_ID, open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val countText = context.resources
                .getQuantityString(R.plurals.notification_count, count, count)
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_status_icon)
                .setContentTitle(context.getString(R.string.app_name))
                .setContentText(countText)
                .setContentIntent(contentIntent)
                .setGroup(GROUP_KEY)
                .setGroupSummary(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setVisibility(NotificationCompat.VISIBILITY_SECRET)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)

            if (lines.size > 1) {
                val style = NotificationCompat.InboxStyle()
                for (line in lines) {
                    style.addLine(line)
                }
                if (count > lines.size) {
                    style.setSummaryText("+" + (count - lines.size))
                }
                builder.setStyle(style)
            }

            val summary: Notification = builder.build()
            summary.flags = summary.flags or Notification.FLAG_NO_CLEAR
            notificationManager.notify(SUMMARY_NOTIFICATION_ID, summary)
        }
    }

    init {
        ensureChannel(cxt)
    }

    @SuppressLint("MissingPermission")
    fun buildShortCutNotif() {
        if (!canPostNotifications(cxt)) {
            return
        }
        ensureQuickAddChannel(cxt)
        val icon: Bitmap = BitmapFactory.decodeResource(cxt.resources, R.drawable.ic_checkmark_blue)
        val smallicon = R.drawable.ic_stat_add_msg

        val i = Intent(cxt, MainActivity::class.java)
        val pIntent = PendingIntent.getActivity(
            cxt, 0, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // RemoteInput needs a mutable PendingIntent so the system can insert the reply
        val replyIntent = PendingIntent.getActivity(
            cxt, 1,
            Intent(cxt, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )

        val j = Intent(cxt, PreferencesActivity::class.java)
        val jIntent = PendingIntent.getActivity(
            cxt, 0, j,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val replyLabel = cxt.resources.getString(R.string.add)
        val remoteInput = RemoteInput.Builder(KEY_NEW_NOTIFICATION)
            .setLabel(replyLabel)
            .build()

        // Create the reply action and add the remote input
        val addAction = NotificationCompat.Action.Builder(
            R.drawable.ic_action_add,
            cxt.getString(R.string.add), replyIntent
        )
            .addRemoteInput(remoteInput)
            .build()

        // Build notification
        val notiBuilder = NotificationCompat.Builder(cxt, QUICKADD_CHANNEL_ID)
            .setContentTitle(cxt.resources.getString(R.string.add_long))
            .setContentText(NOTABLE)
            .setSmallIcon(smallicon)
            .setContentIntent(pIntent)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setLargeIcon(icon)

        if (defaultSharedPreferences(cxt).getBoolean("expand_buttons", true)) {
            notiBuilder.addAction(addAction)
            notiBuilder.addAction(
                R.drawable.ic_action_image_edit_dark,
                cxt.resources.getString(R.string.settings), jIntent
            )
        }

        // Android 14+ lets users swipe away ongoing notifications, so post it again when dismissed
        val refresh = Intent(cxt, NotificationActionReceiver::class.java)
        refresh.action = NotificationActionReceiver.ACTION_REFRESH_QUICKADD
        val refreshIntent = PendingIntent.getBroadcast(
            cxt, 0, refresh,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val noti: Notification = notiBuilder.build()
        noti.deleteIntent = refreshIntent

        val notificationManager = NotificationManagerCompat.from(cxt)

        // Keep the quick add notification always visible and not swipeable
        noti.flags = noti.flags or Notification.FLAG_ONGOING_EVENT
        noti.flags = noti.flags or Notification.FLAG_NO_CLEAR

        notificationManager.notify(-1, noti)
    }

    /**
     * Shows a short notification with an Undo action after a reminder is swiped away.
     */
    @SuppressLint("NewApi", "MissingPermission")
    fun buildUndoNotif(item: NotificationItem?) {
        if (item == null || !canPostNotifications(cxt)) {
            return
        }
        ensureUndoChannel(cxt)

        val undo = Intent(cxt, NotificationActionReceiver::class.java)
        undo.action = NotificationActionReceiver.ACTION_UNDO
        undo.putExtra("id", item.id)
        undo.putExtra("title", item.title)
        undo.putExtra("longtext", item.longText)
        undo.putExtra("icon", item.icon)
        undo.putExtra("time", item.time)
        undo.putExtra("reminder_time", item.reminderTime)
        val undoIntent = PendingIntent.getBroadcast(
            cxt, UNDO_NOTIFICATION_ID, undo,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = item.title ?: ""
        val builder = NotificationCompat.Builder(cxt, UNDO_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_status_icon)
            .setContentTitle(cxt.getString(R.string.undo_dismissed))
            .setContentText(title)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setAutoCancel(true)
            .addAction(R.drawable.ic_action_ic_done, cxt.getString(R.string.undo), undoIntent)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setTimeoutAfter(UNDO_TIMEOUT_MS)
        }
        NotificationManagerCompat.from(cxt).notify(UNDO_NOTIFICATION_ID, builder.build())
    }

    fun cancelUndoNotif() {
        NotificationManagerCompat.from(cxt).cancel(UNDO_NOTIFICATION_ID)
    }

    /**
     * Builds a notification and shows it
     * @param item object
     */
    @SuppressLint("NewApi", "MissingPermission")
    @Suppress("DEPRECATION")
    fun buildNotif(item: NotificationItem?, isAlarm: Boolean) {
        if (item == null || !canPostNotifications(cxt)) {
            return
        }

        Log.i(NOTABLE, "Building id: " + item.id)

        val smallicon = R.drawable.ic_stat_status_icon
        val iconId = when (item.icon) {
            NotificationItem.CHECKMARK_ORANGE -> R.drawable.ic_checkmark_orange
            NotificationItem.CHECKMARK_RED -> R.drawable.ic_checkmark_red
            NotificationItem.CHECKMARK_GREEN -> R.drawable.ic_checkmark_green
            else -> R.drawable.ic_checkmark_gray
        }
        val icon: Bitmap = BitmapFactory.decodeResource(cxt.resources, iconId)

        val titleText = item.title ?: ""
        val rawLongText = item.longText ?: ""

        val input = rawLongText.split("\n")
        var secondLine = ""
        var tickerText = titleText
        if (input.size >= 2 || input[0].length >= 2) {
            secondLine = input[0]
            tickerText += " : " + secondLine
        }
        if (input.size > 1) {
            secondLine += "..."
        }
        var longtext = rawLongText
        if (item.reminderTime > 0) {
            // write the reminder time
            val alarmString = "\n" + DateFormat.getLongDateFormat(cxt).format(item.reminderTime) + " " +
                DateFormat.getTimeFormat(cxt).format(item.reminderTime)
            secondLine += alarmString
            longtext += alarmString
        }

        val prefs: SharedPreferences = defaultSharedPreferences(cxt)
        // CREATE THE INTENT TO LAUNCH EDIT

        val j = Intent(cxt, MainActivity::class.java)
        val jBundle = Bundle()
        jBundle.putInt("id", item.id)
        j.putExtras(jBundle)
        val jIntent = PendingIntent.getActivity(
            cxt, item.id, j,
            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // INTENT TO DISMISS: sent to a BroadcastReceiver, so no background Service is needed
        val s = Intent(cxt, NotificationActionReceiver::class.java)
        s.action = NotificationActionReceiver.ACTION_DISMISS
        s.putExtra("id", item.id)
        val spIntent = PendingIntent.getBroadcast(
            cxt, item.id, s,
            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // CREATE THE INTENT WHEN THE NOTIFICATION IS CLICKED
        val onClickAction = prefs.getString("onClickAction", "2")?.toIntOrNull() ?: 2
        val pIntent: PendingIntent = when (onClickAction) {
            2 -> { // detail
                val i = Intent(cxt, DetailActivity::class.java)
                val iBundle = Bundle()
                iBundle.putInt("id", item.id)
                i.putExtras(iBundle)
                PendingIntent.getActivity(
                    cxt, item.id, i,
                    PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            3 -> jIntent // edit
            else -> spIntent // dismiss
        }

        // build the title
        val title: String = if (isAlarm) {
            cxt.resources.getString(R.string.alarm) + ": " + titleText
        } else {
            titleText
        }

        // Build notification
        val builder = NotificationCompat.Builder(cxt, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(secondLine)
            .setSmallIcon(smallicon)
            .setContentIntent(pIntent)
            .setStyle(NotificationCompat.BigTextStyle().bigText(longtext))
            .setTicker(tickerText)
            .setPriority(Notification.PRIORITY_HIGH)
            .setWhen(item.time)
            .setDeleteIntent(spIntent)
            .setVisibility(
                if (prefs.getBoolean("show_on_lock_screen", false))
                    NotificationCompat.VISIBILITY_PRIVATE
                else
                    NotificationCompat.VISIBILITY_SECRET
            )
            .setLargeIcon(icon)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            builder.setGroup(GROUP_KEY)
        }

        if (prefs.getBoolean("expand_buttons", true)) {
            builder.addAction(
                R.drawable.ic_action_image_edit_dark,
                cxt.resources.getString(R.string.edit), jIntent
            )
                .addAction(
                    R.drawable.ic_action_ic_done,
                    cxt.resources.getString(R.string.done), spIntent
                )
        }
        val noti: Notification = builder.build()
        noti.deleteIntent = spIntent

        val priority = when (prefs.getString("priority", "normal")) {
            "low" -> Notification.PRIORITY_LOW
            "min" -> Notification.PRIORITY_MIN
            else -> null
        }
        if (priority != null && Build.VERSION.SDK_INT > 15) {
            try {
                noti.priority = priority
            } catch (e: Exception) {
                Log.w(NOTABLE, "Could not set notification priority", e)
            }
        }

        if (isAlarm) {
            // Set off the Alarm
            noti.priority = Notification.PRIORITY_HIGH
            noti.flags = noti.flags or Notification.FLAG_ONGOING_EVENT
            noti.flags = noti.flags or Notification.FLAG_NO_CLEAR
            noti.flags = noti.flags or Notification.FLAG_SHOW_LIGHTS

            noti.`when` = Calendar.getInstance().timeInMillis

            noti.defaults = noti.defaults or Notification.DEFAULT_VIBRATE
            noti.defaults = noti.defaults or Notification.DEFAULT_LIGHTS

            // Load the ringtone
            val strRingtonePreference = prefs.getString("notification_sound", "DEFAULT_SOUND")
            try {
                noti.sound = Uri.parse(strRingtonePreference)
            } catch (e: Exception) {
                Log.w(NOTABLE, "Could not parse notification sound", e)
            }
        }

        val notificationManager = NotificationManagerCompat.from(cxt)

        if (!prefs.getBoolean("swipe", false)) {
            noti.flags = noti.flags or Notification.FLAG_ONGOING_EVENT
            noti.flags = noti.flags or Notification.FLAG_NO_CLEAR
        }
        notificationManager.notify(item.id, noti)

        updateSummary(cxt)
    }
}
