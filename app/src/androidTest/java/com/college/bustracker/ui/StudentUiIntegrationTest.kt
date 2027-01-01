package com.college.bustracker.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.college.bustracker.ui.common.DockTabItem
import com.college.bustracker.ui.common.EmptyStateCard
import com.college.bustracker.ui.common.FloatingCommuterDock
import com.college.bustracker.ui.common.ListSkeleton
import com.college.bustracker.ui.common.PaginatedLoadMoreButton
import com.college.bustracker.ui.common.TrackTabSkeleton
import com.college.bustracker.ui.theme.CollegeBusTrackerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class StudentUiIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun paginatedLoadMoreButtonTriggersCallbackAndShowsRemainingCount() {
        var clicks = 0
        var remaining by mutableStateOf(15)

        composeRule.setContent {
            CollegeBusTrackerTheme {
                PaginatedLoadMoreButton(
                    remainingCount = remaining,
                    onLoadMore = {
                        clicks++
                        remaining = 0
                    }
                )
            }
        }

        composeRule.onNodeWithText("Load more (15 remaining)").assertIsDisplayed().performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun skeletonAndEmptyStateRenderWithoutCrashing() {
        composeRule.setContent {
            CollegeBusTrackerTheme {
                TrackTabSkeleton()
                ListSkeleton(count = 2)
                EmptyStateCard(
                    title = "No buses active",
                    description = "Check back near departure.",
                    icon = Icons.Default.DirectionsBus
                )
            }
        }

        composeRule.onNodeWithText("No buses active").assertIsDisplayed()
    }

    @Test
    fun floatingCommuterDockSwitchesTabsWithLiquidGlassOnAndOff() {
        var selected by mutableStateOf(0)
        var liquidGlass by mutableStateOf(true)
        val tabs = listOf(
            DockTabItem("Track", Icons.Default.DirectionsBus),
            DockTabItem("Notices", Icons.Default.Notifications)
        )

        composeRule.setContent {
            CollegeBusTrackerTheme(liquidGlassEnabled = liquidGlass) {
                FloatingCommuterDock(
                    tabs = tabs,
                    selectedIndex = selected,
                    onSelectTab = { selected = it }
                )
            }
        }

        composeRule.onNodeWithText("Notices").assertIsDisplayed().performClick()
        assertEquals(1, selected)

        liquidGlass = false
        composeRule.onNodeWithText("Track").assertIsDisplayed().performClick()
        assertEquals(0, selected)
    }
}
