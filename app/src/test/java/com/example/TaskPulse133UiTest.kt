package com.example

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import com.example.data.Project
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.settings.AppPreferencesStore
import com.example.settings.UserPreferences
import com.example.ui.DashboardData
import com.example.ui.components.CollapsingTitleTopBar
import com.example.ui.components.FocusTaskWalletOverlay
import com.example.ui.components.FocusWalletHeroCard
import com.example.ui.components.computeCollapsingTitleTransform
import com.example.ui.screens.SettingsScreen
import com.example.ui.sheets.WorkItemDetailSheet
import com.example.ui.sheets.formatDetailScheduleLabel
import com.example.ui.theme.TaskPulseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TaskPulse133UiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun collapsingTitleTransform_scalesSmoothlyAndReservesTrailingActionsWidth() {
        val expanded = computeCollapsingTitleTransform(
            collapsedFraction = 0f,
            expandedFontSp = 40f,
            collapsedFontSp = 24f,
            expandedVisualWidthPx = 900f,
            collapsedVisualWidthPx = 500f
        )
        val mid = computeCollapsingTitleTransform(
            collapsedFraction = 0.5f,
            expandedFontSp = 40f,
            collapsedFontSp = 24f,
            expandedVisualWidthPx = 900f,
            collapsedVisualWidthPx = 500f
        )
        val collapsed = computeCollapsingTitleTransform(
            collapsedFraction = 1f,
            expandedFontSp = 40f,
            collapsedFontSp = 24f,
            expandedVisualWidthPx = 900f,
            collapsedVisualWidthPx = 500f
        )

        assertEquals(1.0f, expanded.scale, 0.001f)
        assertEquals(0.8f, mid.scale, 0.001f)
        assertEquals(0.6f, collapsed.scale, 0.001f)
        assertEquals(900f, expanded.visualWidthPx, 0.5f)
        assertTrue(mid.visualWidthPx < expanded.visualWidthPx)
        assertEquals(500f, collapsed.visualWidthPx, 0.5f)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h891dp-port")
    fun collapsingTitleTopBar_rendersSingleTitleNodeMidCollapse() {
        composeRule.setContent {
            TaskPulseTheme {
                val behavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
                LaunchedEffect(Unit) {
                    behavior.state.heightOffset = -30f
                }
                CollapsingTitleTopBar(
                    title = "Projects",
                    scrollBehavior = behavior
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText("Projects").assertCountEquals(1)
        composeRule.onNodeWithTag("collapsing_top_bar_title").assertIsDisplayed()
    }

    @Test
    fun formatDetailScheduleLabel_omitsScheduledPrefixWhenUnscheduled() {
        assertEquals(
            "Unscheduled • 55m",
            formatDetailScheduleLabel(startMillis = 0L, formattedWindow = "Unscheduled • 55m")
        )
        assertEquals(
            "Scheduled: Today, 2:00 PM • 55m",
            formatDetailScheduleLabel(startMillis = 1_800_000_000_000L, formattedWindow = "Today, 2:00 PM • 55m")
        )
    }

    @Test
    fun userPreferences_mediaPlayerDetailViewDefaultsFalseAndMapsTrue() {
        assertFalse(UserPreferences().mediaPlayerDetailView)
        assertFalse(AppPreferencesStore.mapPreferences(emptyPreferences()).mediaPlayerDetailView)
        val enabled = AppPreferencesStore.mapPreferences(
            preferencesOf(booleanPreferencesKey("media_player_detail_view") to true)
        )
        assertTrue(enabled.mediaPlayerDetailView)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h891dp-port")
    fun workItemDetailSheet_unscheduledItemOmitsRedundantScheduledPrefix() {
        val item = WorkItem(
            id = "w_unsched",
            title = "Prepare slides",
            scheduledStartMillis = 0L,
            pomodoroWorkMinutes = 25L,
            pomodoroWorkPeriods = 2L,
            pomodoroBreakMinutes = 5L,
            pomodoroBreakCount = 1L
        )
        composeRule.setContent {
            TaskPulseTheme {
                WorkItemDetailSheet(
                    item = item,
                    project = null,
                    nowMillis = 1_800_000_000_000L,
                    onDismiss = {},
                    onStartOrPause = {},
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

        composeRule.onNodeWithTag("detail_schedule_label")
            .assertIsDisplayed()
            .assertTextContains("Unscheduled • 55m")
        composeRule.onAllNodesWithText("Scheduled:", substring = true).assertCountEquals(0)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h891dp-port")
    fun workItemDetailSheet_mediaPlayerViewShowsCardAndWiresControls() {
        val project = Project(id = "p1", name = "Study")
        val work1 = WorkItem(
            id = "w1",
            projectId = "p1",
            title = "Finish lab write-up",
            status = WorkStatus.PAUSED.name,
            pomodoroWorkPeriods = 2L,
            pomodoroBreakCount = 1L,
            pomodoroPhase = "WORK",
            currentPeriodIndex = 1L
        )
        val break1 = work1.copy(id = "w2", pomodoroPhase = "BREAK", currentPeriodIndex = 1L)
        var toggled = 0
        var rewound = 0
        var advanced = 0

        composeRule.setContent {
            TaskPulseTheme {
                WorkItemDetailSheet(
                    item = work1,
                    project = project,
                    nowMillis = 1_800_000_000_000L,
                    onDismiss = {},
                    onStartOrPause = { toggled++ },
                    onRewindPhase = { rewound++ },
                    onAdvancePhase = { advanced++ },
                    onComplete = {},
                    onReopen = {},
                    onUpdateProgress = {},
                    onEdit = {},
                    onDelete = {},
                    mediaPlayerDetailView = true,
                    walletCandidates = listOf(work1, break1)
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("detail_media_player_card").assertIsDisplayed()
        composeRule.onNodeWithTag("detail_player_bars_tray").assertIsDisplayed()
        composeRule.onNodeWithTag("detail_previous_period_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("detail_media_play_pause_button").assertIsEnabled().performClick()
        composeRule.onNodeWithTag("detail_media_next_button").assertIsEnabled().performClick()
        assertEquals(1, toggled)
        assertEquals(1, advanced)
        assertEquals(0, rewound)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h891dp-port")
    fun workItemDetailSheet_mediaPlayerViewEnablesRewindOnBreak() {
        val break1 = WorkItem(
            id = "w2",
            title = "Review notes",
            status = WorkStatus.PAUSED.name,
            pomodoroWorkPeriods = 2L,
            pomodoroBreakCount = 1L,
            pomodoroPhase = "BREAK",
            currentPeriodIndex = 1L
        )
        var rewound = 0

        composeRule.setContent {
            TaskPulseTheme {
                WorkItemDetailSheet(
                    item = break1,
                    project = null,
                    nowMillis = 1_800_000_000_000L,
                    onDismiss = {},
                    onStartOrPause = {},
                    onRewindPhase = { rewound++ },
                    onAdvancePhase = {},
                    onComplete = {},
                    onReopen = {},
                    onUpdateProgress = {},
                    onEdit = {},
                    onDelete = {},
                    mediaPlayerDetailView = true
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("detail_previous_period_button").assertIsEnabled().performClick()
        assertEquals(1, rewound)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h891dp-port")
    fun focusWalletHeroCard_tucksPeekingStackBehindHeroAndShowsTray() {
        val item1 = WorkItem(id = "w1", title = "DataCamp Extra Credit", status = WorkStatus.TODO.name)
        val item2 = WorkItem(id = "w2", title = "Email support", status = WorkStatus.TODO.name)
        val item3 = WorkItem(id = "w3", title = "Read paper", status = WorkStatus.TODO.name)
        val data = DashboardData(
            projects = emptyList(),
            workItems = listOf(item1, item2, item3),
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = null
        )

        composeRule.setContent {
            TaskPulseTheme {
                FocusWalletHeroCard(
                    item = item1,
                    project = null,
                    focusCandidates = listOf(item1, item2, item3),
                    data = data,
                    nowMillis = 1_800_000_000_000L,
                    isActiveOrPaused = false,
                    showSwitcherTrigger = true,
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = true,
                    isAndroid16OrAbove = false,
                    compactMode = false,
                    onTogglePauseResume = {},
                    onAdvancePhase = {},
                    onComplete = {},
                    onRequestNotificationPermission = {},
                    onOpenLiveUpdateSettings = {},
                    onInspectItem = {},
                    onOpenSwitcher = {}
                )
            }
        }
        composeRule.waitForIdle()

        val trayNode = composeRule.onNodeWithTag("hero_pomodoro_bars_tray", useUnmergedTree = true)
        val trayBounds = trayNode.getUnclippedBoundsInRoot()
        val heroBounds = composeRule.onNodeWithTag("idle_focus_hero_card").getUnclippedBoundsInRoot()
        val peekBounds = composeRule.onNodeWithTag("focus_switch_task_button").getUnclippedBoundsInRoot()
        trayNode.assertIsDisplayed()
        assertTrue(
            "Expected tray width/height > 0, got $trayBounds (hero=$heroBounds, peek=$peekBounds)",
            (trayBounds.right - trayBounds.left).value > 0f && (trayBounds.bottom - trayBounds.top).value > 0f
        )
        assertTrue(
            "Expected peeking stack top (${peekBounds.top}) to tuck behind hero bottom (${heroBounds.bottom})",
            peekBounds.top < heroBounds.bottom
        )
    }

    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h640dp-port")
    fun focusTaskWalletOverlay_usesSiblingBackdropAndAllowsScrollAfterTap() {
        val candidates = (1..6).map { i ->
            WorkItem(id = "w$i", title = "Task number $i", notes = "Notes for task $i", status = WorkStatus.TODO.name)
        }
        val data = DashboardData(
            projects = emptyList(),
            workItems = candidates,
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = null
        )
        var selectedId: String? = null

        composeRule.setContent {
            TaskPulseTheme {
                FocusTaskWalletOverlay(
                    candidates = candidates,
                    selectedId = "w1",
                    data = data,
                    nowMillis = 1_800_000_000_000L,
                    onSelectCandidate = { selectedId = it.id },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("focus_wallet_backdrop").assertExists()
        composeRule.onNodeWithTag("focus_candidate_w4").performClick()
        composeRule.onNodeWithTag("focus_wallet_scroll_container").performTouchInput { swipeUp() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("focus_wallet_detail_panel").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Notes for task 4").assertIsDisplayed()
        composeRule.onNodeWithTag("focus_wallet_confirm_button").performClick()
        assertEquals("w4", selectedId)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w900dp-h800dp-land")
    fun settingsScreen_appearanceExposesMediaPlayerToggle() {
        var toggledTo: Boolean? = null
        composeRule.setContent {
            TaskPulseTheme {
                SettingsScreen(
                    userDisplayName = "Test",
                    userEmail = "test@example.com",
                    userPhotoUrl = null,
                    preferences = UserPreferences(mediaPlayerDetailView = false),
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = true,
                    onClose = {},
                    onSetDefaultWorkMinutes = {},
                    onSetDefaultBreakMinutes = {},
                    onSetDefaultWorkPeriods = {},
                    onResetFocusDefaults = {},
                    onSetHapticsEnabled = {},
                    onSetSmartCaptureAiEnabled = {},
                    onSetLiveUpdateAlertsEnabled = {},
                    onSetMediaPlayerDetailView = { toggledTo = it },
                    onRequestNotificationPermission = {},
                    onOpenLiveUpdateSettings = {},
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_media_player_detail_switch").performScrollTo().performClick()
        assertEquals(true, toggledTo)
    }
}
