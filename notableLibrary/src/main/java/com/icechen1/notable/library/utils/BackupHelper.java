package com.icechen1.notable.library.utils;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/**
 * Exports and imports all reminders (active and history) as JSON text.
 */
public final class BackupHelper {

    private static final int VERSION = 1;

    private BackupHelper() {
    }

    public static String exportJson(Context context) throws Exception {
        NotificationDataSource datasource = new NotificationDataSource(context);
        List<NotificationItem> items;
        try {
            datasource.open();
            items = datasource.getAllItems();
        } finally {
            datasource.close();
        }

        JSONArray array = new JSONArray();
        if (items != null) {
            for (NotificationItem item : items) {
                if (item == null) {
                    continue;
                }
                JSONObject object = new JSONObject();
                object.put("id", item.getID());
                object.put("title", item.getTitle() == null ? "" : item.getTitle());
                object.put("longtext", item.getLongText() == null ? "" : item.getLongText());
                object.put("time", item.getTime());
                object.put("icon", item.getIcon() == null
                        ? NotificationItem.CHECKMARK_GRAY : item.getIcon());
                object.put("reminder", item.getReminderTime());
                object.put("dismissed", item.getDismissed());
                object.put("pinned", item.getPinned());
                array.put(object);
            }
        }

        JSONObject root = new JSONObject();
        root.put("version", VERSION);
        root.put("items", array);
        return root.toString();
    }

    public static int importJson(Context context, String json) throws Exception {
        JSONObject root = new JSONObject(json);
        JSONArray array = root.optJSONArray("items");
        if (array == null) {
            throw new Exception("Invalid backup file");
        }

        NotificationDataSource datasource = new NotificationDataSource(context);
        int imported = 0;
        try {
            datasource.open();
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.optJSONObject(i);
                if (object == null) {
                    continue;
                }
                NotificationItem item = new NotificationItem();
                item.setID(object.optInt("id", 0));
                item.setTitle(object.optString("title", ""));
                item.setLongText(object.optString("longtext", ""));
                item.setTime(object.optLong("time", System.currentTimeMillis()));
                item.setIcon(object.optString("icon", NotificationItem.CHECKMARK_GRAY));
                item.setReminderTime(object.optLong("reminder", 0));
                item.setDismissed(object.optBoolean("dismissed", false));
                item.setPinned(object.optBoolean("pinned", false));
                if (item.getID() > 0 && datasource.restoreItem(item)) {
                    imported++;
                }
            }
        } finally {
            datasource.close();
        }
        return imported;
    }
}
