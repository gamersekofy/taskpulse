package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.WorkItem
import com.example.shared.SharedRecurrenceEngine
import com.example.ui.components.PausedSessionContinueBar
import com.example.ui.sheets.WorkItemEditorSheet
import com.example.ui.theme.TaskPulseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TaskPulse142Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun workItemEditor_defaultsMoreOptionsCollapsedWithDateAndExpandsToDueBy() {
        composeRule.setContent {
            TaskPulseTheme {
                WorkItemEditorSheet(
                    projects = emptyList(),
                    defaultProjectId = SharedRecurrenceEngine.INBOX_PROJECT_ID,
                    existingItem = null,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        assertTrue(composeRule.onAllNodesWithText("When I Want to Work").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Deadline").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("editor_more_options_toggle").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Due by").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("editor_more_options_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Due by").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun workItemEditor_autoExpandsMoreOptionsWhenEditingTaskWithDueBy() {
        val existing = WorkItem(
            id = "pasta_1",
            title = "Pasta Project",
            deadlineMillis = System.currentTimeMillis() + 86_400_000L * 5
        )
        composeRule.setContent {
            TaskPulseTheme {
                WorkItemEditorSheet(
                    projects = emptyList(),
                    defaultProjectId = SharedRecurrenceEngine.INBOX_PROJECT_ID,
                    existingItem = existing,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Due by").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun pausedSessionContinueBar_triggersAllCompactSingleRowActions() {
        var todayClicks = 0
        var tomorrowClicks = 0
        var resetClicks = 0
        composeRule.setContent {
            TaskPulseTheme {
                PausedSessionContinueBar(
                    onContinueToday = { todayClicks++ },
                    onMoveToTomorrow = { tomorrowClicks++ },
                    onResetSession = { resetClicks++ },
                    testTagPrefix = "test_paused"
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("test_paused_options_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_paused_continue_today").performClick()
        composeRule.onNodeWithTag("test_paused_options_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_paused_move_tomorrow").performClick()
        composeRule.onNodeWithTag("test_paused_options_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_paused_reset_session").performClick()

        assertEquals(1, todayClicks)
        assertEquals(1, tomorrowClicks)
        assertEquals(1, resetClicks)
    }
}
