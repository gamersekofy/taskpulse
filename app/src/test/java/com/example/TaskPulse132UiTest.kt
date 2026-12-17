package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.Project
import com.example.data.ProjectWithStats
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.ui.DashboardData
import com.example.ui.PulseDestination
import com.example.ui.components.PulseFloatingNavBar
import com.example.ui.components.canTriggerPullToRefresh
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.sheets.WorkItemDetailSheet
import com.example.ui.theme.TaskPulseTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TaskPulse132UiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun pullToRefresh_blockedWhileCollapsingHeaderIsPartiallyCollapsed() {
        assertTrue(canTriggerPullToRefresh(hasCollapsingHeader = false, collapsedFraction = 0.8f))
        assertTrue(canTriggerPullToRefresh(hasCollapsingHeader = true, collapsedFraction = 0.0f))
        assertTrue(canTriggerPullToRefresh(hasCollapsingHeader = true, collapsedFraction = 0.009f))
        assertFalse(canTriggerPullToRefresh(hasCollapsingHeader = true, collapsedFraction = 0.05f))
        assertFalse(canTriggerPullToRefresh(hasCollapsingHeader = true, collapsedFraction = 0.5f))
        assertFalse(canTriggerPullToRefresh(hasCollapsingHeader = true, collapsedFraction = 1.0f))
    }

    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h891dp-port")
    fun projectsScreen_showsOpenTaskSummaryInsteadOfDuplicateProjectsHeading() {
        val project = Project(id = "p1", name = "Study")
        val item1 = WorkItem(id = "w1", projectId = "p1", title = "Read chapter 1", status = WorkStatus.TODO.name)
        val item2 = WorkItem(id = "w2", projectId = "p1", title = "Solve exercises", status = WorkStatus.PAUSED.name)
        val data = DashboardData(
            projects = listOf(project),
            workItems = listOf(item1, item2),
            projectsWithStats = listOf(
                ProjectWithStats(
                    project = project,
                    items = listOf(item1, item2),
                    doneCount = 0,
                    totalCount = 2,
                    totalProjectedMinutes = 0L,
                    totalElapsedSeconds = 0L,
                    completionFraction = 0f
                )
            ),
            activeRunningItem = null,
            pausedItem = item2
        )

        composeRule.setContent {
            TaskPulseTheme {
                ProjectsScreen(
                    data = data,
                    nowMillis = 1_800_000_000_000L,
                    onCreateProject = {},
                    onEditProject = {},
                    onDeleteProject = { _, _ -> },
                    onAddWorkItemForProject = {},
                    onStartOrPauseItem = {},
                    onAdvancePhase = {},
                    onCompleteItem = {},
                    onReopenItem = {},
                    onInspectItem = {},
                    onEditItem = {},
                    onPostponeItem = {},
                    onDuplicateItem = {},
                    onDeleteItem = {},
                    onArchiveProject = {},
                    onUnarchiveProject = {},
                    selectedProjectId = null,
                    onOpenProjectDetail = { _, _ -> },
                    isProjectDetailOpen = false
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("projects_summary_headline")
            .assertIsDisplayed()
            .assertTextEquals("2 open tasks")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h891dp-port")
    fun workItemDetailSheet_showsPreviousPeriodOnlyPastFirstSlot() {
        val work1 = WorkItem(
            id = "w1",
            title = "Draft memo",
            status = WorkStatus.PAUSED.name,
            pomodoroWorkPeriods = 2L,
            pomodoroBreakCount = 1L,
            pomodoroPhase = "WORK",
            currentPeriodIndex = 1L
        )
        val break1 = work1.copy(id = "w2", pomodoroPhase = "BREAK", currentPeriodIndex = 1L)
        var rewindCalled = false

        composeRule.setContent {
            TaskPulseTheme {
                WorkItemDetailSheet(
                    item = work1,
                    project = null,
                    nowMillis = 1_800_000_000_000L,
                    onDismiss = {},
                    onStartOrPause = {},
                    onRewindPhase = { rewindCalled = true },
                    onAdvancePhase = {},
                    onComplete = {},
                    onReopen = {},
                    onUpdateProgress = {},
                    onEdit = {},
                    onDelete = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("detail_previous_period_button").assertDoesNotExist()
        assertFalse(rewindCalled)

        // Separate host via new rule pass is unnecessary; verify Break 1 in dedicated test below.
        assertTrue(break1.pomodoroPhase == "BREAK")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h891dp-port")
    fun workItemDetailSheet_invokesRewindOnBreakSlot() {
        val break1 = WorkItem(
            id = "w2",
            title = "Draft memo",
            status = WorkStatus.PAUSED.name,
            pomodoroWorkPeriods = 2L,
            pomodoroBreakCount = 1L,
            pomodoroPhase = "BREAK",
            currentPeriodIndex = 1L
        )
        var rewindCalled = false

        composeRule.setContent {
            TaskPulseTheme {
                WorkItemDetailSheet(
                    item = break1,
                    project = null,
                    nowMillis = 1_800_000_000_000L,
                    onDismiss = {},
                    onStartOrPause = {},
                    onRewindPhase = { rewindCalled = true },
                    onAdvancePhase = {},
                    onComplete = {},
                    onReopen = {},
                    onUpdateProgress = {},
                    onEdit = {},
                    onDelete = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("detail_previous_period_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(rewindCalled)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h891dp-port")
    fun floatingNavBar_rendersSingleSlidingPillAndAllFourLabels() {
        val primary = listOf(
            PulseDestination.FOCUS,
            PulseDestination.TODAY,
            PulseDestination.SCHEDULE,
            PulseDestination.PROJECTS
        )
        composeRule.setContent {
            TaskPulseTheme {
                PulseFloatingNavBar(
                    destinations = primary,
                    currentDestination = PulseDestination.SCHEDULE,
                    onSelectDestination = {},
                    showActionButton = true,
                    isQuickCaptureAction = true,
                    onActionClick = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("floating_nav_sliding_pill").assertIsDisplayed()
        composeRule.onNodeWithText("Focus").assertIsDisplayed()
        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Schedule").assertIsDisplayed()
        composeRule.onNodeWithText("Projects").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h891dp-port")
    fun focusScreen_peekingWalletStackInvokesOnOpenFocusWallet() {
        val now = 1_800_000_000_000L
        val t1 = WorkItem(id = "t1", title = "Primary Task", scheduledStartMillis = now)
        val t2 = WorkItem(id = "t2", title = "Queued Task", scheduledStartMillis = now + 3_600_000L)
        val data = DashboardData(
            projects = emptyList(),
            workItems = listOf(t1, t2),
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = null
        )
        var openedWallet = false

        composeRule.setContent {
            TaskPulseTheme {
                FocusScreen(
                    data = data,
                    nowMillis = now,
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = false,
                    isAndroid16OrAbove = false,
                    onOpenFocusWallet = { openedWallet = true },
                    onRequestNotificationPermission = {},
                    onOpenLiveUpdateSettings = {},
                    onStartOrPauseItem = {},
                    onAdvancePhase = {},
                    onCompleteItem = {},
                    onReopenItem = {},
                    onInspectItem = {},
                    onDuplicateItem = {},
                    onDeleteItem = {},
                    onCreateWorkItem = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Primary Task").assertIsDisplayed()
        composeRule.onNodeWithTag("focus_switch_task_button").performClick()
        assertTrue(openedWallet)
    }
}
