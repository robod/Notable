package com.icechen1.notable.library

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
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
class MainScreenTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun typingAndSavingCallsOnSaveWithTextAndIcon() {
        var savedText: String? = null
        var savedIcon: String? = null
        rule.setContent {
            MainScreen(
                initialText = "",
                initialIcon = NotificationItem.CHECKMARK_GRAY,
                darkTheme = false,
                historyVisible = true,
                voiceAvailable = false,
                allowLongClickSave = false,
                voiceResult = null,
                onVoiceResultHandled = {},
                onHistory = {},
                onSettings = {},
                onVoice = {},
                onSave = { text, icon ->
                    savedText = text
                    savedIcon = icon
                },
                onSaveAndStay = { _, _ -> }
            )
        }

        rule.onNodeWithText("Add a new reminder...").assertIsDisplayed()
        rule.onNode(hasSetTextAction()).performTextInput("Buy milk")
        rule.onNodeWithContentDescription("Add").performClick()

        assertEquals("Buy milk", savedText)
        assertEquals(NotificationItem.CHECKMARK_GRAY, savedIcon)
    }

    @Test
    fun longClickSavesAndClearsText() {
        var savedAndStay: String? = null
        var saved = false
        rule.setContent {
            MainScreen(
                initialText = "",
                initialIcon = NotificationItem.CHECKMARK_GREEN,
                darkTheme = false,
                historyVisible = true,
                voiceAvailable = false,
                allowLongClickSave = true,
                voiceResult = null,
                onVoiceResultHandled = {},
                onHistory = {},
                onSettings = {},
                onVoice = {},
                onSave = { _, _ -> saved = true },
                onSaveAndStay = { text, _ -> savedAndStay = text }
            )
        }

        rule.onNode(hasSetTextAction()).performTextInput("Quick note")
        rule.onNodeWithContentDescription("Add").performTouchInput { longClick() }

        assertEquals("Quick note", savedAndStay)
        assertTrue(!saved)
        rule.onNodeWithText("Add a new reminder...").assertIsDisplayed()
    }

    @Test
    fun voiceButtonAppearsWhenAvailableAndTextIsEmpty() {
        var voiceClicked = false
        rule.setContent {
            MainScreen(
                initialText = "",
                initialIcon = NotificationItem.CHECKMARK_GRAY,
                darkTheme = false,
                historyVisible = true,
                voiceAvailable = true,
                allowLongClickSave = false,
                voiceResult = null,
                onVoiceResultHandled = {},
                onHistory = {},
                onSettings = {},
                onVoice = { voiceClicked = true },
                onSave = { _, _ -> },
                onSaveAndStay = { _, _ -> }
            )
        }

        rule.onNodeWithContentDescription("Voice input").performClick()
        assertTrue(voiceClicked)
    }
}
