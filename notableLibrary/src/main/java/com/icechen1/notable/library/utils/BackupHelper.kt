package com.icechen1.notable.library.utils

import android.content.Context

import org.json.JSONArray
import org.json.JSONObject

/**
 * Exports and imports all reminders (active and history) as JSON text.
 */
object BackupHelper {

    private const val VERSION = 1

    @JvmStatic
    @Throws(Exception::class)
    fun exportJson(context: Context): String {
        val datasource = NotificationDataSource(context)
        val items: List<NotificationItem>
        try {
            datasource.open()
            items = datasource.getAllItems()
        } finally {
            datasource.close()
        }

        val array = JSONArray()
        for (item in items) {
            if (item == null) {
                continue
            }
            val obj = JSONObject()
            obj.put("id", item.getID())
            obj.put("title", item.getTitle() ?: "")
            obj.put("longtext", item.getLongText() ?: "")
            obj.put("time", item.getTime())
            obj.put("icon", item.getIcon() ?: NotificationItem.CHECKMARK_GRAY)
            obj.put("reminder", item.getReminderTime())
            obj.put("dismissed", item.getDismissed())
            obj.put("pinned", item.getPinned())
            array.put(obj)
        }

        val root = JSONObject()
        root.put("version", VERSION)
        root.put("items", array)
        return root.toString()
    }

    @JvmStatic
    @Throws(Exception::class)
    fun importJson(context: Context, json: String): Int {
        val root = JSONObject(json)
        val array = root.optJSONArray("items") ?: throw Exception("Invalid backup file")

        val datasource = NotificationDataSource(context)
        var imported = 0
        try {
            datasource.open()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val item = NotificationItem()
                item.setID(obj.optInt("id", 0))
                item.setTitle(obj.optString("title", ""))
                item.setLongText(obj.optString("longtext", ""))
                item.setTime(obj.optLong("time", System.currentTimeMillis()))
                item.setIcon(obj.optString("icon", NotificationItem.CHECKMARK_GRAY))
                item.setReminderTime(obj.optLong("reminder", 0))
                item.setDismissed(obj.optBoolean("dismissed", false))
                item.setPinned(obj.optBoolean("pinned", false))
                if (item.getID() > 0 && datasource.restoreItem(item)) {
                    imported++
                }
            }
        } finally {
            datasource.close()
        }
        return imported
    }
}
