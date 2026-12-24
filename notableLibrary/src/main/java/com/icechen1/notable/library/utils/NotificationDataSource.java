package com.icechen1.notable.library.utils;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.SQLException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class NotificationDataSource {

    private final Context mContext;
    // Database fields
	private SQLiteDatabase database;
	private SQLiteHelper dbHelper;
	private String[] allColumns = {
			SQLiteHelper.COLUMN_ID,
			SQLiteHelper.COLUMN_TITLE,
			SQLiteHelper.COLUMN_LONGTEXT,
			SQLiteHelper.COLUMN_TIME ,
			SQLiteHelper.COLUMN_ICON,
			SQLiteHelper.COLUMN_REMINDER_TIME,
			SQLiteHelper.COLUMN_DISMISSED,
			SQLiteHelper.COLUMN_PINNED};

	public NotificationDataSource(Context context) {
        mContext = context;
		dbHelper = new SQLiteHelper(context);
	}

	public void open() throws SQLException {
		database = dbHelper.getWritableDatabase();
	}

	public void close() {
		database = null;
		dbHelper.close();
	}

	public NotificationItem createNotif(String title, String longtext, String icon,long reminder_Time) {
		ContentValues values = new ContentValues();

		//System.out.println("Building icon: " + icon);

		values.put(SQLiteHelper.COLUMN_TITLE, title == null ? "" : title);
		values.put(SQLiteHelper.COLUMN_LONGTEXT, longtext == null ? "" : longtext);
		values.put(SQLiteHelper.COLUMN_TIME, Calendar.getInstance().getTimeInMillis());
		values.put(SQLiteHelper.COLUMN_ICON, icon == null ? NotificationItem.CHECKMARK_GRAY : icon);
		values.put(SQLiteHelper.COLUMN_REMINDER_TIME, reminder_Time);

		long insertId = database.insert(SQLiteHelper.TABLE_NOTIFS, null,
				values);
		if (insertId == -1) {
			return null;
		}
		Cursor cursor = null;
		try {
			cursor = database.query(SQLiteHelper.TABLE_NOTIFS,
					allColumns, SQLiteHelper.COLUMN_ID + " = " + insertId, null,
					null, null, null);
			if (cursor == null || !cursor.moveToFirst()) {
				return null;
			}
			return cursorToItem(cursor);
		} finally {
			if (cursor != null) {
				cursor.close();
			}
		}
	}

	public void setDismissed(long rowId, boolean dismissed) {
		ContentValues args = new ContentValues();
		args.put(SQLiteHelper.COLUMN_DISMISSED, dismissed ? 1 : 0);
		database.update(SQLiteHelper.TABLE_NOTIFS, args, "_id=" + rowId, null);

        notifyChanged();
	}

	public void setPinned(long rowId, boolean pinned) {
		ContentValues args = new ContentValues();
		args.put(SQLiteHelper.COLUMN_PINNED, pinned ? 1 : 0);
		database.update(SQLiteHelper.TABLE_NOTIFS, args, "_id=" + rowId, null);

		notifyChanged();
	}

	private void notifyChanged() {
		// broadcast db change (only inside this app)
		Intent intent = new Intent();
		intent.setAction("com.icechen1.notable.DATABASE_CHANGED");
		intent.setPackage(mContext.getPackageName());
		mContext.sendBroadcast(intent);
	}

	/**
	 * Puts a deleted or dismissed item back in the database, keeping its id and data.
	 */
	public boolean restoreItem(NotificationItem item) {
		if (item == null) {
			return false;
		}
		ContentValues values = new ContentValues();
		values.put(SQLiteHelper.COLUMN_ID, item.getID());
		values.put(SQLiteHelper.COLUMN_TITLE, item.getTitle() == null ? "" : item.getTitle());
		values.put(SQLiteHelper.COLUMN_LONGTEXT, item.getLongText() == null ? "" : item.getLongText());
		values.put(SQLiteHelper.COLUMN_TIME, item.getTime());
		values.put(SQLiteHelper.COLUMN_ICON, item.getIcon() == null ? NotificationItem.CHECKMARK_GRAY : item.getIcon());
		values.put(SQLiteHelper.COLUMN_REMINDER_TIME, item.getReminderTime());
		values.put(SQLiteHelper.COLUMN_DISMISSED, item.getDismissed() ? 1 : 0);
		values.put(SQLiteHelper.COLUMN_PINNED, item.getPinned() ? 1 : 0);
		long rowId = database.insertWithOnConflict(SQLiteHelper.TABLE_NOTIFS, null, values,
				SQLiteDatabase.CONFLICT_REPLACE);
		notifyChanged();
		return rowId != -1;
	}

	public int deleteDismissed() {
		int deleted = database.delete(SQLiteHelper.TABLE_NOTIFS,
				SQLiteHelper.COLUMN_DISMISSED + " = 1", null);
		notifyChanged();
		return deleted;
	}

	public int countDismissed() {
		Cursor cursor = null;
		try {
			cursor = database.rawQuery("SELECT COUNT(*) FROM " + SQLiteHelper.TABLE_NOTIFS
					+ " WHERE " + SQLiteHelper.COLUMN_DISMISSED + " = 1", null);
			if (cursor != null && cursor.moveToFirst()) {
				return cursor.getInt(0);
			}
			return 0;
		} catch (Exception e) {
			Log.e("NOTABLE", "Error counting dismissed notifications", e);
			return 0;
		} finally {
			if (cursor != null) {
				cursor.close();
			}
		}
	}

	public void deleteItem(NotificationItem notif) {
		long id = notif.getID();
		System.out.println("Notification deleted with id: " + id);
		database.delete(SQLiteHelper.TABLE_NOTIFS, SQLiteHelper.COLUMN_ID
				+ " = " + id, null);
	}


	public void deleteItem(int id) {
		System.out.println("Notification deleted with id: " + id);
		database.delete(SQLiteHelper.TABLE_NOTIFS, SQLiteHelper.COLUMN_ID
				+ " = " + id, null);
	}


	public List<NotificationItem> getAllItems() {
		List<NotificationItem> comments = new ArrayList<NotificationItem>();

		Cursor cursor = null;
		try {
			cursor = database.query(SQLiteHelper.TABLE_NOTIFS,
					allColumns, null, null, null, null,
					SQLiteHelper.COLUMN_PINNED + " DESC, " + SQLiteHelper.COLUMN_TIME + " DESC");

			if (cursor != null && cursor.moveToFirst()) {
				while (!cursor.isAfterLast()) {
					NotificationItem comment = cursorToItem(cursor);
					if (comment != null) {
						comments.add(comment);
					}
					cursor.moveToNext();
				}
			}
		} finally {
			// Make sure to close the cursor
			if (cursor != null) {
				cursor.close();
			}
		}
		return comments;
	}


	public NotificationItem getItem(long id) {
		//   long id = notif.getID();
		Cursor cursor = null;
		try {
			cursor = database.query(SQLiteHelper.TABLE_NOTIFS,
					allColumns, SQLiteHelper.COLUMN_ID + " = " + id, null,
					null, null, null);
			if (cursor == null || !cursor.moveToFirst()) {
				return null;
			}
			return cursorToItem(cursor);
		} finally {
			if (cursor != null) {
				cursor.close();
			}
		}
	}

	public Cursor query(String filter){
		return query(filter, false);
	}

	public Cursor query(String filter, boolean groupByColor){
		String selection = null;
		String[] selectionArgs = null;
		if (filter != null && filter.length() > 0) {
			String like = "%" + filter + "%";
			selection = "(" + SQLiteHelper.COLUMN_TITLE + " LIKE ? OR "
					+ SQLiteHelper.COLUMN_LONGTEXT + " LIKE ?)";
			selectionArgs = new String[]{like, like};
		}
		String orderBy;
		if (groupByColor) {
			orderBy = SQLiteHelper.COLUMN_PINNED + " DESC, CASE " + SQLiteHelper.COLUMN_ICON
					+ " WHEN '" + NotificationItem.CHECKMARK_GRAY + "' THEN 0"
					+ " WHEN '" + NotificationItem.CHECKMARK_GREEN + "' THEN 1"
					+ " WHEN '" + NotificationItem.CHECKMARK_ORANGE + "' THEN 2"
					+ " WHEN '" + NotificationItem.CHECKMARK_RED + "' THEN 3 ELSE 4 END, "
					+ SQLiteHelper.COLUMN_TIME + " DESC";
		} else {
			orderBy = SQLiteHelper.COLUMN_PINNED + " DESC, " + SQLiteHelper.COLUMN_TIME + " DESC";
		}
		return database.query(SQLiteHelper.TABLE_NOTIFS,
				allColumns, selection, selectionArgs,
				null, null, orderBy);
	}

	private NotificationItem cursorToItem(Cursor cursor) {
		if (cursor == null || cursor.isAfterLast() || cursor.getColumnCount() < 8) {
			return null;
		}
		NotificationItem item = new NotificationItem();
		try{
			item.setID(cursor.getInt(0));
			item.setTitle(cursor.getString(1));
			item.setLongText(cursor.getString(2));
			item.setTime(cursor.getLong(3));
			item.setIcon(cursor.getString(4));
			item.setReminderTime(cursor.getLong(5));
			item.setDismissed(cursor.getInt(6) == 1);
			item.setPinned(cursor.getInt(7) == 1);
		}catch(Exception e){
			Log.e("NOTABLE","Error with database cursor!");
			return null;
		}

		return item;
	}

	public void dismissItem(int id) {
		setDismissed(id, true);
	}

	class SQLiteHelper extends SQLiteOpenHelper {

		public static final String TABLE_NOTIFS = "NOTIF";
		public static final String COLUMN_ID = "_id";
		public static final String COLUMN_TITLE = "title";
		public static final String COLUMN_LONGTEXT = "longtext";
		public static final String COLUMN_ICON = "icon";
		public static final String COLUMN_TIME = "time";
		public static final String COLUMN_REMINDER_TIME = "reminder";
		public static final String COLUMN_DISMISSED = "dismissed";
		public static final String COLUMN_PINNED = "pinned";

		private static final String DATABASE_NAME = "notifs.db";
		private static final int DATABASE_VERSION = 8;

		// Database creation sql statement
		private static final String DATABASE_CREATE = "create table "
				+ TABLE_NOTIFS + "(" + COLUMN_ID
				+ " integer primary key autoincrement, "
				+ COLUMN_TITLE + " text not null,"
				+ COLUMN_LONGTEXT + " text not null,"
				+ COLUMN_TIME + " long not null,"
				+ COLUMN_ICON + " text not null,"
				+ COLUMN_REMINDER_TIME+" LONG DEFAULT 0,"
				+ COLUMN_DISMISSED+" INTEGER DEFAULT 0,"
				+ COLUMN_PINNED+" INTEGER DEFAULT 0"
				+ ");";

		public SQLiteHelper(Context context) {
			super(context, DATABASE_NAME, null, DATABASE_VERSION);
		}

		@Override
		public void onCreate(SQLiteDatabase database) {
			database.execSQL(DATABASE_CREATE);
		}

		@Override
		public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
			Log.i(SQLiteHelper.class.getName(), "Upgrading database from version " +
					oldVersion + " to " + newVersion);
				// Add each missing column independently, so a very old database gets all of them
			if (oldVersion < 6 && !hasColumn(db, TABLE_NOTIFS, COLUMN_REMINDER_TIME)) {
				db.execSQL("ALTER TABLE "+ TABLE_NOTIFS +" ADD COLUMN "+COLUMN_REMINDER_TIME+" LONG DEFAULT 0");
			}
			if (oldVersion < 7 && !hasColumn(db, TABLE_NOTIFS, COLUMN_DISMISSED)) {
				db.execSQL("ALTER TABLE "+ TABLE_NOTIFS +" ADD COLUMN "+COLUMN_DISMISSED+" INTEGER DEFAULT 0");
			}
			if (oldVersion < 8 && !hasColumn(db, TABLE_NOTIFS, COLUMN_PINNED)) {
				db.execSQL("ALTER TABLE "+ TABLE_NOTIFS +" ADD COLUMN "+COLUMN_PINNED+" INTEGER DEFAULT 0");
			}
              /*
			if (oldVersion < 4) {
				Log.w(SQLiteHelper.class.getName(), "Recreating database");
				db.execSQL("DROP TABLE IF EXISTS " + TABLE_NOTIFS);
				onCreate(db);
			} else {
				if (oldVersion < 5)
					db.execSQL("UPDATE " + TABLE_NOTIFS + " SET " + COLUMN_LONGTEXT +
							" = '' WHERE " + COLUMN_LONGTEXT + " = 'Notable'");
			} */
		}

		private boolean hasColumn(SQLiteDatabase db, String table, String column) {
			Cursor cursor = null;
			try {
				cursor = db.rawQuery("PRAGMA table_info(" + table + ")", null);
				if (cursor != null) {
					int nameIndex = cursor.getColumnIndex("name");
					while (cursor.moveToNext()) {
						if (nameIndex != -1 && column.equals(cursor.getString(nameIndex))) {
							return true;
						}
					}
				}
				return false;
			} finally {
				if (cursor != null) {
					cursor.close();
				}
			}
		}

	}
}
