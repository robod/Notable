package com.icechen1.notable.library;

import android.content.Intent;
import com.google.android.apps.dashclock.api.DashClockExtension;
import com.google.android.apps.dashclock.api.ExtensionData;
import com.icechen1.notable.library.utils.NotificationDataSource;
import com.icechen1.notable.library.utils.NotificationItem;

import java.util.List;

public class DeskClockExtension extends DashClockExtension{

	private static final String TAG = "NotableExtension";

	public static final String PREF_NAME = "pref_name";

	@Override
	protected void onInitialize(boolean b){
		setUpdateWhenScreenOn(true);
	}
	@Override
	protected void onUpdateData(int reason) {
		setUpdateWhenScreenOn(true);
		NotificationDataSource datasource = new NotificationDataSource(this);
		datasource.open();
		List<NotificationItem> notif = datasource.getAllItems();
		datasource.close();
		StringBuilder sb = new StringBuilder();
		int count = 0;
		for (NotificationItem i : notif) {
			if (i == null || i.getDismissed()) {
				continue; // do not show dismissed reminders
			}
			if (count > 0) {
				sb.append("\n");
			}
			sb.append(i.getTitle() == null ? "" : i.getTitle());
			count++;
		}

		boolean visibility = count > 0;
		String countText = getResources().getQuantityString(R.plurals.notification_count, count, count);

		// Publish the extension data update.

		publishUpdate(new ExtensionData()
				.visible(visibility)
				.icon(R.drawable.ic_checkmark_gray)
				.status(String.valueOf(count))
				.expandedTitle(countText)
				.expandedBody(sb.toString())
				.clickIntent(new Intent(this, com.icechen1.notable.library.MainActivity_.class)));
	}

}
