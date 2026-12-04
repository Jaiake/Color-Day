package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.LocalAppPreferences
import com.example.ui.theme.AppThemeMode
import com.example.model.BehaviorEvent
import com.example.model.CategoryPolarity
import com.example.model.ChartColor
import com.example.model.ChildProfileProjection
import com.example.model.ChildThemeId
import com.example.model.EventType
import com.example.model.Family
import com.example.ui.AuthScreen
import com.example.ui.ChildDevicePairingScreen
import com.example.ui.ChildModeScreen
import com.example.ui.ChildPersonalizationCallbacks
import com.example.ui.GuestModeShell
import com.example.ui.TodayScreen
import com.example.ui.child.ChildExplorerStudioView
import com.example.ui.theme.MyColorDayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        childName = "Maya",
        childAvatarId = "star",
        currentColor = ChartColor.GREEN.name,
        currentDayKey = "2026-12-03",
        lastUpdatedByUid = "mom_uid",
        lastUpdatedByName = "Mom",
    )

    @Test
    fun todayScreen_displaysAllFiveColorBandsParentControlsAndSyncStatus() {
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
                    isOfflineOrCached = true,
                    hasPendingWrites = true,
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
        composeTestRule.onNodeWithTag("caregiver_sync_status_text").assertIsDisplayed()
    }

    @Test
    fun childModeScreen_temporaryCaregiverView_isReadOnlyAndDynamic() {
        var calmToggled = false
        composeTestRule.setContent {
            MyColorDayTheme {
                ChildModeScreen(
                    family = sampleFamily.copy(childName = "Emma", currentColor = ChartColor.YELLOW.name),
                    childProfile = ChildProfileProjection(
                        familyId = "fam_test",
                        childName = "Emma",
                        selectedTheme = ChildThemeId.MATH_LAB.name,
                        currentColor = ChartColor.YELLOW.name,
                    ),
                    hasParentalPin = true,
                    deviceAuthEnabled = false,
                    celebrationToken = 0L,
                    onVerifyPin = { _, cb -> cb(false) },
                    onExitChildMode = {},
                    personalizationCallbacks = ChildPersonalizationCallbacks(
                        onToggleCalmMode = { calmToggled = it },
                    ),
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Emma's World").assertIsDisplayed()
        composeTestRule.onNodeWithTag("child_mode_unlock_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("child_calm_mode_toggle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("clip_up_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("clip_down_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("undo_last_button").assertDoesNotExist()

        composeTestRule.onNodeWithTag("child_calm_mode_toggle").performClick()
        assertTrue(calmToggled)
    }

    @Test
    fun childModeScreen_handlesLongNamesAndTrailingSInDarkTheme() {
        val longName = "Alexandria-Elizabeth-Montgomery-Sterling"
        composeTestRule.setContent {
            MyColorDayTheme(themeMode = AppThemeMode.DARK) {
                ChildModeScreen(
                    family = sampleFamily.copy(childName = longName),
                    childProfile = ChildProfileProjection(
                        familyId = "fam_test",
                        childName = longName,
                        selectedTheme = ChildThemeId.SPACE_EXPLORER.name,
                        currentColor = ChartColor.PINK.name,
                    ),
                    hasParentalPin = false,
                    deviceAuthEnabled = false,
                    celebrationToken = 0L,
                    onVerifyPin = { _, _ -> },
                    onExitChildMode = {},
                    isDedicatedChildDevice = true,
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("$longName's World").assertIsDisplayed()
    }

    @Test
    fun childModeScreen_dedicatedPairedDevice_hidesParentUnlockAndNavigatesSpaces() {
        composeTestRule.setContent {
            MyColorDayTheme {
                ChildModeScreen(
                    family = sampleFamily.copy(childName = "Lucas", currentColor = ChartColor.RED.name),
                    childProfile = ChildProfileProjection(
                        familyId = "fam_test",
                        childName = "Lucas",
                        selectedTheme = ChildThemeId.WORLD_EXPLORER.name,
                        currentColor = ChartColor.RED.name,
                        earnedAchievements = mapOf("math_explorer" to 1000L),
                    ),
                    hasParentalPin = false,
                    deviceAuthEnabled = false,
                    celebrationToken = 0L,
                    onVerifyPin = { _, _ -> },
                    onExitChildMode = {},
                    isDedicatedChildDevice = true,
                    isOfflineOrStale = true,
                )
            }
        }
        composeTestRule.waitForIdle()

        // Dynamic title handles trailing 's' + NO caregiver unlock + discreet offline badge
        composeTestRule.onNodeWithText("Lucas' World").assertIsDisplayed()
        composeTestRule.onNodeWithTag("child_mode_unlock_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("child_offline_indicator").assertIsDisplayed()

        // Even at Red ("Support needed"), My World, Math Lab, My Toolbox & My Discoveries remain fully accessible!
        composeTestRule.onNodeWithTag("child_nav_math").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("math_exercise_card").assertExists()
        composeTestRule.onNodeWithTag("math_exercise_prompt").assertExists()

        composeTestRule.onNodeWithTag("child_nav_toolbox").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("start_body_detective_button").assertExists()
        composeTestRule.onNodeWithTag("toolbox_item_water").assertExists()

        // Open Body Detective and step through all 4 single-question clues -> Case Solved!
        composeTestRule.onNodeWithTag("start_body_detective_button").performClick()
        composeTestRule.waitForIdle()
        repeat(4) {
            composeTestRule.onNodeWithTag("body_detective_question").assertIsDisplayed()
            composeTestRule.onNodeWithTag("body_detective_option_0").performClick()
            composeTestRule.waitForIdle()
        }
        composeTestRule.onNodeWithTag("body_detective_result").assertIsDisplayed()
        composeTestRule.onNodeWithTag("body_detective_open_tool_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("child_nav_discoveries").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Math Explorer").assertExists()

        composeTestRule.onNodeWithTag("child_nav_world").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("world_tab_world").assertExists()
        composeTestRule.onNodeWithTag("world_tab_theme").assertExists()
    }

    @Test
    fun childDevicePairingScreen_displaysRetryButtonWhenBackendUnavailable() {
        var submittedCode = ""
        composeTestRule.setContent {
            MyColorDayTheme {
                ChildDevicePairingScreen(
                    isPairing = false,
                    errorMessage = "Device pairing server is currently unreachable. Please check your internet connection and tap Retry.",
                    lockoutUntilMs = 0L,
                    onSubmitCode = { code, _ -> submittedCode = code },
                    onBack = {},
                    isRetryableError = true,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("child_pairing_code_input").performScrollTo().performTextInput("K8M4P2ZT")
        composeTestRule.onNodeWithTag("pairing_retry_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("pairing_retry_button").performClick()
        assertEquals("K8M4P2ZT", submittedCode)
    }

    @Test
    fun explorerStudio_signalGateLabPowersLampInDarkTheme() {
        var claimed = false
        composeTestRule.setContent {
            MyColorDayTheme(themeMode = AppThemeMode.DARK) {
                ChildExplorerStudioView(
                    profile = ChildProfileProjection(
                        familyId = "fam_test",
                        childName = "Maya",
                        selectedTheme = ChildThemeId.BLOCK_BUILDER.name,
                    ),
                    onDiscoverySolved = { isCircuit -> claimed = isCircuit },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("explorer_track_logic_circuits").performClick()
        composeTestRule.waitForIdle()

        // Puzzle 1: (A AND B) AND (NOT C); initially A=false, B=false, C=true -> toggle A, B, and C
        composeTestRule.onNodeWithTag("circuit_switch_a").performClick()
        composeTestRule.onNodeWithTag("circuit_switch_b").performClick()
        composeTestRule.onNodeWithTag("circuit_switch_c").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Circuit Powered!", substring = true).assertExists()
        composeTestRule.onNodeWithTag("claim_circuit_discovery_button").performScrollTo().performClick()
        assertTrue(claimed)
    }

    @Test
    fun authScreen_displaysCaregiverSignInConnectDeviceAndGuestMode() {
        composeTestRule.setContent {
            MyColorDayTheme {
                AuthScreen(
                    onAuthSuccess = {},
                    onConnectChildDevice = {},
                    onEnterGuestMode = {},
                    allowSilentAutoSignIn = false,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("google_sign_in_button").assertExists()
        composeTestRule.onNodeWithTag("connect_child_device_button").assertExists()
        composeTestRule.onNodeWithTag("try_guest_mode_button").assertExists()
    }

    @Test
    fun guestModeShell_rendersNeutralDemoProfileWithoutHardcodedPersonalName() {
        composeTestRule.setContent {
            MyColorDayTheme {
                GuestModeShell(
                    localPrefs = LocalAppPreferences(),
                    onSetThemeMode = {},
                    onExitGuestToSignIn = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("guest_mode_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("guest_exit_to_sign_in_button").assertIsDisplayed()
        assertTrue(
            composeTestRule.onAllNodesWithText("Alex", substring = true).fetchSemanticsNodes().isNotEmpty()
        )
        assertTrue(
            composeTestRule.onAllNodesWithText("Aria", substring = true).fetchSemanticsNodes().isEmpty()
        )
    }
}
