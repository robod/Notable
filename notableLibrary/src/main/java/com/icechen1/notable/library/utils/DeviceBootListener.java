package com.icechen1.notable.library.utils;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import com.icechen1.notable.library.NotificationService;

public class DeviceBootListener extends BroadcastReceiver
{

@Override
public void onReceive(final Context context, Intent intent)
{
    final PendingResult pendingResult = goAsync();
    final Context appContext = context.getApplicationContext();
    new Thread(new Runnable() {
        @Override
        public void run() {
            try {
                NotificationService.restoreNotifications(appContext);
            } catch (Throwable t) {
                Log.e("NOTABLE", "Error restoring notifications after boot", t);
            } finally {
                pendingResult.finish();
            }
        }
    }).start();
}
}
