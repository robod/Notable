package com.icechen1.notable.library;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.util.Log;

import com.icechen1.notable.library.utils.NotificationActionReceiver;
import com.icechen1.notable.library.utils.NotificationBuilder;
import com.icechen1.notable.library.utils.NotificationDataSource;
import com.icechen1.notable.library.utils.NotificationItem;

import java.util.Calendar;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Helper for notification work. It no longer runs as a Service, so Android background
 * service limits cannot block it. Tasks run one at a time on a background thread.
 */
public final class NotificationService {
    public static final String ACTION = "action";
    private static final String TAG = "Notable";

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private NotificationService() {
    }

    public static void addAsync(Context context, final Bundle action) {
        final Context appContext = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    addSync(appContext, action);
                } catch (Throwable t) {
                    Log.e(TAG, "Error adding notification", t);
                }
            }
        });
    }

    public static void dismissAsync(Context context, final int id) {
        final Context appContext = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    dismissSync(appContext, id);
                } catch (Throwable t) {
                    Log.e(TAG, "Error dismissing notification", t);
                }
            }
        });
    }

    public static void restoreItemAsync(Context context, final NotificationItem item) {
        final Context appContext = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    restoreItem(appContext, item);
                } catch (Throwable t) {
                    Log.e(TAG, "Error restoring notification", t);
                }
            }
        });
    }

    public static void restoreItemSync(Context context, NotificationItem item) {
        restoreItem(context, item);
    }

    private static void restoreItem(Context context, NotificationItem item) {
        if (item == null) {
            return;
        }
        NotificationDataSource datasource = new NotificationDataSource(context);
        NotificationItem restored;
        try {
            datasource.open();
            datasource.restoreItem(item);
            restored = datasource.getItem(item.getID());
        } finally {
            datasource.close();
        }
        if (restored == null) {
            restored = item;
        }
        long now = Calendar.getInstance().getTimeInMillis();
        if (restored.getReminderTime() > 0 && restored.getReminderTime() > now) {
            setUpNextRun(context, restored);
        }
        NotificationBuilder build = new NotificationBuilder(context);
        if (restored.getReminderTime() > 0 && restored.getReminderTime() <= now) {
            build.buildNotif(restored, true);
        } else {
            build.buildNotif(restored, false);
        }
    }

    public static void restoreAsync(Context context) {
        final Context appContext = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    restoreNotifications(appContext);
                } catch (Throwable t) {
                    Log.e(TAG, "Error restoring notifications", t);
                }
            }
        });
    }

    public static void refreshQuickAddAsync(Context context) {
        final Context appContext = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    refreshQuickAdd(appContext);
                } catch (Throwable t) {
                    Log.e(TAG, "Error updating quick add notification", t);
                }
            }
        });
    }

    public static void refreshQuickAdd(Context context) {
        if (PreferenceManager.getDefaultSharedPreferences(context).getBoolean("shortcut", true)) {
            new NotificationBuilder(context).buildShortCutNotif();
        } else {
            NotificationManager notificationManager =
                    (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (notificationManager != null) {
                try {
                    notificationManager.cancel(-1);
                } catch (Exception e) {
                    Log.w(TAG, "Could not cancel quick add notification", e);
                }
            }
        }
    }

    public static void addSync(Context context, Bundle action) {
        if (action == null) {
            return;
        }
        String title = action.getString("title");
        String longtext = action.getString("longtext");
        String icon = action.getString("icon");
        long reminderTime = action.getLong("reminder_time", 0);

        NotificationItem notif;
        NotificationDataSource datasource = new NotificationDataSource(context);
        try {
            datasource.open();
            notif = datasource.createNotif(title, longtext, icon, reminderTime);
        } finally {
            datasource.close();
        }
        if (notif == null) {
            return;
        }

        new NotificationBuilder(context).buildNotif(notif, false);

        // Delete old notification item if editing
        int oldNoifId = action.getInt("old_noif_id", -1);
        if (oldNoifId != -1) {
            dismissSync(context, oldNoifId);
        }

        if (reminderTime > 0) {
            setUpNextRun(context, notif);
        }
    }

    /**
     * Dismisses a reminder and shows an undo notification in the notification shade.
     */
    public static void dismissWithUndoSync(Context context, int id) {
        if (id < 0) {
            return;
        }
        NotificationItem item;
        NotificationDataSource datasource = new NotificationDataSource(context);
        try {
            datasource.open();
            item = datasource.getItem(id);
        } finally {
            datasource.close();
        }
        dismissSync(context, id);
        if (item != null) {
            item.setDismissed(false);
            new NotificationBuilder(context).buildUndoNotif(item);
        }
    }

    /**
     * Undoes a dismissal made from the notification shade.
     */
    public static void undoDismissSync(Context context, NotificationItem item) {
        if (item == null) {
            return;
        }
        new NotificationBuilder(context).cancelUndoNotif();
        NotificationDataSource datasource = new NotificationDataSource(context);
        try {
            datasource.open();
            datasource.restoreItem(item);
        } finally {
            datasource.close();
        }
        NotificationItem restored = item;
        datasource = new NotificationDataSource(context);
        try {
            datasource.open();
            NotificationItem fromDb = datasource.getItem(item.getID());
            if (fromDb != null) {
                restored = fromDb;
            }
        } finally {
            datasource.close();
        }
        long now = Calendar.getInstance().getTimeInMillis();
        if (restored.getReminderTime() > 0 && restored.getReminderTime() > now) {
            setUpNextRun(context, restored);
        }
        new NotificationBuilder(context).buildNotif(restored,
                restored.getReminderTime() > 0 && restored.getReminderTime() <= now);
    }

    public static void dismissSync(Context context, int id) {
        if (id < 0) {
            return;
        }
        new NotificationBuilder(context).cancelUndoNotif();
        NotificationDataSource datasource = new NotificationDataSource(context);
        try {
            datasource.open();
            if (PreferenceManager.getDefaultSharedPreferences(context).getBoolean("enable_history", true)) {
                datasource.dismissItem(id);
            } else {
                datasource.deleteItem(id);
            }
        } finally {
            datasource.close();
        }

        NotificationManager notificationManager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (notificationManager != null) {
            notificationManager.cancel(id);
        }
        NotificationBuilder.updateSummary(context);
    }

    public static void createAlarmNotificationSync(Context context, int id) {
        NotificationManager notificationManager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (notificationManager != null) {
            notificationManager.cancel(id);
        }

        NotificationDataSource datasource = new NotificationDataSource(context);
        try {
            datasource.open();
            NotificationItem item = datasource.getItem(id);
            if (item != null) {
                new NotificationBuilder(context).buildNotif(item, true);
            }
        } finally {
            datasource.close();
        }
        NotificationBuilder.updateSummary(context);
    }

    private static void setUpNextRun(Context context, NotificationItem notif) {
        // Execute the alarms at the right time
        Intent intent = new Intent(context, NotificationActionReceiver.class);
        intent.setAction(NotificationActionReceiver.ACTION_ALARM);
        intent.putExtra("id", notif.id);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(context, notif.id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }

        if (Build.VERSION.SDK_INT >= 19) {
            try {
                if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                    // No exact alarm permission: use an inexact alarm instead of crashing
                    am.set(AlarmManager.RTC_WAKEUP, notif.getReminderTime(), pendingIntent);
                } else {
                    am.setExact(AlarmManager.RTC_WAKEUP, notif.getReminderTime(), pendingIntent);
                }
            } catch (SecurityException e) {
                Log.w(TAG, "Exact alarm not allowed, using inexact alarm", e);
                am.set(AlarmManager.RTC_WAKEUP, notif.getReminderTime(), pendingIntent);
            }
        } else {
            am.set(AlarmManager.RTC_WAKEUP, notif.getReminderTime(), pendingIntent);
        }

        Log.d(TAG, "Created alarm at: " + notif.getReminderTime());
        Log.d(TAG, "with id: " + notif.id);
    }

    /**
     * Recreates all pending notifications and alarms. Runs synchronously, so call it
     * from a worker thread or through restoreAsync().
     */
    public static void restoreNotifications(Context context) {
        Log.d(TAG, "Notable Booting");
        NotificationDataSource datasource = new NotificationDataSource(context);
        List<NotificationItem> notif;
        try {
            datasource.open();
            notif = datasource.getAllItems();
        } finally {
            datasource.close();
        }

        NotificationBuilder build = new NotificationBuilder(context);
        for (NotificationItem i : notif) {
            if (i == null || i.getDismissed()) {
                continue; // do not recreate dismissed ones
            }

            if (i.getReminderTime() > 0) {
                // (Re)Create the alarms
                if (i.getReminderTime() > Calendar.getInstance().getTimeInMillis()) {
                    setUpNextRun(context, i);
                } else {
                    build.buildNotif(i, true);
                }
            } else {
                build.buildNotif(i, false);
            }
        }

        refreshQuickAdd(context);
    }
}
