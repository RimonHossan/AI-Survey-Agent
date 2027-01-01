package com.aisurveyagent

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase40ComposeUiAndAccessibilityTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun rm05_dashboardRendersHeaderAndNavigatesAllFourTabs() {
        composeRule.onNodeWithText("AI Survey Agent v3.3").assertIsDisplayed()

        // Default tab: Agent
        composeRule.onNodeWithText("Agent").assertIsDisplayed().assertIsSelected()
        composeRule.onNodeWithText("Live Approval Pipeline").assertIsDisplayed()

        // Navigate to Profile tab
        composeRule.onNodeWithText("Profile").performClick()
        composeRule.onNodeWithText("Profile").assertIsSelected()
        composeRule.onNodeWithText("Agent").assertIsNotSelected()
        composeRule.onNodeWithText("Encrypted User Profile (SQLCipher)").assertIsDisplayed()

        // Navigate to History tab
        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("History").assertIsSelected()
        composeRule.onNode(hasText("Audit Log", substring = true)).assertIsDisplayed()

        // Navigate to Settings tab
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Settings").assertIsSelected()
        composeRule.onNode(hasText("Hybrid AI & Budget", substring = true)).assertIsDisplayed()

        // Navigate back to Agent tab
        composeRule.onNodeWithText("Agent").performClick()
        composeRule.onNodeWithText("Agent").assertIsSelected()
        composeRule.onNodeWithText("Live Approval Pipeline").assertIsDisplayed()
    }

    @Test
    fun rm05_agentTab_interactionsSimulateSurveyTrapAndAnswerEditing() {
        composeRule.runOnIdle {
            composeRule.activity.agentStateManager.reset()
            composeRule.activity.orchestrator.resetSession()
        }
        composeRule.onNodeWithText("Agent").performClick()

        // Simulate a survey question
        composeRule.onNodeWithText("Simulate Survey").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodes(hasText("occupation", substring = true, ignoreCase = true))
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Edit proposed answer and click Update
        val answerField = composeRule.onNodeWithText("Proposed Answer (Editable)")
        answerField.performScrollTo()
        answerField.performTextClearance()
        answerField.performTextInput("Software Manager")
        composeRule.onNodeWithText("Update").performScrollTo().performClick()

        // Simulate attention check trap and verify end-to-end ATTENTION CHECK DETECTED banner
        composeRule.onNodeWithText("Simulate Trap")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(hasClickAction())
            .performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodes(hasText("ATTENTION CHECK DETECTED", substring = true))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasText("ATTENTION CHECK DETECTED", substring = true)).assertIsDisplayed()

        // Reset session
        composeRule.onNodeWithText("Reset").performScrollTo().performClick()
    }

    @Test
    fun rm05_profileTab_inputCompletenessAndEncryptedSave() {
        composeRule.onNodeWithText("Profile").performClick()

        val fullNameField = composeRule.onNodeWithText("Full Name")
        fullNameField.performTextClearance()
        fullNameField.performTextInput("Test User")

        val ageField = composeRule.onNodeWithText("Age")
        ageField.performTextClearance()
        ageField.performTextInput("32")

        val occupationField = composeRule.onNodeWithText("Occupation")
        occupationField.performTextClearance()
        occupationField.performTextInput("Engineer")

        val countryField = composeRule.onNodeWithText("Country")
        countryField.performTextClearance()
        countryField.performTextInput("Bangladesh")

        composeRule.onNodeWithText("✅ Profile Complete (100%)").assertIsDisplayed()

        composeRule.onNodeWithText("Save Encrypted Profile").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasText("Saved to Encrypted DB!"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Saved to Encrypted DB!").assertIsDisplayed()
    }

    @Test
    fun rm05_historyTab_filterChipsAndSearchInteraction() {
        composeRule.onNodeWithText("History").performClick()

        composeRule.onNodeWithText("All").assertIsSelected()
        composeRule.onNodeWithText("Approved").performClick().assertIsSelected()
        composeRule.onNodeWithText("All").assertIsNotSelected()
        composeRule.onNodeWithText("Rejected").performClick().assertIsSelected()
        composeRule.onNodeWithText("All").performClick().assertIsSelected()

        val searchField = composeRule.onNodeWithText("Search question, answer, or source")
        searchField.assert(hasSetTextAction())
        searchField.performTextInput("nonexistent_query_xyz")
        composeRule.onNode(
            hasText("No matching logs found.") or hasText("No actions logged yet.")
        ).assertIsDisplayed()
    }

    @Test
    fun rm05_settingsTab_modelToneSelectionAndInvalidBackupRejection() {
        composeRule.onNodeWithText("Settings").performClick()

        // Model selection chip
        composeRule.onNodeWithText("2.5 Pro (Smart)").performScrollTo().performClick().assertIsSelected()
        composeRule.onNodeWithText("2.5 Flash (Fast)").performScrollTo().performClick().assertIsSelected()

        // Tone selection chip
        composeRule.onNodeWithText("Formal").performScrollTo().performClick().assertIsSelected()
        composeRule.onNodeWithText("Concise").performScrollTo().performClick().assertIsSelected()

        // Invalid backup restore returns 0 restored settings safely
        val backupField = composeRule.onNodeWithText("Paste Backup Text to Restore")
        backupField.performScrollTo()
        backupField.performTextClearance()
        backupField.performTextInput("invalid_line_without_equals")
        composeRule.onNodeWithText("Restore").performScrollTo().performClick()
        composeRule.onNodeWithText("Restored 0 settings!").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun rm05_accessibility_semanticsClickActionsAndTouchTargets() {
        // All 4 navigation tabs must be clickable, selectable, and meet 48dp minimum touch height
        listOf("Agent", "Profile", "History", "Settings").forEach { tabTitle ->
            composeRule.onNodeWithText(tabTitle)
                .assert(hasClickAction())
                .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
                .assertHeightIsAtLeast(48.dp)
        }

        // Primary Agent controls must expose click action, enabled state, and accessible labels
        composeRule.onNodeWithText("Start Service")
            .assert(hasClickAction())
            .assertIsEnabled()
        composeRule.onNodeWithText("EMERGENCY STOP")
            .assert(hasClickAction())
            .assertIsEnabled()
        composeRule.onNodeWithText("Proposed Answer (Editable)")
            .assert(hasSetTextAction())

        // Profile text fields and save button must expose editable and clickable semantics
        composeRule.onNodeWithText("Profile").performClick()
        listOf("Full Name", "Age", "Occupation", "Country").forEach { label ->
            composeRule.onNodeWithText(label).assert(hasSetTextAction())
        }
        composeRule.onNodeWithText("Save Encrypted Profile")
            .performScrollTo()
            .assert(hasClickAction())
            .assertIsEnabled()
    }
}
