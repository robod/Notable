package com.icechen1.notable.library.utils;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import com.icechen1.notable.library.NotificationService;

/**
 * Handles notification actions and alarm alarms without starting a background Service.
 */
public class NotificationActionReceiver extends BroadcastReceiver {

    public static final String ACTION_DISMISS = "com.icechen1.notable.action.DISMISS";
    public static final String ACTION_ALARM = "com.icechen1.notable.action.ALARM";
    public static final String ACTION_UNDO = "com.icechen1.notable.action.UNDO";
    public static final String ACTION_REFRESH_QUICKADD = "com.icechen1.notable.action.REFRESH_QUICKADD";

    @Override
    public void onReceive(final Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) {
            return;
        }
        final PendingResult pendingResult = goAsync();
        final Context appContext = context.getApplicationContext();
        final String action = intent.getAction();
        final int id = intent.getIntExtra("id", -1);
        final NotificationItem undoItem = ACTION_UNDO.equals(action) ? readItem(intent) : null;

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (ACTION_DISMISS.equals(action)) {
                        NotificationService.dismissWithUndoSync(appContext, id);
                    } else if (ACTION_ALARM.equals(action)) {
                        NotificationService.createAlarmNotificationSync(appContext, id);
                    } else if (ACTION_UNDO.equals(action)) {
                        NotificationService.undoDismissSync(appContext, undoItem);
                    } else if (ACTION_REFRESH_QUICKADD.equals(action)) {
                        NotificationService.refreshQuickAdd(appContext);
                    }
                } catch (Throwable t) {
                    Log.e("NOTABLE", "Error handling notification action", t);
                } finally {
                    pendingResult.finish();
                }
            }
        }).start();
    }

    private static NotificationItem readItem(Intent intent) {
        int id = intent.getIntExtra("id", -1);
        if (id < 0) {
            return null;
        }
        NotificationItem item = new NotificationItem();
        item.setID(id);
        item.setTitle(intent.getStringExtra("title"));
        item.setLongText(intent.getStringExtra("longtext"));
        item.setIcon(intent.getStringExtra("icon"));
        item.setTime(intent.getLongExtra("time", 0));
        item.setReminderTime(intent.getLongExtra("reminder_time", 0));
        item.setDismissed(false);
        return item;
    }
}
