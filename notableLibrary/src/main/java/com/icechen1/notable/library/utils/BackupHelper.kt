package com.icechen1.notable.library.utils

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Exports and imports all reminders (active and history) as JSON text.
 *
 * Imports are validated and applied in one database transaction. By default an
 * existing reminder is never overwritten: a reminder from the file that uses an
 * id already in the database gets a new id.
 */
object BackupHelper {

    const val VERSION = 2
    const val MAX_ITEMS = 10_000

    enum class ImportMode { KEEP_EXISTING, REPLACE_EXISTING }

    class BackupException(message: String) : Exception(message)

    data class ImportPlan(
        val items: List<NotificationItem>,
        val newCount: Int,
        val existingCount: Int
    )

    data class ImportResult(
        val imported: Int,
        val added: Int,
        val replaced: Int
    )

    private val ICONS = setOf(
        NotificationItem.CHECKMARK_GRAY,
        NotificationItem.CHECKMARK_GREEN,
        NotificationItem.CHECKMARK_ORANGE,
        NotificationItem.CHECKMARK_RED
    )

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

    /**
     * Reads and validates a backup file. Throws [BackupException] when the text
     * is not a valid backup.
     */
    fun parseBackup(json: String): List<NotificationItem> {
        if (json.isBlank()) {
            throw BackupException("Empty backup file")
        }
        val root = try {
            JSONObject(json)
        } catch (e: JSONException) {
            throw BackupException("Invalid backup file")
        }
        val versionNumber = root.opt("version") as? Number
            ?: throw BackupException("Missing backup version")
        val versionValue = versionNumber.toDouble()
        if (versionValue.isNaN() || versionValue % 1.0 != 0.0) {
            throw BackupException("Unsupported backup version")
        }
        val version = versionNumber.toInt()
        if (version < 1 || version > VERSION) {
            throw BackupException("Unsupported backup version")
        }
        val array = root.optJSONArray("items")
            ?: throw BackupException("Invalid backup file")
        if (array.length() > MAX_ITEMS) {
            throw BackupException("Too many reminders in backup")
        }

        val items = ArrayList<NotificationItem>(array.length())
        val ids = HashSet<Int>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i)
                ?: throw BackupException("Invalid reminder in backup")
            val id = readId(obj)
            if (!ids.add(id)) {
                throw BackupException("Duplicate reminder in backup")
            }
            val item = NotificationItem()
            item.id = id
            item.title = readString(obj, "title", "")
            item.longText = readString(obj, "longtext", "")
            item.time = readLong(obj, "time", System.currentTimeMillis(), 0L)
            item.reminderTime = readLong(obj, "reminder", 0L, 0L)
            item.icon = readIcon(obj)
            item.dismissed = readBoolean(obj, "dismissed")
            item.pinned = readBoolean(obj, "pinned")
            items.add(item)
        }
        return items
    }

    fun analyzeImport(context: Context, json: String): ImportPlan {
        return analyzeImport(context, parseBackup(json))
    }

    fun analyzeImport(context: Context, items: List<NotificationItem>): ImportPlan {
        val ids = loadIds(context)
        val existing = items.count { it.id in ids }
        return ImportPlan(items, items.size - existing, existing)
    }

    fun importItems(
        context: Context,
        items: List<NotificationItem>,
        mode: ImportMode = ImportMode.KEEP_EXISTING
    ): ImportResult {
        if (items.isEmpty()) {
            return ImportResult(0, 0, 0)
        }
        val replace = mode == ImportMode.REPLACE_EXISTING
        val ids = loadIds(context)
        val replaced = if (replace) items.count { it.id in ids } else 0

        val datasource = NotificationDataSource(context)
        val inserted: Int
        try {
            datasource.open()
            inserted = datasource.restoreItems(items, replace)
        } finally {
            datasource.close()
        }
        return ImportResult(inserted, inserted - replaced, replaced)
    }

    fun importJson(
        context: Context,
        json: String,
        mode: ImportMode = ImportMode.KEEP_EXISTING
    ): ImportResult {
        return importItems(context, parseBackup(json), mode)
    }

    private fun loadIds(context: Context): Set<Int> {
        val datasource = NotificationDataSource(context)
        try {
            datasource.open()
            return datasource.getAllIds()
        } finally {
            datasource.close()
        }
    }

    private fun readId(obj: JSONObject): Int {
        val raw = obj.opt("id") as? Number
            ?: throw BackupException("Invalid reminder id")
        val value = raw.toDouble()
        if (value.isNaN() || value % 1.0 != 0.0 ||
            value < 1.0 || value > Int.MAX_VALUE.toDouble()
        ) {
            throw BackupException("Invalid reminder id")
        }
        return raw.toInt()
    }

    private fun readString(obj: JSONObject, key: String, default: String): String {
        if (!obj.has(key) || obj.isNull(key)) {
            return default
        }
        val value = obj.get(key)
        if (value !is String) {
            throw BackupException("Invalid $key in backup")
        }
        return value
    }

    private fun readLong(obj: JSONObject, key: String, default: Long, min: Long): Long {
        if (!obj.has(key) || obj.isNull(key)) {
            return default
        }
        val raw = obj.get(key)
        if (raw !is Number) {
            throw BackupException("Invalid $key in backup")
        }
        val value = raw.toDouble()
        if (value.isNaN() || value % 1.0 != 0.0 ||
            value < min.toDouble() || value > Long.MAX_VALUE.toDouble()
        ) {
            throw BackupException("Invalid $key in backup")
        }
        return raw.toLong()
    }

    private fun readBoolean(obj: JSONObject, key: String): Boolean {
        if (!obj.has(key) || obj.isNull(key)) {
            return false
        }
        val value = obj.get(key)
        if (value !is Boolean) {
            throw BackupException("Invalid $key in backup")
        }
        return value
    }

    private fun readIcon(obj: JSONObject): String {
        val icon = readString(obj, "icon", NotificationItem.CHECKMARK_GRAY)
        return if (icon in ICONS) icon else NotificationItem.CHECKMARK_GRAY
    }
}
