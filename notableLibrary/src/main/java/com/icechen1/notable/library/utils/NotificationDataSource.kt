package com.icechen1.notable.library.utils

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Build
import android.util.Log
import com.icechen1.notable.library.widget.NotableWidget
import com.icechen1.notable.library.widget.NotableWidgetProvider
import java.util.ArrayList
import java.util.Calendar

class NotificationDataSource(context: Context) {

    private val mContext: Context = context
    // Database fields
    private var database: SQLiteDatabase? = null
    private var dbHelper: SQLiteHelper = SQLiteHelper(context)
    private val allColumns = arrayOf(
        SQLiteHelper.COLUMN_ID,
        SQLiteHelper.COLUMN_TITLE,
        SQLiteHelper.COLUMN_LONGTEXT,
        SQLiteHelper.COLUMN_TIME,
        SQLiteHelper.COLUMN_ICON,
        SQLiteHelper.COLUMN_REMINDER_TIME,
        SQLiteHelper.COLUMN_DISMISSED,
        SQLiteHelper.COLUMN_PINNED
    )

    fun open() {
        database = dbHelper.writableDatabase
    }

    fun close() {
        database = null
        dbHelper.close()
    }

    fun createNotif(title: String?, longtext: String?, icon: String?, reminder_Time: Long): NotificationItem? {
        val values = ContentValues()

        values.put(SQLiteHelper.COLUMN_TITLE, title ?: "")
        values.put(SQLiteHelper.COLUMN_LONGTEXT, longtext ?: "")
        values.put(SQLiteHelper.COLUMN_TIME, Calendar.getInstance().timeInMillis)
        values.put(SQLiteHelper.COLUMN_ICON, icon ?: NotificationItem.CHECKMARK_GRAY)
        values.put(SQLiteHelper.COLUMN_REMINDER_TIME, reminder_Time)

        val insertId = database!!.insert(SQLiteHelper.TABLE_NOTIFS, null, values)
        if (insertId == -1L) {
            return null
        }
        notifyChanged()
        val cursor = database!!.query(
            SQLiteHelper.TABLE_NOTIFS,
            allColumns, SQLiteHelper.COLUMN_ID + " = " + insertId, null,
            null, null, null
        )
        try {
            if (!cursor.moveToFirst()) {
                return null
            }
            return cursorToItem(cursor)
        } finally {
            cursor.close()
        }
    }

    fun setDismissed(rowId: Long, dismissed: Boolean) {
        val args = ContentValues()
        args.put(SQLiteHelper.COLUMN_DISMISSED, if (dismissed) 1 else 0)
        database!!.update(SQLiteHelper.TABLE_NOTIFS, args, "_id=" + rowId, null)

        notifyChanged()
    }

    fun setPinned(rowId: Long, pinned: Boolean) {
        val args = ContentValues()
        args.put(SQLiteHelper.COLUMN_PINNED, if (pinned) 1 else 0)
        database!!.update(SQLiteHelper.TABLE_NOTIFS, args, "_id=" + rowId, null)

        notifyChanged()
    }

    private fun notifyChanged() {
        // broadcast db change (only inside this app)
        val intent = Intent()
        intent.action = NotableWidget.ACTION_DATABASE_CHANGED
        intent.setPackage(mContext.packageName)
        mContext.sendBroadcast(intent)

        // Android 14+ does not deliver implicit broadcasts to non-exported
        // receivers. Send the widget an explicit broadcast so it always refreshes.
        // On older versions the package broadcast above already reaches the widget,
        // so send the explicit one only when it is needed.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val widgetIntent = Intent(mContext, NotableWidgetProvider::class.java)
            widgetIntent.action = NotableWidget.ACTION_DATABASE_CHANGED
            mContext.sendBroadcast(widgetIntent)
        }
    }

    /**
     * Puts a deleted or dismissed item back in the database, keeping its id and data.
     */
    fun restoreItem(item: NotificationItem?): Boolean {
        if (item == null) {
            return false
        }
        val values = itemValues(item, includeId = true)
        val rowId = database!!.insertWithOnConflict(
            SQLiteHelper.TABLE_NOTIFS, null, values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
        notifyChanged()
        return rowId != -1L
    }

    /**
     * Inserts a list of reminders in one transaction. When [replace] is false,
     * reminders whose id already exists are inserted with a new id, so current
     * reminders are never overwritten. Throws on failure and rolls back all
     * inserts.
     */
    fun restoreItems(items: List<NotificationItem>, replace: Boolean): Int {
        if (items.isEmpty()) {
            return 0
        }
        val db = database!!
        var inserted = 0
        db.beginTransaction()
        try {
            if (replace) {
                for (item in items) {
                    val rowId = db.insertWithOnConflict(
                        SQLiteHelper.TABLE_NOTIFS, null,
                        itemValues(item, includeId = true),
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                    if (rowId == -1L) {
                        throw IllegalStateException("Could not import reminder")
                    }
                    inserted++
                }
            } else {
                val existingIds = idsIn(db)
                val fresh = items.filter { it.id !in existingIds }
                val colliding = items.filter { it.id in existingIds }
                // Insert explicit ids first. Then new auto ids are always above them.
                for (item in fresh) {
                    val rowId = db.insertOrThrow(
                        SQLiteHelper.TABLE_NOTIFS, null,
                        itemValues(item, includeId = true)
                    )
                    if (rowId == -1L) {
                        throw IllegalStateException("Could not import reminder")
                    }
                    inserted++
                }
                for (item in colliding) {
                    val rowId = db.insertOrThrow(
                        SQLiteHelper.TABLE_NOTIFS, null,
                        itemValues(item, includeId = false)
                    )
                    if (rowId == -1L) {
                        throw IllegalStateException("Could not import reminder")
                    }
                    inserted++
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        notifyChanged()
        return inserted
    }

    private fun itemValues(item: NotificationItem, includeId: Boolean): ContentValues {
        val values = ContentValues()
        if (includeId) {
            values.put(SQLiteHelper.COLUMN_ID, item.id)
        }
        values.put(SQLiteHelper.COLUMN_TITLE, item.title ?: "")
        values.put(SQLiteHelper.COLUMN_LONGTEXT, item.longText ?: "")
        values.put(SQLiteHelper.COLUMN_TIME, item.time)
        values.put(SQLiteHelper.COLUMN_ICON, item.icon ?: NotificationItem.CHECKMARK_GRAY)
        values.put(SQLiteHelper.COLUMN_REMINDER_TIME, item.reminderTime)
        values.put(SQLiteHelper.COLUMN_DISMISSED, if (item.dismissed) 1 else 0)
        values.put(SQLiteHelper.COLUMN_PINNED, if (item.pinned) 1 else 0)
        return values
    }

    private fun idsIn(db: SQLiteDatabase): Set<Int> {
        val ids = HashSet<Int>()
        val cursor = db.query(
            SQLiteHelper.TABLE_NOTIFS,
            arrayOf(SQLiteHelper.COLUMN_ID), null, null, null, null, null
        )
        try {
            while (cursor.moveToNext()) {
                ids.add(cursor.getInt(0))
            }
        } finally {
            cursor.close()
        }
        return ids
    }

    fun deleteDismissed(): Int {
        val deleted = database!!.delete(
            SQLiteHelper.TABLE_NOTIFS,
            SQLiteHelper.COLUMN_DISMISSED + " = 1", null
        )
        notifyChanged()
        return deleted
    }

    fun countDismissed(): Int {
        var cursor: Cursor? = null
        try {
            val query = database!!.rawQuery(
                "SELECT COUNT(*) FROM " + SQLiteHelper.TABLE_NOTIFS +
                    " WHERE " + SQLiteHelper.COLUMN_DISMISSED + " = 1", null
            )
            cursor = query
            if (query.moveToFirst()) {
                return query.getInt(0)
            }
            return 0
        } catch (e: Exception) {
            Log.e("NOTABLE", "Error counting dismissed notifications", e)
            return 0
        } finally {
            cursor?.close()
        }
    }

    fun deleteItem(id: Int) {
        database!!.delete(SQLiteHelper.TABLE_NOTIFS, SQLiteHelper.COLUMN_ID + " = " + id, null)
        notifyChanged()
    }

    fun getAllItems(): List<NotificationItem> {
        val items = ArrayList<NotificationItem>()

        var cursor: Cursor? = null
        try {
            val query = database!!.query(
                SQLiteHelper.TABLE_NOTIFS,
                allColumns, null, null, null, null,
                SQLiteHelper.COLUMN_PINNED + " DESC, " + SQLiteHelper.COLUMN_TIME + " DESC"
            )
            cursor = query

            if (query.moveToFirst()) {
                while (!query.isAfterLast) {
                    val item = cursorToItem(query)
                    if (item != null) {
                        items.add(item)
                    }
                    query.moveToNext()
                }
            }
        } finally {
            // Make sure to close the cursor
            cursor?.close()
        }
        return items
    }

    fun getItem(id: Long): NotificationItem? {
        var cursor: Cursor? = null
        try {
            val query = database!!.query(
                SQLiteHelper.TABLE_NOTIFS,
                allColumns, SQLiteHelper.COLUMN_ID + " = " + id, null,
                null, null, null
            )
            cursor = query
            if (!query.moveToFirst()) {
                return null
            }
            return cursorToItem(query)
        } finally {
            cursor?.close()
        }
    }

    /**
     * Returns the ids of all reminders, active and dismissed.
     */
    fun getAllIds(): Set<Int> {
        return idsIn(database!!)
    }

    fun queryItems(filter: String?, groupByColor: Boolean): List<NotificationItem> {
        var selection: String? = null
        var selectionArgs: Array<String>? = null
        if (!filter.isNullOrEmpty()) {
            val like = "%$filter%"
            selection = "(" + SQLiteHelper.COLUMN_TITLE + " LIKE ? OR " +
                SQLiteHelper.COLUMN_LONGTEXT + " LIKE ?)"
            selectionArgs = arrayOf(like, like)
        }
        val orderBy: String
        if (groupByColor) {
            orderBy = SQLiteHelper.COLUMN_PINNED + " DESC, CASE " + SQLiteHelper.COLUMN_ICON +
                " WHEN '" + NotificationItem.CHECKMARK_GRAY + "' THEN 0" +
                " WHEN '" + NotificationItem.CHECKMARK_GREEN + "' THEN 1" +
                " WHEN '" + NotificationItem.CHECKMARK_ORANGE + "' THEN 2" +
                " WHEN '" + NotificationItem.CHECKMARK_RED + "' THEN 3 ELSE 4 END, " +
                SQLiteHelper.COLUMN_TIME + " DESC"
        } else {
            orderBy = SQLiteHelper.COLUMN_PINNED + " DESC, " + SQLiteHelper.COLUMN_TIME + " DESC"
        }
        val items = ArrayList<NotificationItem>()
        val cursor = database!!.query(
            SQLiteHelper.TABLE_NOTIFS,
            allColumns, selection, selectionArgs,
            null, null, orderBy
        )
        try {
            if (cursor.moveToFirst()) {
                while (!cursor.isAfterLast) {
                    val item = cursorToItem(cursor)
                    if (item != null) {
                        items.add(item)
                    }
                    cursor.moveToNext()
                }
            }
        } finally {
            cursor.close()
        }
        return items
    }

    private fun cursorToItem(cursor: Cursor): NotificationItem? {
        if (cursor.isAfterLast || cursor.columnCount < 8) {
            return null
        }
        val item = NotificationItem()
        try {
            item.id = cursor.getInt(0)
            item.title = cursor.getString(1)
            item.longText = cursor.getString(2)
            item.time = cursor.getLong(3)
            item.icon = cursor.getString(4)
            item.reminderTime = cursor.getLong(5)
            item.dismissed = cursor.getInt(6) == 1
            item.pinned = cursor.getInt(7) == 1
        } catch (e: Exception) {
            Log.e("NOTABLE", "Error with database cursor!")
            return null
        }

        return item
    }

    fun dismissItem(id: Int) {
        setDismissed(id.toLong(), true)
    }

    private class SQLiteHelper(context: Context) :
        SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

        companion object {
            const val TABLE_NOTIFS = "NOTIF"
            const val COLUMN_ID = "_id"
            const val COLUMN_TITLE = "title"
            const val COLUMN_LONGTEXT = "longtext"
            const val COLUMN_ICON = "icon"
            const val COLUMN_TIME = "time"
            const val COLUMN_REMINDER_TIME = "reminder"
            const val COLUMN_DISMISSED = "dismissed"
            const val COLUMN_PINNED = "pinned"

            private const val DATABASE_NAME = "notifs.db"
            private const val DATABASE_VERSION = 8

            // Database creation sql statement
            private const val DATABASE_CREATE = "create table " +
                TABLE_NOTIFS + "(" + COLUMN_ID +
                " integer primary key autoincrement, " +
                COLUMN_TITLE + " text not null," +
                COLUMN_LONGTEXT + " text not null," +
                COLUMN_TIME + " long not null," +
                COLUMN_ICON + " text not null," +
                COLUMN_REMINDER_TIME + " LONG DEFAULT 0," +
                COLUMN_DISMISSED + " INTEGER DEFAULT 0," +
                COLUMN_PINNED + " INTEGER DEFAULT 0" +
                ");"
        }

        override fun onCreate(database: SQLiteDatabase) {
            database.execSQL(DATABASE_CREATE)
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            Log.i(SQLiteHelper::class.java.name, "Upgrading database from version " +
                oldVersion + " to " + newVersion)
            // Add each missing column independently, so a very old database gets all of them
            if (oldVersion < 6 && !hasColumn(db, TABLE_NOTIFS, COLUMN_REMINDER_TIME)) {
                db.execSQL("ALTER TABLE $TABLE_NOTIFS ADD COLUMN $COLUMN_REMINDER_TIME LONG DEFAULT 0")
            }
            if (oldVersion < 7 && !hasColumn(db, TABLE_NOTIFS, COLUMN_DISMISSED)) {
                db.execSQL("ALTER TABLE $TABLE_NOTIFS ADD COLUMN $COLUMN_DISMISSED INTEGER DEFAULT 0")
            }
            if (oldVersion < 8 && !hasColumn(db, TABLE_NOTIFS, COLUMN_PINNED)) {
                db.execSQL("ALTER TABLE $TABLE_NOTIFS ADD COLUMN $COLUMN_PINNED INTEGER DEFAULT 0")
            }
        }

        private fun hasColumn(db: SQLiteDatabase, table: String, column: String): Boolean {
            var cursor: Cursor? = null
            try {
                val query = db.rawQuery("PRAGMA table_info($table)", null)
                cursor = query
                val nameIndex = query.getColumnIndex("name")
                while (query.moveToNext()) {
                    if (nameIndex != -1 && column == query.getString(nameIndex)) {
                        return true
                    }
                }
                return false
            } finally {
                cursor?.close()
            }
        }
    }
}
