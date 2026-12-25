package com.icechen1.notable.library

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.test.core.app.ApplicationProvider
import com.icechen1.notable.library.utils.NotificationItem
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DetailScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private fun item(): NotificationItem = NotificationItem().apply {
        id = 1
        title = "Call mom"
        longText = "Ask about the trip"
        icon = NotificationItem.CHECKMARK_GRAY
        time = 1700000000000L
        reminderTime = 0
        dismissed = false
        pinned = false
    }

    @Test
    fun showsTitleLongTextAndNoAlarm() {
        rule.setContent {
            DetailScreen(
                item = item(),
                darkTheme = false,
                historyVisible = true,
                onTogglePin = { null },
                onHistory = {},
                onSettings = {},
                onClose = {},
                onEdit = {},
                onDismiss = {},
                onUndo = {},
                onTimeout = {}
            )
        }

        rule.onNodeWithText("Call mom", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Ask about the trip", substring = true).assertIsDisplayed()
        rule.onNodeWithText("No Alarm Set").assertIsDisplayed()
    }

    @Test
    fun doneShowsUndoAndUndoRestores() {
        var dismissed = false
        var undone = false
        rule.setContent {
            DetailScreen(
                item = item(),
                darkTheme = false,
                historyVisible = true,
                onTogglePin = { null },
                onHistory = {},
                onSettings = {},
                onClose = {},
                onEdit = {},
                onDismiss = { dismissed = true },
                onUndo = { undone = true },
                onTimeout = {}
            )
        }

        rule.onNodeWithContentDescription("Done").performClick()
        assertTrue(dismissed)
        rule.onNodeWithText("Deleted").assertIsDisplayed()
        rule.onNodeWithText("Undo").performClick()
        assertTrue(undone)
    }

    @Test
    fun closeAndEditCallbacksWork() {
        var closed = false
        var edited = false
        rule.setContent {
            DetailScreen(
                item = item(),
                darkTheme = false,
                historyVisible = true,
                onTogglePin = { null },
                onHistory = {},
                onSettings = {},
                onClose = { closed = true },
                onEdit = { edited = true },
                onDismiss = {},
                onUndo = {},
                onTimeout = {}
            )
        }

        rule.onNodeWithContentDescription("Close").performClick()
        rule.onNodeWithContentDescription("Edit").performClick()
        assertTrue(closed)
        assertTrue(edited)
    }

    @Test
    fun longPressCopiesText() {
        rule.setContent {
            DetailScreen(
                item = item(),
                darkTheme = false,
                historyVisible = true,
                onTogglePin = { null },
                onHistory = {},
                onSettings = {},
                onClose = {},
                onEdit = {},
                onDismiss = {},
                onUndo = {},
                onTimeout = {}
            )
        }

        rule.onNodeWithText("Call mom", substring = true).performTouchInput { longClick() }
        rule.waitForIdle()
        val clipboard = ApplicationProvider.getApplicationContext<Context>()
            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val copied = clipboard.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
        assertTrue(copied.contains("Call mom"))
        assertTrue(copied.contains("Ask about the trip"))
    }
}
