package com.icechen1.notable.library.utils

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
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
        var cursor: Cursor? = null
        try {
            cursor = database!!.query(
                SQLiteHelper.TABLE_NOTIFS,
                allColumns, SQLiteHelper.COLUMN_ID + " = " + insertId, null,
                null, null, null
            )
            if (cursor == null || !cursor.moveToFirst()) {
                return null
            }
            return cursorToItem(cursor)
        } finally {
            cursor?.close()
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
        intent.action = "com.icechen1.notable.DATABASE_CHANGED"
        intent.setPackage(mContext.packageName)
        mContext.sendBroadcast(intent)
    }

    /**
     * Puts a deleted or dismissed item back in the database, keeping its id and data.
     */
    fun restoreItem(item: NotificationItem?): Boolean {
        if (item == null) {
            return false
        }
        val values = ContentValues()
        values.put(SQLiteHelper.COLUMN_ID, item.getID())
        values.put(SQLiteHelper.COLUMN_TITLE, item.getTitle() ?: "")
        values.put(SQLiteHelper.COLUMN_LONGTEXT, item.getLongText() ?: "")
        values.put(SQLiteHelper.COLUMN_TIME, item.getTime())
        values.put(SQLiteHelper.COLUMN_ICON, item.getIcon() ?: NotificationItem.CHECKMARK_GRAY)
        values.put(SQLiteHelper.COLUMN_REMINDER_TIME, item.getReminderTime())
        values.put(SQLiteHelper.COLUMN_DISMISSED, if (item.getDismissed()) 1 else 0)
        values.put(SQLiteHelper.COLUMN_PINNED, if (item.getPinned()) 1 else 0)
        val rowId = database!!.insertWithOnConflict(
            SQLiteHelper.TABLE_NOTIFS, null, values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
        notifyChanged()
        return rowId != -1L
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
            cursor = database!!.rawQuery(
                "SELECT COUNT(*) FROM " + SQLiteHelper.TABLE_NOTIFS +
                    " WHERE " + SQLiteHelper.COLUMN_DISMISSED + " = 1", null
            )
            if (cursor != null && cursor.moveToFirst()) {
                return cursor.getInt(0)
            }
            return 0
        } catch (e: Exception) {
            Log.e("NOTABLE", "Error counting dismissed notifications", e)
            return 0
        } finally {
            cursor?.close()
        }
    }

    fun deleteItem(notif: NotificationItem) {
        val id = notif.getID()
        println("Notification deleted with id: $id")
        database!!.delete(SQLiteHelper.TABLE_NOTIFS, SQLiteHelper.COLUMN_ID + " = " + id, null)
    }

    fun deleteItem(id: Int) {
        println("Notification deleted with id: $id")
        database!!.delete(SQLiteHelper.TABLE_NOTIFS, SQLiteHelper.COLUMN_ID + " = " + id, null)
    }

    fun getAllItems(): List<NotificationItem> {
        val comments = ArrayList<NotificationItem>()

        var cursor: Cursor? = null
        try {
            cursor = database!!.query(
                SQLiteHelper.TABLE_NOTIFS,
                allColumns, null, null, null, null,
                SQLiteHelper.COLUMN_PINNED + " DESC, " + SQLiteHelper.COLUMN_TIME + " DESC"
            )

            if (cursor != null && cursor.moveToFirst()) {
                while (!cursor.isAfterLast) {
                    val comment = cursorToItem(cursor)
                    if (comment != null) {
                        comments.add(comment)
                    }
                    cursor.moveToNext()
                }
            }
        } finally {
            // Make sure to close the cursor
            cursor?.close()
        }
        return comments
    }

    fun getItem(id: Long): NotificationItem? {
        var cursor: Cursor? = null
        try {
            cursor = database!!.query(
                SQLiteHelper.TABLE_NOTIFS,
                allColumns, SQLiteHelper.COLUMN_ID + " = " + id, null,
                null, null, null
            )
            if (cursor == null || !cursor.moveToFirst()) {
                return null
            }
            return cursorToItem(cursor)
        } finally {
            cursor?.close()
        }
    }

    fun query(filter: String?): Cursor {
        return query(filter, false)
    }

    fun query(filter: String?, groupByColor: Boolean): Cursor {
        var selection: String? = null
        var selectionArgs: Array<String>? = null
        if (filter != null && filter.isNotEmpty()) {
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
        return database!!.query(
            SQLiteHelper.TABLE_NOTIFS,
            allColumns, selection, selectionArgs,
            null, null, orderBy
        )
    }

    private fun cursorToItem(cursor: Cursor?): NotificationItem? {
        if (cursor == null || cursor.isAfterLast || cursor.columnCount < 8) {
            return null
        }
        val item = NotificationItem()
        try {
            item.setID(cursor.getInt(0))
            item.setTitle(cursor.getString(1))
            item.setLongText(cursor.getString(2))
            item.setTime(cursor.getLong(3))
            item.setIcon(cursor.getString(4))
            item.setReminderTime(cursor.getLong(5))
            item.setDismissed(cursor.getInt(6) == 1)
            item.setPinned(cursor.getInt(7) == 1)
        } catch (e: Exception) {
            Log.e("NOTABLE", "Error with database cursor!")
            return null
        }

        return item
    }

    fun dismissItem(id: Int) {
        setDismissed(id.toLong(), true)
    }

    internal class SQLiteHelper(context: Context) :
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
                cursor = db.rawQuery("PRAGMA table_info($table)", null)
                if (cursor != null) {
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex != -1 && column == cursor.getString(nameIndex)) {
                            return true
                        }
                    }
                }
                return false
            } finally {
                cursor?.close()
            }
        }
    }
}
