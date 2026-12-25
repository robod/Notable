package com.icechen1.notable.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.icechen1.notable.library.utils.NotificationDataSource
import com.icechen1.notable.library.utils.NotificationItem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificationDataSourceTest {

    private lateinit var context: Context
    private lateinit var db: NotificationDataSource

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase("notifs.db")
        db = NotificationDataSource(context)
        db.open()
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase("notifs.db")
    }

    @Test
    fun createAndReadItem() {
        val created = db.createNotif("Title", "Long text", NotificationItem.CHECKMARK_GREEN, 0L)
        assertNotNull(created)
        val item = db.getItem(created!!.id.toLong())
        assertNotNull(item)
        assertEquals("Title", item!!.title)
        assertEquals("Long text", item.longText)
        assertEquals(NotificationItem.CHECKMARK_GREEN, item.icon)
        assertFalse(item.dismissed)
        assertFalse(item.pinned)
        assertTrue(item.time > 0)
    }

    @Test
    fun dismissAndPinArePersisted() {
        val item = db.createNotif("A", "", NotificationItem.CHECKMARK_GRAY, 0L)!!
        db.setDismissed(item.id.toLong(), true)
        db.setPinned(item.id.toLong(), true)
        val stored = db.getItem(item.id.toLong())!!
        assertTrue(stored.dismissed)
        assertTrue(stored.pinned)
        assertEquals(1, db.countDismissed())

        stored.dismissed = false
        stored.pinned = false
        db.restoreItem(stored)
        val restored = db.getItem(item.id.toLong())!!
        assertFalse(restored.dismissed)
        assertFalse(restored.pinned)
        assertEquals(0, db.countDismissed())
    }

    @Test
    fun queryFiltersByTitleAndLongText() {
        db.createNotif("Buy milk", "", NotificationItem.CHECKMARK_GRAY, 0L)
        db.createNotif("Call mom", "Remember the milk", NotificationItem.CHECKMARK_RED, 0L)
        db.createNotif("Other", "Nothing here", NotificationItem.CHECKMARK_GREEN, 0L)

        val byTitle = db.queryItems("Buy", false)
        assertEquals(1, byTitle.size)
        assertEquals("Buy milk", byTitle[0].title)

        val byLongText = db.queryItems("milk", false)
        assertEquals(2, byLongText.size)

        val all = db.queryItems("", false)
        assertEquals(3, all.size)
    }

    @Test
    fun queryGroupsByColorWithPinnedFirst() {
        val gray = db.createNotif("gray", "", NotificationItem.CHECKMARK_GRAY, 0L)!!
        val red = db.createNotif("red", "", NotificationItem.CHECKMARK_RED, 0L)!!
        val green = db.createNotif("green", "", NotificationItem.CHECKMARK_GREEN, 0L)!!
        val orange = db.createNotif("orange", "", NotificationItem.CHECKMARK_ORANGE, 0L)!!

        val grouped = db.queryItems("", true)
        assertEquals(
            listOf(gray.id, green.id, orange.id, red.id),
            grouped.map { it.id }
        )

        db.setPinned(red.id.toLong(), true)
        val pinnedFirst = db.queryItems("", true)
        assertEquals(red.id, pinnedFirst.first().id)
    }

    @Test
    fun restoreDeleteAndClearHistory() {
        val dismissed = db.createNotif("Done", "text", NotificationItem.CHECKMARK_GRAY, 0L)!!
        db.setDismissed(dismissed.id.toLong(), true)
        val deletedCount = db.deleteDismissed()
        assertEquals(1, deletedCount)
        assertNull(db.getItem(dismissed.id.toLong()))

        assertTrue(db.restoreItem(dismissed))
        assertNotNull(db.getItem(dismissed.id.toLong()))

        db.deleteItem(dismissed.id)
        assertNull(db.getItem(dismissed.id.toLong()))
    }
}
