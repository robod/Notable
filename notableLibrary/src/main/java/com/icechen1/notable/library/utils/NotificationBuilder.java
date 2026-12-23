package com.icechen1.notable.library.utils;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.preference.PreferenceManager;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.RemoteInput;
import android.text.format.DateFormat;
import android.util.Log;

import com.icechen1.notable.library.PreferencesActivity;
import com.icechen1.notable.library.R;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class NotificationBuilder {
    public static final String NOTABLE = "Notable";
    public static final String CHANNEL_ID = "notable_notifications";
    public static final String GROUP_KEY = "notable";
    public static final String UNDO_CHANNEL_ID = "notable_undo";
    public static final String QUICKADD_CHANNEL_ID = "notable_quickadd";
    private static final int SUMMARY_NOTIFICATION_ID = 1000000;
    private static final int UNDO_NOTIFICATION_ID = 2000000;
    private static final long UNDO_TIMEOUT_MS = 10000;
    private static final int SUMMARY_MAX_LINES = 5;
    Context cxt;

    // Key for the string that's delivered in the action's intent
    public static final String KEY_NEW_NOTIFICATION = "key_new_notificaiton";

    public NotificationBuilder(Context cxt) {
        this.cxt = cxt;
        ensureChannel(cxt);
    }

    public static void ensureChannel(Context context) {
        ensureChannel(context, CHANNEL_ID, NotificationManager.IMPORTANCE_HIGH, true);
    }

    public static void ensureUndoChannel(Context context) {
        ensureChannel(context, UNDO_CHANNEL_ID, NotificationManager.IMPORTANCE_LOW, false);
    }

    public static void ensureQuickAddChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm =
                    (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && nm.getNotificationChannel(QUICKADD_CHANNEL_ID) == null) {
                NotificationChannel channel = new NotificationChannel(QUICKADD_CHANNEL_ID,
                        context.getString(R.string.quickadd_channel_name),
                        NotificationManager.IMPORTANCE_LOW);
                channel.setSound(null, null);
                channel.enableVibration(false);
                channel.setShowBadge(false);
                nm.createNotificationChannel(channel);
            }
        }
    }

    private static void ensureChannel(Context context, String channelId, int importance,
                                      boolean alert) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm =
                    (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && nm.getNotificationChannel(channelId) == null) {
                NotificationChannel channel = new NotificationChannel(channelId,
                        context.getString(R.string.app_name), importance);
                channel.enableVibration(alert);
                channel.enableLights(alert);
                if (!alert) {
                    channel.setSound(null, null);
                    channel.setShowBadge(false);
                }
                nm.createNotificationChannel(channel);
            }
        }
    }

    private static boolean canPostNotifications(Context context) {
        if (Build.VERSION.SDK_INT >= 33) {
            return context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    @SuppressLint("MissingPermission")
    public boolean buildShortCutNotif() {
        if (!canPostNotifications(cxt)) {
            return false;
        }
        ensureQuickAddChannel(cxt);
        Bitmap icon = BitmapFactory.decodeResource(cxt.getResources(), R.drawable.ic_checkmark_blue);
        int smallicon = R.drawable.ic_stat_add_msg;

        Intent i = new Intent(cxt, com.icechen1.notable.library.MainActivity_.class);
        PendingIntent pIntent = PendingIntent.getActivity(cxt, 0, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        // RemoteInput needs a mutable PendingIntent so the system can insert the reply
        PendingIntent replyIntent = PendingIntent.getActivity(cxt, 1,
                new Intent(cxt, com.icechen1.notable.library.MainActivity_.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);

        Intent j = new Intent(cxt, PreferencesActivity.class);
        PendingIntent jIntent = PendingIntent.getActivity(cxt, 0, j,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String replyLabel = cxt.getResources().getString(R.string.add);
        RemoteInput remoteInput = new RemoteInput.Builder(KEY_NEW_NOTIFICATION)
                .setLabel(replyLabel)
                .build();

        // Create the reply action and add the remote input
        NotificationCompat.Action addAction =
                new NotificationCompat.Action.Builder(R.drawable.ic_action_add,
                        cxt.getString(R.string.add), replyIntent)
                        .addRemoteInput(remoteInput)
                        .build();

        // Build notification
        NotificationCompat.Builder notiBuilder = new NotificationCompat.Builder(cxt, QUICKADD_CHANNEL_ID)
                .setContentTitle(cxt.getResources().getString(R.string.add_long))
                .setContentText(NOTABLE)
                .setSmallIcon(smallicon)
                .setContentIntent(pIntent)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .setVisibility(NotificationCompat.VISIBILITY_SECRET)
                .setLargeIcon(icon);

        if (PreferenceManager.getDefaultSharedPreferences(cxt).getBoolean("expand_buttons", true)) {
            notiBuilder.addAction(addAction);
            notiBuilder.addAction(R.drawable.ic_action_image_edit_dark,
                    cxt.getResources().getString(R.string.settings), jIntent);
        }

        // Android 14+ lets users swipe away ongoing notifications, so post it again when dismissed
        Intent refresh = new Intent(cxt, NotificationActionReceiver.class);
        refresh.setAction(NotificationActionReceiver.ACTION_REFRESH_QUICKADD);
        PendingIntent refreshIntent = PendingIntent.getBroadcast(cxt, 0, refresh,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification noti = notiBuilder.build();
        noti.deleteIntent = refreshIntent;

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(cxt);

        // Keep the quick add notification always visible and not swipeable
        noti.flags |= Notification.FLAG_ONGOING_EVENT;
        noti.flags |= Notification.FLAG_NO_CLEAR;

        notificationManager.notify(-1, noti);
        return false;
    }

    /**
     * Shows a short notification with an Undo action after a reminder is swiped away.
     */
    @SuppressLint({"NewApi", "MissingPermission"})
    public boolean buildUndoNotif(NotificationItem item) {
        if (item == null || !canPostNotifications(cxt)) {
            return false;
        }
        ensureUndoChannel(cxt);

        Intent undo = new Intent(cxt, NotificationActionReceiver.class);
        undo.setAction(NotificationActionReceiver.ACTION_UNDO);
        undo.putExtra("id", item.getID());
        undo.putExtra("title", item.getTitle());
        undo.putExtra("longtext", item.getLongText());
        undo.putExtra("icon", item.getIcon());
        undo.putExtra("time", item.getTime());
        undo.putExtra("reminder_time", item.getReminderTime());
        PendingIntent undoIntent = PendingIntent.getBroadcast(cxt, UNDO_NOTIFICATION_ID, undo,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String title = item.getTitle() == null ? "" : item.getTitle();
        NotificationCompat.Builder builder = new NotificationCompat.Builder(cxt, UNDO_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_status_icon)
                .setContentTitle(cxt.getString(R.string.undo_dismissed))
                .setContentText(title)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setVisibility(NotificationCompat.VISIBILITY_SECRET)
                .setAutoCancel(true)
                .addAction(R.drawable.ic_action_ic_done, cxt.getString(R.string.undo), undoIntent);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setTimeoutAfter(UNDO_TIMEOUT_MS);
        }
        NotificationManagerCompat.from(cxt).notify(UNDO_NOTIFICATION_ID, builder.build());
        return true;
    }

    public void cancelUndoNotif() {
        NotificationManagerCompat.from(cxt).cancel(UNDO_NOTIFICATION_ID);
    }

    /**
     * Builds a notification and shows it
     * @param item object
     * @return true if successful
     */
    @SuppressLint({"NewApi", "MissingPermission"})
    public boolean buildNotif(NotificationItem item, boolean isAlarm) {
        if (item == null || !canPostNotifications(cxt)) {
            return false;
        }

        Log.i(NOTABLE, "Building id: " + item.getID());

        int smallicon = R.drawable.ic_stat_status_icon;
        int iconId = R.drawable.ic_checkmark_gray;
        String iconName = item.getIcon();
        if (NotificationItem.CHECKMARK_ORANGE.equals(iconName)) {
            iconId = R.drawable.ic_checkmark_orange;
        } else if (NotificationItem.CHECKMARK_RED.equals(iconName)) {
            iconId = R.drawable.ic_checkmark_red;
        } else if (NotificationItem.CHECKMARK_GREEN.equals(iconName)) {
            iconId = R.drawable.ic_checkmark_green;
        }
        Bitmap icon = BitmapFactory.decodeResource(cxt.getResources(), iconId);

        String titleText = item.getTitle() == null ? "" : item.getTitle();
        String rawLongText = item.getLongText() == null ? "" : item.getLongText();

        String[] input = rawLongText.split("\n");
        String secondLine, tickerText = titleText;
        if (input.length == 0) {
            secondLine = "";
        } else if (input.length < 2 && input[0].length() < 2) {
            secondLine = "";
        } else {
            secondLine = input[0];
            tickerText += " : " + secondLine;
        }
        if (input.length > 1) {
            secondLine += "...";
        }
        String longtext = rawLongText;
        if (item.getReminderTime() > 0) {
            // write the reminder time
            String alarmString = "\n" + DateFormat.getLongDateFormat(cxt).format(item.getReminderTime()) + " " +
                    DateFormat.getTimeFormat(cxt).format(item.getReminderTime());
            secondLine += alarmString;
            longtext += alarmString;
        }

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(cxt);
        // CREATE THE INTENT TO LAUNCH EDIT

        Intent j = new Intent(cxt, com.icechen1.notable.library.MainActivity_.class);
        Bundle jBundle = new Bundle();
        jBundle.putInt("id", item.getID());
        j.putExtras(jBundle);
        PendingIntent jIntent = PendingIntent.getActivity(cxt, item.getID(), j,
                PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        // INTENT TO DISMISS: sent to a BroadcastReceiver, so no background Service is needed
        Intent s = new Intent(cxt, NotificationActionReceiver.class);
        s.setAction(NotificationActionReceiver.ACTION_DISMISS);
        s.putExtra("id", item.getID());
        PendingIntent spIntent = PendingIntent.getBroadcast(cxt, item.getID(), s,
                PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        // CREATE THE INTENT WHEN THE NOTIFICATION IS CLICKED
        PendingIntent pIntent;
        String onClickActionValue = prefs.getString("onClickAction", "2");
        int onClickAction;
        try {
            onClickAction = Integer.parseInt(onClickActionValue);
        } catch (Exception e) {
            onClickAction = 2;
        }
        switch (onClickAction) {
            case 2: // detail
                Intent i = new Intent(cxt, com.icechen1.notable.library.DetailActivity_.class);
                Bundle iBundle = new Bundle();
                iBundle.putInt("id", item.getID());
                i.putExtras(iBundle);
                pIntent = PendingIntent.getActivity(cxt, item.getID(), i,
                        PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                break;
            case 3: // edit
                pIntent = jIntent;
                break;
            default: // dismiss
                pIntent = spIntent;
                break;
        }

        // build the title
        String title;
        if (isAlarm) {
            title = cxt.getResources().getString(R.string.alarm) + ": " + titleText;
        } else {
            title = titleText;
        }

        // Build notification
        NotificationCompat.Builder builder = new NotificationCompat.Builder(cxt, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(secondLine)
                .setSmallIcon(smallicon)
                .setContentIntent(pIntent)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(longtext))
                .setTicker(tickerText)
                .setPriority(Notification.PRIORITY_HIGH)
                .setWhen(item.getTime())
                .setDeleteIntent(spIntent)
                .setVisibility(prefs.getBoolean("show_on_lock_screen", false) ? NotificationCompat.VISIBILITY_PRIVATE : NotificationCompat.VISIBILITY_SECRET)
                .setLargeIcon(icon);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            builder.setGroup(GROUP_KEY);
        }

        if (prefs.getBoolean("expand_buttons", true)) {
            builder.addAction(R.drawable.ic_action_image_edit_dark, cxt.getResources().getString(R.string.edit), jIntent)
                    .addAction(R.drawable.ic_action_ic_done, cxt.getResources().getString(R.string.done), spIntent);
        }
        Notification noti = builder.build();
        noti.deleteIntent = spIntent;

        if ("low".equals(prefs.getString("priority", "normal"))) {
            try {
                if (Build.VERSION.SDK_INT > 15) {
                    noti.priority = Notification.PRIORITY_LOW;
                }
            } catch (Exception e) {
                Log.w(NOTABLE, "Could not set low priority", e);
            }
        }

        if ("min".equals(prefs.getString("priority", "normal"))) {
            try {
                if (Build.VERSION.SDK_INT > 15) {
                    noti.priority = Notification.PRIORITY_MIN;
                }
            } catch (Exception e) {
                Log.w(NOTABLE, "Could not set min priority", e);
            }
        }

        if (isAlarm) {
            // Set off the Alarm
            noti.priority = Notification.PRIORITY_HIGH;
            noti.flags |= Notification.FLAG_ONGOING_EVENT;
            noti.flags |= Notification.FLAG_NO_CLEAR;
            noti.flags |= Notification.FLAG_SHOW_LIGHTS;

            noti.when = Calendar.getInstance().getTimeInMillis();

            noti.defaults |= Notification.DEFAULT_VIBRATE;
            noti.defaults |= Notification.DEFAULT_LIGHTS;

            // Load the ringtone
            String strRingtonePreference = prefs.getString("notification_sound", "DEFAULT_SOUND");
            try {
                noti.sound = Uri.parse(strRingtonePreference);
            } catch (Exception e) {
                Log.w(NOTABLE, "Could not parse notification sound", e);
            }
        }

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(cxt);

        if (!prefs.getBoolean("swipe", false)) {
            noti.flags |= Notification.FLAG_ONGOING_EVENT;
            noti.flags |= Notification.FLAG_NO_CLEAR;
        }
        notificationManager.notify(item.getID(), noti);

        updateSummary(cxt);
        return true;
    }

    /**
     * Shows one group summary notification with the active reminders, or removes it
     * when there are none left.
     */
    @SuppressLint("MissingPermission")
    public static void updateSummary(Context context) {
        if (!canPostNotifications(context)) {
            return;
        }
        ensureChannel(context);

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            // Notification groups with a summary are only used on Android 7+
            return;
        }

        List<NotificationItem> items;
        NotificationDataSource datasource = new NotificationDataSource(context);
        try {
            datasource.open();
            items = datasource.getAllItems();
        } finally {
            datasource.close();
        }

        int count = 0;
        List<String> lines = new ArrayList<String>();
        if (items != null) {
            for (NotificationItem item : items) {
                if (item == null || item.getDismissed()) {
                    continue;
                }
                count++;
                if (lines.size() < SUMMARY_MAX_LINES) {
                    String title = item.getTitle();
                    lines.add(title == null || title.length() == 0 ? NOTABLE : title);
                }
            }
        }

        if (count == 0) {
            notificationManager.cancel(SUMMARY_NOTIFICATION_ID);
            return;
        }

        Intent open = new Intent(context, com.icechen1.notable.library.MainActivity_.class);
        PendingIntent contentIntent = PendingIntent.getActivity(context, SUMMARY_NOTIFICATION_ID, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String countText = context.getResources()
                .getQuantityString(R.plurals.notification_count, count, count);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_status_icon)
                .setContentTitle(context.getString(R.string.app_name))
                .setContentText(countText)
                .setContentIntent(contentIntent)
                .setGroup(GROUP_KEY)
                .setGroupSummary(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setVisibility(NotificationCompat.VISIBILITY_SECRET)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN);

        if (lines.size() > 1) {
            NotificationCompat.InboxStyle style = new NotificationCompat.InboxStyle();
            for (String line : lines) {
                style.addLine(line);
            }
            if (count > lines.size()) {
                style.setSummaryText("+" + (count - lines.size()));
            }
            builder.setStyle(style);
        }

        Notification summary = builder.build();
        summary.flags |= Notification.FLAG_NO_CLEAR;
        notificationManager.notify(SUMMARY_NOTIFICATION_ID, summary);
    }
}
