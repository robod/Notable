package com.icechen1.notable.library

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.icechen1.notable.library.utils.NotificationItem
import org.junit.Assert.assertEquals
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
class HistoryScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private fun item(
        id: Int,
        title: String,
        dismissed: Boolean,
        icon: String = NotificationItem.CHECKMARK_GRAY
    ): NotificationItem = NotificationItem().apply {
        this.id = id
        this.title = title
        longText = ""
        this.icon = icon
        time = 1700000000000L + id
        reminderTime = 0
        this.dismissed = dismissed
        pinned = false
    }

    private val items = listOf(
        item(1, "Active reminder", false),
        item(2, "Restore me", true)
    )

    @Test
    fun showsItemsAndRestoresDismissedItem() {
        var restored: NotificationItem? = null
        rule.setContent {
            HistoryScreen(
                darkTheme = false,
                refreshKey = 0,
                loadItems = { _, _ -> items },
                countDismissed = { 1 },
                onItemClick = {},
                onRestore = { restored = it },
                onDelete = {},
                onUndoDelete = {},
                onClearHistory = { emptyList() },
                onUndoClear = {},
                onBack = {}
            )
        }

        rule.onNodeWithText("Active reminder").assertIsDisplayed()
        rule.onNodeWithText("Restore me").assertIsDisplayed()
        rule.onNodeWithText("Restore").performClick()
        assertEquals(2, restored?.id)
    }

    @Test
    fun searchFiltersItems() {
        val requestedFilters = ArrayList<String>()
        rule.setContent {
            HistoryScreen(
                darkTheme = false,
                refreshKey = 0,
                loadItems = { filter, _ ->
                    requestedFilters.add(filter)
                    if (filter.isEmpty()) items
                    else items.filter { (it.title ?: "").contains(filter, ignoreCase = true) }
                },
                countDismissed = { 1 },
                onItemClick = {},
                onRestore = {},
                onDelete = {},
                onUndoDelete = {},
                onClearHistory = { emptyList() },
                onUndoClear = {},
                onBack = {}
            )
        }

        rule.onNode(hasSetTextAction()).performTextInput("Active")
        rule.waitForIdle()
        rule.onNodeWithText("Active reminder").assertIsDisplayed()
        rule.onNodeWithText("Restore me").assertDoesNotExist()
        assertTrue(requestedFilters.contains("Active"))
    }

    @Test
    fun clearHistoryAsksConfirmationAndCanUndo() {
        var cleared = false
        var undoItems: List<NotificationItem>? = null
        rule.setContent {
            HistoryScreen(
                darkTheme = false,
                refreshKey = 0,
                loadItems = { _, _ -> items },
                countDismissed = { 1 },
                onItemClick = {},
                onRestore = {},
                onDelete = {},
                onUndoDelete = {},
                onClearHistory = {
                    cleared = true
                    items.filter { it.dismissed }
                },
                onUndoClear = { undoItems = it },
                onBack = {}
            )
        }

        rule.onNodeWithContentDescription("More options").performClick()
        rule.onNodeWithText("Clear history").performClick()
        rule.onNodeWithText("OK").performClick()

        assertTrue(cleared)
        rule.onNodeWithText("Undo").performClick()
        assertEquals(listOf(2), undoItems?.map { it.id })
    }
}
