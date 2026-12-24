package com.icechen1.notable.library.utils

import android.content.Context

import org.json.JSONArray
import org.json.JSONObject

/**
 * Exports and imports all reminders (active and history) as JSON text.
 */
object BackupHelper {

    private const val VERSION = 1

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
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("title", item.title ?: "")
            obj.put("longtext", item.longText ?: "")
            obj.put("time", item.time)
            obj.put("icon", item.icon ?: NotificationItem.CHECKMARK_GRAY)
            obj.put("reminder", item.reminderTime)
            obj.put("dismissed", item.dismissed)
            obj.put("pinned", item.pinned)
            array.put(obj)
        }

        val root = JSONObject()
        root.put("version", VERSION)
        root.put("items", array)
        return root.toString()
    }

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
                item.id = obj.optInt("id", 0)
                item.title = obj.optString("title", "")
                item.longText = obj.optString("longtext", "")
                item.time = obj.optLong("time", System.currentTimeMillis())
                item.icon = obj.optString("icon", NotificationItem.CHECKMARK_GRAY)
                item.reminderTime = obj.optLong("reminder", 0)
                item.dismissed = obj.optBoolean("dismissed", false)
                item.pinned = obj.optBoolean("pinned", false)
                if (item.id > 0 && datasource.restoreItem(item)) {
                    imported++
                }
            }
        } finally {
            datasource.close()
        }
        return imported
    }
}
