package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.model.BehaviorEvent
import com.example.model.CategoryPolarity
import com.example.model.ChartColor
import com.example.model.EventType
import com.example.model.Family
import com.example.ui.ChildModeScreen
import com.example.ui.TodayScreen
import com.example.ui.theme.MyColorDayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h960dp-xxhdpi")
class MyColorDayUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleFamily = Family(
        id = "fam_test",
        ownerUid = "mom_uid",
        memberUids = listOf("mom_uid", "dad_uid"),
        memberNames = mapOf("mom_uid" to "Mom", "dad_uid" to "Dad"),
        childName = "Aria",
        childAvatarId = "star",
        currentColor = ChartColor.GREEN.name,
        currentDayKey = "2026-12-03",
        lastUpdatedByUid = "mom_uid",
        lastUpdatedByName = "Mom",
    )

    @Test
    fun todayScreen_displaysAllFiveColorBandsAndParentControls() {
        val privateEvent = BehaviorEvent(
            id = "e1",
            dayKey = "2026-12-03",
            eventType = EventType.CLIP_UP.name,
            previousColor = ChartColor.GREEN.name,
            newColor = ChartColor.PURPLE.name,
            caregiverName = "Mom",
            category = "Showing kindness",
            categoryPolarity = CategoryPolarity.POSITIVE.name,
            notes = "Private parent observation note",
        )

        composeTestRule.setContent {
            MyColorDayTheme {
                TodayScreen(
                    family = sampleFamily,
                    todayEvents = listOf(privateEvent),
                    lastUndoableEvent = privateEvent,
                    isMutating = false,
                    celebrationToken = 0L,
                    onEnterChildMode = {},
                    onOpenToolbox = {},
                    onRecordChange = { _, _, _, _, _, _ -> },
                    onUndo = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("chart_band_pink").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chart_band_purple").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chart_band_green").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chart_band_yellow").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chart_band_red").assertIsDisplayed()
        composeTestRule.onNodeWithTag("child_movable_clip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("clip_up_button").assertExists()
        composeTestRule.onNodeWithTag("clip_down_button").assertExists()
        composeTestRule.onNodeWithTag("undo_last_button").assertExists()
    }

    @Test
    fun childModeScreen_isReadOnlyAndNeverExposesParentControlsOrNotes() {
        composeTestRule.setContent {
            MyColorDayTheme {
                ChildModeScreen(
                    family = sampleFamily.copy(currentColor = ChartColor.YELLOW.name),
                    hasParentalPin = true,
                    deviceAuthEnabled = false,
                    celebrationToken = 0L,
                    onVerifyPin = { _, cb -> cb(false) },
                    onExitChildMode = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Hi, Aria!").assertIsDisplayed()
        composeTestRule.onNodeWithTag("child_mode_unlock_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("child_calming_ideas_button").assertExists()
        composeTestRule.onNodeWithTag("clip_up_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("clip_down_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("undo_last_button").assertDoesNotExist()
    }
}
