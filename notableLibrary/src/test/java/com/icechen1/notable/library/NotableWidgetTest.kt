package com.icechen1.notable.library

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.icechen1.notable.library.utils.NotificationDataSource
import com.icechen1.notable.library.utils.NotificationItem
import com.icechen1.notable.library.widget.NotableWidget
import com.icechen1.notable.library.widget.NotableWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotableWidgetTest {

    private fun item(
        id: Int,
        title: String,
        time: Long = 0L,
        pinned: Boolean = false,
        dismissed: Boolean = false
    ): NotificationItem {
        val item = NotificationItem()
        item.id = id
        item.title = title
        item.longText = ""
        item.time = time
        item.icon = NotificationItem.CHECKMARK_GRAY
        item.pinned = pinned
        item.dismissed = dismissed
        return item
    }

    @Test
    fun activeItemsFiltersDismissedAndSortsPinnedFirstNewestFirst() {
        val items = listOf(
            item(1, "Old", time = 100L),
            item(2, "Done", time = 500L, dismissed = true),
            item(3, "New", time = 300L),
            item(4, "Pinned", time = 50L, pinned = true)
        )
        val active = NotableWidget.activeItems(items)
        assertEquals(listOf(4, 3, 1), active.map { it.id })
    }

    @Test
    fun dismissingSendsExplicitBroadcastToWidget() {
        val app: Application = ApplicationProvider.getApplicationContext()
        val db = NotificationDataSource(app)
        val item: NotificationItem
        try {
            db.open()
            item = db.createNotif("Note", "", NotificationItem.CHECKMARK_GRAY, 0L)!!
            db.setDismissed(item.id.toLong(), true)
        } finally {
            db.close()
        }

        val explicit = shadowOf(app).broadcastIntents.filter {
            it.component?.className == NotableWidgetProvider::class.java.name &&
                it.action == NotableWidget.ACTION_DATABASE_CHANGED
        }
        assertTrue("Widget must get an explicit database change broadcast", explicit.isNotEmpty())
    }

    @Test
    fun maxRowsFollowsWidgetHeight() {
        assertEquals(0, NotableWidget.maxRowsForHeight(80))
        assertEquals(1, NotableWidget.maxRowsForHeight(140))
        assertEquals(3, NotableWidget.maxRowsForHeight(180))
        assertEquals(NotableWidget.MAX_ROWS, NotableWidget.maxRowsForHeight(400))
    }

    @Test
    fun buildViewsWorksWithEmptyAndLongLists() {
        val context: Context = ApplicationProvider.getApplicationContext()
        assertNotNull(NotableWidget.buildViews(context, emptyList()))

        val many = (1..8).map { item(it, "Note $it", time = it.toLong()) }
        assertNotNull(NotableWidget.buildViews(context, many))
    }
}
