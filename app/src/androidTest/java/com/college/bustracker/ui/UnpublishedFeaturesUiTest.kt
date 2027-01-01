package com.college.bustracker.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.college.bustracker.ui.admin.AdminErrorReportsScreen
import com.college.bustracker.ui.common.rememberDebouncedState
import com.college.bustracker.ui.theme.CollegeBusTrackerTheme
import org.junit.Rule
import org.junit.Test

class UnpublishedFeaturesUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rememberDebouncedState_debounces250msAndResetsImmediatelyWhenCleared() {
        var query by mutableStateOf("")
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            CollegeBusTrackerTheme {
                val debounced = rememberDebouncedState(value = query, delayMs = 250L)
                Text(text = "debounced:$debounced")
            }
        }

        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithText("debounced:").assertIsDisplayed()

        // Rapidly change query; 100ms is before the 250ms debounce window
        query = "bus-1"
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onNodeWithText("debounced:").assertIsDisplayed()

        // Second rapid change resets the 250ms window
        query = "bus-12"
        composeRule.mainClock.advanceTimeBy(150L)
        composeRule.onNodeWithText("debounced:").assertIsDisplayed()

        // Advancing past 250ms from the latest change emits the debounced value
        composeRule.mainClock.advanceTimeBy(150L)
        composeRule.onNodeWithText("debounced:bus-12").assertIsDisplayed()

        // Clearing to empty string updates immediately without waiting 250ms
        query = ""
        composeRule.mainClock.advanceTimeBy(50L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("debounced:").assertIsDisplayed()
    }

    @Test
    fun adminErrorReportsScreen_rendersFilterPillsAndSwitchesFilters() {
        composeRule.setContent {
            CollegeBusTrackerTheme {
                AdminErrorReportsScreen()
            }
        }

        val allNode = composeRule.onAllNodesWithText("All (", substring = true)
        val newNode = composeRule.onAllNodesWithText("New (", substring = true)

        assert(allNode.fetchSemanticsNodes().isNotEmpty()) { "Expected 'All (...)' filter pill" }
        assert(newNode.fetchSemanticsNodes().isNotEmpty()) { "Expected 'New (...)' filter pill" }
        composeRule.onNodeWithText("Resolved").assertIsDisplayed()

        // Click through each filter pill to verify state transitions do not crash
        newNode[0].performClick()
        composeRule.onNodeWithText("Resolved").performClick()
        allNode[0].performClick()
    }
}
