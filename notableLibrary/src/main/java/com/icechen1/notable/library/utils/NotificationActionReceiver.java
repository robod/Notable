package com.icechen1.notable.library.utils;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import com.icechen1.notable.library.NotificationService;

/**
 * Handles notification actions and alarms without starting a background Service.
 */
public class NotificationActionReceiver extends BroadcastReceiver {

    public static final String ACTION_DISMISS = "com.icechen1.notable.action.DISMISS";
    public static final String ACTION_ALARM = "com.icechen1.notable.action.ALARM";

    @Override
    public void onReceive(final Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) {
            return;
        }
        final PendingResult pendingResult = goAsync();
        final Context appContext = context.getApplicationContext();
        final String action = intent.getAction();
        final int id = intent.getIntExtra("id", -1);

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (ACTION_DISMISS.equals(action)) {
                        NotificationService.dismissSync(appContext, id);
                    } else if (ACTION_ALARM.equals(action)) {
                        NotificationService.createAlarmNotificationSync(appContext, id);
                    }
                } catch (Throwable t) {
                    Log.e("NOTABLE", "Error handling notification action", t);
                } finally {
                    pendingResult.finish();
                }
            }
        }).start();
    }
}
