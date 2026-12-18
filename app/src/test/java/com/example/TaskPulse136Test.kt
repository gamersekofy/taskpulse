package com.example

import android.graphics.Color as AndroidColor
import android.view.KeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.example.data.PomodoroPhase
import com.example.data.ProjectColor
import com.example.data.WorkItem
import com.example.data.WorkPriority
import com.example.data.WorkStatus
import com.example.ui.DashboardData
import com.example.ui.components.LocalWindowEscapeRegistry
import com.example.ui.components.RandomTaskSpotlightOverlay
import com.example.ui.components.SPOTLIGHT_EXIT_CARD_MS
import com.example.ui.components.SPOTLIGHT_EXIT_STAGE_MS
import com.example.ui.components.SPOTLIGHT_HOLD_TOTAL_MS
import com.example.ui.components.SPOTLIGHT_MAX_CARD_WIDTH_DP
import com.example.ui.components.WindowEscapeRegistry
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.TaskPulseTheme
import com.example.widget.TaskPulseWidgetState
import com.example.widget.WidgetFocusItemSnapshot
import com.example.widget.WidgetPreviewCoordinator
import com.example.widget.WidgetSnapshotCodec
import com.example.widget.renderExpressiveArcGaugeBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1000dp-h1200dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TaskPulse136Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun spotlightTimingAndWidgetPreviewConstants_match136Spec() {
        assertEquals(3450L, SPOTLIGHT_HOLD_TOTAL_MS)
        assertTrue(SPOTLIGHT_EXIT_CARD_MS >= 600)
        assertTrue(SPOTLIGHT_EXIT_STAGE_MS >= 700)
        assertEquals(420, SPOTLIGHT_MAX_CARD_WIDTH_DP)
        assertTrue(WidgetPreviewCoordinator.PREVIEW_SCHEMA_VERSION >= 5)
    }

    @Test
    fun randomTaskSpotlight_hidesUpNextLabelAndCapsWidthOnWideScreen() {
        val task = WorkItem(id = "t1", title = "Prepare Capstone Demo")
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            TaskPulseTheme {
                Box(modifier = Modifier.size(width = 960.dp, height = 720.dp)) {
                    RandomTaskSpotlightOverlay(
                        item = task,
                        project = null,
                        candidates = listOf(task),
                        nowMillis = 1_700_000_000_000L,
                        reducedMotion = true,
                        onFinish = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(120L)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Prepare Capstone Demo", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Up next", ignoreCase = true, useUnmergedTree = true).assertDoesNotExist()
        val bounds = composeRule.onNodeWithTag("random_task_spotlight_card", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(
            "Expected spotlight card width (${bounds.width}) <= ${SPOTLIGHT_MAX_CARD_WIDTH_DP}.dp",
            bounds.width <= (SPOTLIGHT_MAX_CARD_WIDTH_DP + 1).dp
        )
    }

    @Test
    fun todayHeaderAddButton_respectsUseQuickCaptureForAddPreference() {
        var useQuickCapture by mutableStateOf(true)
        var quickCaptureClicks = 0
        var createWorkItemClicks = 0

        composeRule.setContent {
            TaskPulseTheme {
                TodayScreen(
                    data = DashboardData(
                    projects = emptyList(),
                    workItems = emptyList(),
                    projectsWithStats = emptyList(),
                    activeRunningItem = null,
                    pausedItem = null
                ),
                    nowMillis = 1_700_000_000_000L,
                    hideOverdue = false,
                    onSetHideOverdue = {},
                    onStartOrPauseItem = {},
                    onAdvancePhase = {},
                    onCompleteItem = {},
                    onInspectItem = {},
                    onEditItem = {},
                    onPostponeItem = {},
                    onDuplicateItem = {},
                    onDeleteItem = {},
                    onCreateWorkItem = { createWorkItemClicks++ },
                    onOpenQuickCapture = { quickCaptureClicks++ },
                    useQuickCaptureForAdd = useQuickCapture
                )
            }
        }

        composeRule.onNodeWithTag("today_add_work_item_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, quickCaptureClicks)
        assertEquals(0, createWorkItemClicks)

        composeRule.runOnUiThread { useQuickCapture = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("today_add_work_item_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, quickCaptureClicks)
        assertEquals(1, createWorkItemClicks)
    }

    @Test
    fun searchScreen_escapeClearsFocusFirstThenExitsSearch() {
        val registry = WindowEscapeRegistry()
        var exitCount = 0

        composeRule.setContent {
            TaskPulseTheme {
                CompositionLocalProvider(LocalWindowEscapeRegistry provides registry) {
                    SearchScreen(
                        data = DashboardData(
                    projects = emptyList(),
                    workItems = emptyList(),
                    projectsWithStats = emptyList(),
                    activeRunningItem = null,
                    pausedItem = null
                ),
                        nowMillis = 1_700_000_000_000L,
                        onStartOrPauseItem = {},
                        onAdvancePhase = {},
                        onCompleteItem = {},
                        onReopenItem = {},
                        onInspectItem = {},
                        onEditItem = {},
                        onPostponeItem = {},
                        onDuplicateItem = {},
                        onDeleteItem = {},
                        onCreateWorkItem = {},
                        escapeEnabled = true,
                        onExitSearch = { exitCount++ }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("search_query_input").requestFocus()
        composeRule.waitForIdle()

        // First Escape clears focus without exiting Search.
        val firstHandled = composeRule.runOnUiThread {
            val down = KeyEvent(100L, 100L, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ESCAPE, 0)
            val up = KeyEvent(100L, 105L, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ESCAPE, 0)
            val handled = registry.dispatchKeyEvent(down)
            registry.dispatchKeyEvent(up)
            handled
        }
        composeRule.waitForIdle()
        assertTrue(firstHandled)
        assertEquals(0, exitCount)

        // Second Escape while unfocused exits Search.
        val secondHandled = composeRule.runOnUiThread {
            val down = KeyEvent(200L, 200L, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ESCAPE, 0)
            val up = KeyEvent(200L, 205L, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ESCAPE, 0)
            val handled = registry.dispatchKeyEvent(down)
            registry.dispatchKeyEvent(up)
            handled
        }
        composeRule.waitForIdle()
        assertTrue(secondHandled)
        assertEquals(1, exitCount)
    }

    @Test
    fun widgetSnapshotCodec_roundTripsPriorityKeyAndDefaultsMedium() {
        val highItem = WidgetFocusItemSnapshot(
            id = "hi",
            title = "Urgent",
            projectName = "Inbox",
            projectColorKey = ProjectColor.CORAL.name,
            status = WorkStatus.TODO.name,
            phase = PomodoroPhase.WORK.name,
            currentPeriodIndex = 1L,
            totalWorkPeriods = 1L,
            totalBreakCount = 0L,
            phaseDurationSeconds = 1500L,
            phaseElapsedSeconds = 0L,
            elapsedSeconds = 0L,
            sessionStartedAtMillis = 0L,
            deadlineMillis = 0L,
            overallFraction = 0f,
            totalMinutes = 25L,
            hasNextSlot = false,
            priorityKey = WorkPriority.HIGH.name
        )
        val mediumItem = highItem.copy(id = "med", priorityKey = WorkPriority.MEDIUM.name)
        val lowItem = highItem.copy(id = "lo", priorityKey = WorkPriority.LOW.name)

        val encoded = WidgetSnapshotCodec.encode(
            TaskPulseWidgetState(
                isSignedIn = true,
                todayAgendaItems = listOf(highItem, mediumItem, lowItem)
            )
        )
        val decoded = WidgetSnapshotCodec.decode(encoded)
        assertEquals(WorkPriority.HIGH, decoded.todayAgendaItems[0].priority)
        assertEquals(WorkPriority.MEDIUM, decoded.todayAgendaItems[1].priority)
        assertEquals(WorkPriority.LOW, decoded.todayAgendaItems[2].priority)
    }

    @Test
    fun renderExpressiveArcGaugeBitmap_producesRequestedSizeAndDrawsPixels() {
        val bitmap = renderExpressiveArcGaugeBitmap(
            sizePx = 120,
            strokePx = 12f,
            progress = 0.67f,
            trackColorArgb = AndroidColor.argb(61, 0, 0, 0),
            activeColorArgb = AndroidColor.rgb(100, 80, 220),
            centerFillArgb = AndroidColor.rgb(100, 80, 220),
            centerCirclePx = 54f
        )
        assertEquals(120, bitmap.width)
        assertEquals(120, bitmap.height)
        // Center pixel sits inside the solid primary center circle.
        assertEquals(AndroidColor.rgb(100, 80, 220), bitmap.getPixel(60, 60))
        // Top-center pixel sits on the active 270° arc.
        assertEquals(AndroidColor.rgb(100, 80, 220), bitmap.getPixel(60, 7))
        // Bottom center is intentionally open (transparent) for the 270° arc.
        assertEquals(0, bitmap.getPixel(60, 113))
    }
}
