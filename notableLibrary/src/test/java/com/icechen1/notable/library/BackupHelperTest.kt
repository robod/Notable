package com.icechen1.notable.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.icechen1.notable.library.utils.BackupHelper
import com.icechen1.notable.library.utils.NotificationDataSource
import com.icechen1.notable.library.utils.NotificationItem
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupHelperTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase("notifs.db")
    }

    @After
    fun tearDown() {
        context.deleteDatabase("notifs.db")
    }

    @Test
    fun exportContainsAllFields() {
        val db = NotificationDataSource(context)
        try {
            db.open()
            val item = db.createNotif("Title", "Long text", NotificationItem.CHECKMARK_ORANGE, 12345L)!!
            db.setPinned(item.id.toLong(), true)
            db.setDismissed(item.id.toLong(), true)
        } finally {
            db.close()
        }

        val root = JSONObject(BackupHelper.exportJson(context))
        assertEquals(1, root.getInt("version"))
        val items = root.getJSONArray("items")
        assertEquals(1, items.length())
        val obj = items.getJSONObject(0)
        assertEquals("Title", obj.getString("title"))
        assertEquals("Long text", obj.getString("longtext"))
        assertEquals(NotificationItem.CHECKMARK_ORANGE, obj.getString("icon"))
        assertEquals(12345L, obj.getLong("reminder"))
        assertTrue(obj.getBoolean("dismissed"))
        assertTrue(obj.getBoolean("pinned"))
    }

    @Test
    fun importIntoEmptyDatabaseCreatesItems() {
        context.deleteDatabase("notifs.db")
        val json = """
            {"version":1,"items":[
              {"id":7,"title":"Imported","longtext":"Body","time":1000,"icon":"checkmark_red",
               "reminder":2000,"dismissed":false,"pinned":true}
            ]}
        """.trimIndent()
        val imported = BackupHelper.importJson(context, json)
        assertEquals(1, imported)

        val db = NotificationDataSource(context)
        val item: NotificationItem?
        try {
            db.open()
            item = db.getItem(7L)
        } finally {
            db.close()
        }
        assertNotNull(item)
        assertEquals("Imported", item!!.title)
        assertEquals("Body", item.longText)
        assertEquals(NotificationItem.CHECKMARK_RED, item.icon)
        assertEquals(2000L, item.reminderTime)
        assertTrue(item.pinned)
        assertFalse(item.dismissed)
    }

    @Test
    fun invalidBackupThrows() {
        var failed = false
        try {
            BackupHelper.importJson(context, "not json")
        } catch (e: Exception) {
            failed = true
        }
        assertTrue(failed)
    }
}
