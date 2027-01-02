package com.aisurveyagent

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase42UiStatePreservationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun rm07_selectedTabAndProfileInputSurviveActivityRecreation() {
        composeRule.onNodeWithText("Profile").performClick()
        composeRule.onNodeWithText("Profile").assertIsSelected()

        val fullNameField = composeRule.onNodeWithText("Full Name")
        fullNameField.performTextClearance()
        fullNameField.performTextInput("Lifecycle Test User")

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Profile").assertIsSelected()
        composeRule.onNodeWithText("Lifecycle Test User").assertIsDisplayed()
    }

    @Test
    fun rm07_historyFilterAndSearchQuerySurviveActivityRecreation() {
        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("History").assertIsSelected()

        composeRule.onNodeWithText("Approved").performClick()
        composeRule.onNodeWithText("Approved").assertIsSelected()

        val searchField = composeRule.onNodeWithText("Search question, answer, or source")
        searchField.performTextInput("recreate_query")

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("History").assertIsSelected()
        composeRule.onNodeWithText("Approved").assertIsSelected()
        composeRule.onNodeWithText("recreate_query").assertIsDisplayed()
    }
}
