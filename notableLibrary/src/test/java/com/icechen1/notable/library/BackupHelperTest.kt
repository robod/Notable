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
import org.junit.Assert.assertNotEquals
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

    private fun countItems(): Int {
        val db = NotificationDataSource(context)
        return try {
            db.open()
            db.getAllItems().size
        } finally {
            db.close()
        }
    }

    private fun seedItem(id: Int, title: String, reminder: Long = 0L) {
        val item = NotificationItem()
        item.id = id
        item.title = title
        item.longText = ""
        item.time = 1000L
        item.icon = NotificationItem.CHECKMARK_GRAY
        item.reminderTime = reminder
        val db = NotificationDataSource(context)
        try {
            db.open()
            assertTrue(db.restoreItem(item))
        } finally {
            db.close()
        }
    }

    private fun assertRejected(json: String) {
        var failed = false
        try {
            BackupHelper.importJson(context, json)
        } catch (e: BackupHelper.BackupException) {
            failed = true
        }
        assertTrue("Backup should be rejected: $json", failed)
    }

    @Test
    fun exportContainsAllFields() {
        val db = NotificationDataSource(context)
        try {
            db.open()
            val item = db.createNotif(
                "Title", "Long text", NotificationItem.CHECKMARK_ORANGE, 4321L
            )!!
            db.setPinned(item.id.toLong(), true)
            db.setDismissed(item.id.toLong(), true)
        } finally {
            db.close()
        }

        val root = JSONObject(BackupHelper.exportJson(context))
        assertEquals(BackupHelper.VERSION, root.getInt("version"))
        val items = root.getJSONArray("items")
        assertEquals(1, items.length())
        val obj = items.getJSONObject(0)
        assertEquals("Title", obj.getString("title"))
        assertEquals("Long text", obj.getString("longtext"))
        assertEquals(NotificationItem.CHECKMARK_ORANGE, obj.getString("icon"))
        assertEquals(4321L, obj.getLong("reminder"))
        assertTrue(obj.getBoolean("dismissed"))
        assertTrue(obj.getBoolean("pinned"))
    }

    @Test
    fun importOldVersionKeepsReminderZero() {
        val json = """
            {"version":1,"items":[
              {"id":7,"title":"Imported","longtext":"Body","time":1000,"icon":"checkmark_red",
               "dismissed":false,"pinned":true}
            ]}
        """.trimIndent()
        val result = BackupHelper.importJson(context, json)
        assertEquals(1, result.imported)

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
        assertEquals(0L, item.reminderTime)
        assertTrue(item.pinned)
        assertFalse(item.dismissed)
    }

    @Test
    fun importCurrentVersionKeepsReminderTime() {
        val json = """
            {"version":2,"items":[
              {"id":8,"title":"Timed","longtext":"","time":1000,"icon":"checkmark_green",
               "reminder":2000,"dismissed":false,"pinned":false}
            ]}
        """.trimIndent()
        val result = BackupHelper.importJson(context, json)
        assertEquals(1, result.imported)

        val db = NotificationDataSource(context)
        val item: NotificationItem?
        try {
            db.open()
            item = db.getItem(8L)
        } finally {
            db.close()
        }
        assertNotNull(item)
        assertEquals(2000L, item!!.reminderTime)
    }

    @Test
    fun importWithExistingIdAddsNewItemByDefault() {
        seedItem(7, "Original")
        val json = """
            {"version":2,"items":[
              {"id":7,"title":"Imported","longtext":"Body","time":1000,"icon":"checkmark_gray",
               "reminder":2000,"dismissed":false,"pinned":false}
            ]}
        """.trimIndent()
        val result = BackupHelper.importJson(context, json)
        assertEquals(1, result.imported)
        assertEquals(1, result.added)
        assertEquals(0, result.replaced)
        assertEquals(2, countItems())

        val db = NotificationDataSource(context)
        try {
            db.open()
            val original = db.getItem(7L)
            assertNotNull(original)
            assertEquals("Original", original!!.title)
            val imported = db.getAllItems().first { it.title == "Imported" }
            assertNotEquals(7, imported.id)
            assertEquals(2000L, imported.reminderTime)
        } finally {
            db.close()
        }
    }

    @Test
    fun importReplaceOverwritesExisting() {
        seedItem(7, "Original")
        val json = """
            {"version":2,"items":[
              {"id":7,"title":"Imported","longtext":"Body","time":1000,"icon":"checkmark_gray",
               "reminder":2000,"dismissed":false,"pinned":false}
            ]}
        """.trimIndent()
        val result = BackupHelper.importJson(
            context, json, BackupHelper.ImportMode.REPLACE_EXISTING
        )
        assertEquals(1, result.imported)
        assertEquals(0, result.added)
        assertEquals(1, result.replaced)
        assertEquals(1, countItems())

        val db = NotificationDataSource(context)
        try {
            db.open()
            assertEquals("Imported", db.getItem(7L)!!.title)
        } finally {
            db.close()
        }
    }

    @Test
    fun analyzeCountsNewAndExisting() {
        seedItem(7, "Original")
        val json = """
            {"version":2,"items":[
              {"id":7,"title":"A","longtext":"","time":1000,"icon":"checkmark_gray"},
              {"id":8,"title":"B","longtext":"","time":1000,"icon":"checkmark_gray"}
            ]}
        """.trimIndent()
        val plan = BackupHelper.analyzeImport(context, json)
        assertEquals(1, plan.newCount)
        assertEquals(1, plan.existingCount)
        assertEquals(2, plan.items.size)
        // Only reading the plan must not change the database.
        assertEquals(1, countItems())
    }

    @Test
    fun invalidBackupsAreRejected() {
        assertRejected("")
        assertRejected("not json")
        assertRejected("""{"items":[]}""")
        assertRejected("""{"version":3,"items":[]}""")
        assertRejected("""{"version":2.9,"items":[]}""")
        assertRejected(
            """{"version":2,"items":[{"id":1,"title":"A","longtext":"","time":1.5}]}"""
        )
        assertRejected(
            """{"version":2,"items":[{"id":1,"title":"A","longtext":"","reminder":2.5}]}"""
        )
        assertRejected("""{"version":2}""")
        assertRejected("""{"version":2,"items":[1]}""")
        assertRejected(
            """{"version":2,"items":[{"id":0,"title":"No id","longtext":""}]}"""
        )
        assertRejected(
            """{"version":2,"items":[{"id":1,"title":123,"longtext":""}]}"""
        )
        assertRejected(
            """{"version":2,"items":[
                {"id":1,"title":"A","longtext":""},
                {"id":1,"title":"B","longtext":""}
            ]}"""
        )
        assertEquals(0, countItems())
    }

    @Test
    fun failedImportRollsBackWholeBatch() {
        val first = NotificationItem().apply {
            id = 5
            title = "First"
            longText = ""
            time = 1000L
        }
        val second = NotificationItem().apply {
            id = 5
            title = "Second"
            longText = ""
            time = 2000L
        }
        val db = NotificationDataSource(context)
        var failed = false
        try {
            db.open()
            try {
                db.restoreItems(listOf(first, second), replace = false)
            } catch (e: Exception) {
                failed = true
            }
        } finally {
            db.close()
        }
        assertTrue(failed)
        assertEquals(0, countItems())
    }
}
