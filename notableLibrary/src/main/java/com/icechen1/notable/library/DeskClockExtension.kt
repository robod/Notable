package com.icechen1.notable.library

import android.content.Intent
import com.google.android.apps.dashclock.api.DashClockExtension
import com.google.android.apps.dashclock.api.ExtensionData
import com.icechen1.notable.library.utils.NotificationDataSource
import com.icechen1.notable.library.utils.NotificationItem

class DeskClockExtension : DashClockExtension() {

    companion object {
        private const val TAG = "NotableExtension"

        const val PREF_NAME = "pref_name"
    }

    override fun onInitialize(b: Boolean) {
        setUpdateWhenScreenOn(true)
    }

    override fun onUpdateData(reason: Int) {
        setUpdateWhenScreenOn(true)
        val datasource = NotificationDataSource(this)
        datasource.open()
        val notif: List<NotificationItem> = datasource.getAllItems()
        datasource.close()
        val sb = StringBuilder()
        var count = 0
        for (i in notif) {
            if (i == null || i.getDismissed()) {
                continue // do not show dismissed reminders
            }
            if (count > 0) {
                sb.append("\n")
            }
            sb.append(i.getTitle() ?: "")
            count++
        }

        val visibility = count > 0
        val countText = resources.getQuantityString(R.plurals.notification_count, count, count)

        // Publish the extension data update.
        publishUpdate(
            ExtensionData()
                .visible(visibility)
                .icon(R.drawable.ic_checkmark_gray)
                .status(count.toString())
                .expandedTitle(countText)
                .expandedBody(sb.toString())
                .clickIntent(Intent(this, MainActivity::class.java))
        )
    }
}
