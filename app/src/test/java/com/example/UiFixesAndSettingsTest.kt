package com.example

import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.unit.dp
import com.example.data.PomodoroSlot
import com.example.data.PomodoroSlotState
import com.example.data.Project
import com.example.data.ProjectColor
import com.example.data.ProjectIcon
import com.example.data.ProjectWithStats
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.liveupdates.WorkSessionNotificationHelper
import com.example.nlp.AiCoreDiagnosticInfo
import com.example.nlp.AiCoreSupportStatus
import com.example.nlp.AiCoreTaskEnhancer
import com.example.settings.AppFontSizePreset
import com.example.settings.AppThemeMode
import com.example.settings.UiDensityMode
import com.example.settings.UserPreferences
import com.example.shared.NlpParseSource
import com.example.shared.NlpParsedTask
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import java.util.Calendar
import com.example.ui.DashboardData
import com.example.ui.computeFocusAdaptiveMetrics
import com.example.ui.components.WorkItemExpressiveCard
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.stepScheduleMonthMillis
import com.example.ui.screens.stepScheduleWeekMillis
import com.example.ui.sheets.ProjectEditorSheet
import com.example.ui.sheets.QuickCaptureFlyoutContent
import com.example.ui.sheets.WorkItemEditorSheet
import com.example.ui.theme.CardGroupPosition
import com.example.ui.theme.ExpressiveDarkColorScheme
import com.example.ui.theme.TaskPulseTheme
import com.example.ui.theme.cardShapeForGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UiFixesAndSettingsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun adaptiveLayout_remainsStableWhenImeShrinksHeight() {
        // Phone portrait: even when soft keyboard shrinks height, stays single-pane portrait
        val phonePortraitIme = computeFocusAdaptiveMetrics(
            containerMaxWidthDp = 411,
            windowWidthAtLeastExpanded = false,
            windowHeightAtLeastMedium = false,
            screenHeightDp = 420,
            orientation = Configuration.ORIENTATION_PORTRAIT,
            smallestScreenWidthDp = 411
        )
        assertFalse(phonePortraitIme.isTabletSplit)
        assertFalse(phonePortraitIme.isPhoneLandscape)

        // Tablet landscape with IME visible: keeps tablet split active
        val tabletLandscapeIme = computeFocusAdaptiveMetrics(
            containerMaxWidthDp = 1100,
            windowWidthAtLeastExpanded = true,
            windowHeightAtLeastMedium = false,
            screenHeightDp = 380,
            orientation = Configuration.ORIENTATION_LANDSCAPE,
            smallestScreenWidthDp = 800
        )
        assertTrue(tabletLandscapeIme.isTabletSplit)
        assertFalse(tabletLandscapeIme.isPhoneLandscape)

        // Phone landscape: enables compact horizontal split
        val phoneLandscape = computeFocusAdaptiveMetrics(
            containerMaxWidthDp = 780,
            windowWidthAtLeastExpanded = false,
            windowHeightAtLeastMedium = false,
            screenHeightDp = 390,
            orientation = Configuration.ORIENTATION_LANDSCAPE,
            smallestScreenWidthDp = 411
        )
        assertFalse(phoneLandscape.isTabletSplit)
        assertTrue(phoneLandscape.isPhoneLandscape)
    }

    @Test
    fun notificationProgressPalette_producesOpaqueDistinctMaterialTones() {
        val palette = WorkSessionNotificationHelper.segmentPaletteFromColorScheme(ExpressiveDarkColorScheme)

        val workActive = WorkSessionNotificationHelper.segmentColorForSlot(
            PomodoroSlot(isBreak = false, index = 1, durationMinutes = 25L, state = PomodoroSlotState.ACTIVE),
            palette
        )
        val workCompleted = WorkSessionNotificationHelper.segmentColorForSlot(
            PomodoroSlot(isBreak = false, index = 1, durationMinutes = 25L, state = PomodoroSlotState.COMPLETED),
            palette
        )
        val workUpcoming = WorkSessionNotificationHelper.segmentColorForSlot(
            PomodoroSlot(isBreak = false, index = 2, durationMinutes = 25L, state = PomodoroSlotState.UPCOMING),
            palette
        )
        val breakActive = WorkSessionNotificationHelper.segmentColorForSlot(
            PomodoroSlot(isBreak = true, index = 1, durationMinutes = 5L, state = PomodoroSlotState.ACTIVE),
            palette
        )
        val breakUpcoming = WorkSessionNotificationHelper.segmentColorForSlot(
            PomodoroSlot(isBreak = true, index = 1, durationMinutes = 5L, state = PomodoroSlotState.UPCOMING),
            palette
        )

        listOf(workActive, workCompleted, workUpcoming, breakActive, breakUpcoming).forEach { color ->
            assertEquals(0xFF, AndroidColor.alpha(color))
        }
        assertNotEquals(workActive, workUpcoming)
        assertNotEquals(workActive, breakActive)
        assertNotEquals(breakActive, breakUpcoming)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun quickCaptureCard_hidesShowcaseJargonShowsHorizontalChipsAndClearsFocusOnEscape() {
        val now = 1_796_000_000_000L
        val mathProject = Project(
            id = "math_1",
            name = "Math Class",
            colorKey = ProjectColor.CORAL.name,
            iconKey = ProjectIcon.CLASS.name
        )
        val data = DashboardData(
            projects = listOf(mathProject),
            workItems = emptyList(),
            projectsWithStats = listOf(
                ProjectWithStats(mathProject, emptyList(), 0, 0, 0L, 0L, 0f)
            ),
            activeRunningItem = null,
            pausedItem = null
        )
        var capturedNotes = ""
        var capturedProjectId: String? = null

        composeRule.setContent {
            TaskPulseTheme {
                QuickCaptureFlyoutContent(
                    data = data,
                    nowMillis = now,
                    autoFocus = false,
                    smartCaptureAiEnabled = false,
                    onQuickCreate = { parsed, notes ->
                        capturedProjectId = parsed.matchedProjectId
                        capturedNotes = notes
                    },
                    onRefine = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Always-visible chip strip renders even before typing
        composeRule.onNodeWithTag("quick_capture_chips_row").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_capture_date_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_capture_priority_chip").assertIsDisplayed()

        // Tapping '+' toggles optional description field
        composeRule.onNodeWithTag("quick_capture_notes_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_capture_notes_input").performTextInput("Chapter 4 slides")

        val input = composeRule.onNodeWithTag("quick_capture_input")
        input.performClick()
        input.performTextInput("Review deck #mat")
        composeRule.waitForIdle()

        // Typing '#' displays anchored project suggestion popup & picking assigns project
        composeRule.onNodeWithTag("hashtag_option_math_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_capture_project_chip").assertTextContains("#Math Class")

        composeRule.onNodeWithTag("quick_capture_add_button").performClick()
        composeRule.waitForIdle()
        assertEquals("math_1", capturedProjectId)
        assertEquals("Chapter 4 slides", capturedNotes)
    }

    @Test
    fun projectEditorSheet_displaysAllBadgeIconChipsWithoutTruncation() {
        composeRule.setContent {
            TaskPulseTheme {
                ProjectEditorSheet(
                    existingProject = null,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("project_badge_icon_flow")
            .performScrollTo()
            .assertIsDisplayed()
        ProjectIcon.entries.forEach { icon ->
            composeRule.onNodeWithTag("project_icon_${icon.name}")
                .performScrollTo()
                .assertIsDisplayed()
            composeRule.onNodeWithText(icon.label).assertIsDisplayed()
        }
    }

    @Test
    fun projectsScreen_rendersAddWorkItemToTheLeftOfDeadlineBadge() {
        val now = 1_796_000_000_000L
        val project = Project(
            id = "proj_math",
            name = "Math Class",
            colorKey = ProjectColor.MINT.name,
            iconKey = ProjectIcon.CLASS.name,
            deadlineMillis = now + 72L * 3_600_000L
        )
        val data = DashboardData(
            projects = listOf(project),
            workItems = emptyList(),
            projectsWithStats = listOf(
                ProjectWithStats(project, emptyList(), 0, 0, 0L, 0L, 0f)
            ),
            activeRunningItem = null,
            pausedItem = null
        )

        composeRule.setContent {
            TaskPulseTheme {
                ProjectsScreen(
                    data = data,
                    nowMillis = now,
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
                    onDeleteItem = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Tap project card on compact phone layout to open Project Detail view
        composeRule.onNodeWithTag("project_card_proj_math").performClick()
        composeRule.waitForIdle()

        val addButtonBounds = composeRule.onNodeWithTag("add_item_in_project_button").getBoundsInRoot()
        val deadlineBounds = composeRule.onNodeWithTag("project_detail_deadline_badge").getBoundsInRoot()
        assertTrue(
            "Expected Add Work Item button (${addButtonBounds.left}) to appear left of deadline badge (${deadlineBounds.left})",
            addButtonBounds.left < deadlineBounds.left
        )
    }

    @Test
    fun settingsScreen_navigatesSubpagesChecksAiCoreUpdatesPrefsAndSignsOut() {
        var currentPrefs by mutableStateOf(UserPreferences())
        var signedOut = false
        var recheckCount = 0

        composeRule.setContent {
            TaskPulseTheme {
                SettingsScreen(
                    userDisplayName = "Uzair",
                    userEmail = "uzair@example.com",
                    preferences = currentPrefs,
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = false,
                    onClose = {},
                    onSetDefaultWorkMinutes = { currentPrefs = currentPrefs.copy(defaultWorkMinutes = it) },
                    onSetDefaultBreakMinutes = { currentPrefs = currentPrefs.copy(defaultBreakMinutes = it) },
                    onSetDefaultWorkPeriods = { currentPrefs = currentPrefs.copy(defaultWorkPeriods = it) },
                    onResetFocusDefaults = {
                        currentPrefs = currentPrefs.copy(
                            defaultWorkMinutes = 25,
                            defaultBreakMinutes = 5,
                            defaultWorkPeriods = 2
                        )
                    },
                    onSetHapticsEnabled = { currentPrefs = currentPrefs.copy(hapticsEnabled = it) },
                    onSetSmartCaptureAiEnabled = { currentPrefs = currentPrefs.copy(smartCaptureAiEnabled = it) },
                    onSetLiveUpdateAlertsEnabled = { currentPrefs = currentPrefs.copy(liveUpdateAlertsEnabled = it) },
                    onRequestNotificationPermission = {},
                    onOpenLiveUpdateSettings = {},
                    onSignOut = { signedOut = true },
                    checkAiCoreSupport = {
                        recheckCount++
                        AiCoreDiagnosticInfo(
                            status = AiCoreSupportStatus.AVAILABLE,
                            headline = "Android AICore Ready",
                            summary = "Gemini Nano detected on device.",
                            deviceModel = "Pixel 9",
                            androidVersionLabel = "Android 16 (API 36)"
                        )
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Main 5-category phone Settings hub visible
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_appearance").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_focus").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_live_updates").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_category_smart_capture"))
        composeRule.onNodeWithTag("settings_category_smart_capture").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_category_account"))
        composeRule.onNodeWithTag("settings_category_account").assertIsDisplayed()

        // Navigate into Smart Capture & AI category (inline AICore status + two-part suggestions toggles)
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_category_smart_capture"))
        composeRule.onNodeWithTag("settings_category_smart_capture").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_workload_suggestions_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_aicore_suggestions_switch").assertIsEnabled()

        composeRule.onNodeWithTag("settings_detail_list").performScrollToNode(hasTestTag("aicore_status_card"))
        composeRule.onNodeWithTag("aicore_status_card").assertIsDisplayed()
        composeRule.onNodeWithText("Android AICore Ready").assertIsDisplayed()
        composeRule.onNodeWithText("Ready").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_list").performScrollToNode(hasText("Pixel 9"))
        composeRule.onNodeWithText("Pixel 9").assertIsDisplayed()

        composeRule.onNodeWithTag("settings_detail_list").performScrollToNode(hasTestTag("recheck_aicore_button"))
        composeRule.onNodeWithTag("recheck_aicore_button").performClick()
        composeRule.waitForIdle()
        assertTrue(recheckCount >= 2)

        // Back to Settings hub
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()

        // Navigate into Focus & Scheduling category and tweak work minutes
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_category_focus"))
        composeRule.onNodeWithTag("settings_category_focus").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("work_minutes_plus").performClick()
        assertEquals(30, currentPrefs.defaultWorkMinutes)
        composeRule.onNodeWithTag("settings_detail_list").performScrollToNode(hasTestTag("reset_focus_defaults_button"))
        composeRule.onNodeWithTag("reset_focus_defaults_button").performClick()
        assertEquals(25, currentPrefs.defaultWorkMinutes)

        // Back to Settings hub and navigate into Account & Sync -> sign out
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_category_account"))
        composeRule.onNodeWithTag("settings_category_account").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sign_out_button").performClick()
        assertTrue(signedOut)
    }

    @Test
    fun todayScreen_togglesOverdueVisibilityAndExcludesArchivedItems() {
        val now = 1_796_000_000_000L
        val activeProj = Project(id = "p_act", name = "Active")
        val archivedProj = Project(id = "p_arch", name = "Old Archive", archived = true)
        val overdueTask = WorkItem(
            id = "w_over",
            projectId = "p_act",
            title = "Overdue Writeup",
            scheduledStartMillis = now - 2L * 86_400_000L,
            status = WorkStatus.TODO.name
        )
        val todayTask = WorkItem(
            id = "w_today",
            projectId = "p_act",
            title = "Today Review",
            scheduledStartMillis = now,
            status = WorkStatus.TODO.name
        )
        val archivedTask = WorkItem(
            id = "w_arch",
            projectId = "p_arch",
            title = "Secret Archived Task",
            scheduledStartMillis = now,
            status = WorkStatus.TODO.name
        )
        val data = DashboardData(
            projects = listOf(activeProj),
            workItems = listOf(overdueTask, todayTask),
            projectsWithStats = listOf(ProjectWithStats(activeProj, listOf(overdueTask, todayTask), 2, 0, 0L, 0L, 0f)),
            activeRunningItem = null,
            pausedItem = null,
            archivedProjects = listOf(archivedProj),
            archivedWorkItems = listOf(archivedTask),
            archivedProjectsWithStats = listOf(ProjectWithStats(archivedProj, listOf(archivedTask), 1, 0, 0L, 0L, 0f))
        )

        var hideOverdue by mutableStateOf(false)
        composeRule.setContent {
            TaskPulseTheme {
                TodayScreen(
                    data = data,
                    nowMillis = now,
                    hideOverdue = hideOverdue,
                    onSetHideOverdue = { hideOverdue = it },
                    onStartOrPauseItem = {},
                    onAdvancePhase = {},
                    onCompleteItem = {},
                    onInspectItem = {},
                    onEditItem = {},
                    onPostponeItem = {},
                    onDuplicateItem = {},
                    onDeleteItem = {},
                    onCreateWorkItem = {},
                    onOpenQuickCapture = {},
                    aiCoreSuggestionsEnabled = false
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("today_workload_briefing_card").assertIsDisplayed()
        composeRule.onNodeWithText("Secret Archived Task").assertDoesNotExist()

        composeRule.onNodeWithTag("today_list").performScrollToNode(hasText("Overdue Writeup"))
        composeRule.onNodeWithText("Overdue Writeup").assertIsDisplayed()

        composeRule.onNodeWithTag("today_list").performScrollToNode(hasText("Today Review"))
        composeRule.onNodeWithText("Today Review").assertIsDisplayed()

        composeRule.onNodeWithTag("today_list").performScrollToNode(hasTestTag("today_toggle_overdue_button"))
        composeRule.onNodeWithTag("today_toggle_overdue_button").performClick()
        composeRule.waitForIdle()

        assertTrue(hideOverdue)
        composeRule.onNodeWithText("Overdue Writeup").assertDoesNotExist()
        composeRule.onNodeWithTag("today_list").performScrollToNode(hasText("Today Review"))
        composeRule.onNodeWithText("Today Review").assertIsDisplayed()
    }

    @Test
    fun projectsScreen_showsArchivedEntryCompletedArchiveCtaAndReadOnlyArchiveList() {
        val now = 1_796_000_000_000L
        val completedProj = Project(id = "p_done", name = "Sprint One")
        val doneItem = WorkItem(
            id = "w_done",
            projectId = "p_done",
            title = "Ship Release",
            status = WorkStatus.DONE.name
        )
        val archivedProj = Project(id = "p_arch", name = "Past Launch", archived = true)
        val archivedItem = WorkItem(
            id = "w_arch",
            projectId = "p_arch",
            title = "Archived Note",
            status = WorkStatus.DONE.name
        )
        val data = DashboardData(
            projects = listOf(completedProj),
            workItems = listOf(doneItem),
            projectsWithStats = listOf(ProjectWithStats(completedProj, listOf(doneItem), 1, 1, 0L, 0L, 1f)),
            activeRunningItem = null,
            pausedItem = null,
            archivedProjects = listOf(archivedProj),
            archivedWorkItems = listOf(archivedItem),
            archivedProjectsWithStats = listOf(ProjectWithStats(archivedProj, listOf(archivedItem), 1, 1, 0L, 0L, 1f))
        )

        var archivedClicked: Project? = null
        var unarchivedClicked: Project? = null
        composeRule.setContent {
            TaskPulseTheme {
                ProjectsScreen(
                    data = data,
                    nowMillis = now,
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
                    onArchiveProject = { archivedClicked = it },
                    onUnarchiveProject = { unarchivedClicked = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("archived_projects_entry").assertIsDisplayed()
        composeRule.onNodeWithTag("projects_list").performScrollToNode(hasTestTag("archive_project_button_p_done"))
        composeRule.onNodeWithTag("archive_project_button_p_done").assertIsDisplayed().performClick()
        assertEquals("p_done", archivedClicked?.id)

        composeRule.onNodeWithTag("projects_list").performScrollToNode(hasTestTag("archived_projects_entry"))
        composeRule.onNodeWithTag("archived_projects_entry").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Past Launch").assertIsDisplayed()
        composeRule.onNodeWithTag("unarchive_project_button_p_arch").performClick()
        assertEquals("p_arch", unarchivedClicked?.id)
    }

    @Test
    fun projectEditorSheet_displaysLiveCharacterCounter() {
        composeRule.setContent {
            TaskPulseTheme {
                ProjectEditorSheet(
                    existingProject = null,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("project_name_counter", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("0 / 60", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("project_name_input").performTextInput("Thesis")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("6 / 60", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun appearanceSettings_defaultsToSystemRelaxedMediumAndDisconnectedAndUpdatesAllControls() {
        var currentPrefs = UserPreferences()
        assertEquals(AppThemeMode.SYSTEM, currentPrefs.themeMode)
        assertEquals(UiDensityMode.RELAXED, currentPrefs.spacingDensity)
        assertEquals(AppFontSizePreset.MEDIUM, currentPrefs.fontSizePreset)
        assertTrue(currentPrefs.groupedListCards)

        composeRule.setContent {
            TaskPulseTheme(
                densityMode = currentPrefs.spacingDensity,
                fontSizePreset = currentPrefs.fontSizePreset,
                connectedListCards = currentPrefs.groupedListCards
            ) {
                SettingsScreen(
                    userDisplayName = "Uzair",
                    userEmail = "uzair@example.com",
                    preferences = currentPrefs,
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = false,
                    onClose = {},
                    onSetDefaultWorkMinutes = {},
                    onSetDefaultBreakMinutes = {},
                    onSetDefaultWorkPeriods = {},
                    onResetFocusDefaults = {},
                    onSetHapticsEnabled = {},
                    onSetSmartCaptureAiEnabled = {},
                    onSetLiveUpdateAlertsEnabled = {},
                    onSetThemeMode = { currentPrefs = currentPrefs.copy(themeMode = it) },
                    onSetSpacingDensity = { currentPrefs = currentPrefs.copy(spacingDensity = it) },
                    onSetGroupedListCards = { currentPrefs = currentPrefs.copy(groupedListCards = it) },
                    onSetFontSizePreset = { currentPrefs = currentPrefs.copy(fontSizePreset = it) },
                    onRequestNotificationPermission = {},
                    onOpenLiveUpdateSettings = {},
                    onSignOut = {},
                    checkAiCoreSupport = {
                        AiCoreDiagnosticInfo(
                            status = AiCoreSupportStatus.UNAVAILABLE,
                            headline = "Unavailable",
                            summary = "Test",
                            deviceModel = "Test",
                            androidVersionLabel = "Android 16"
                        )
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_category_appearance").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_theme_light").performScrollTo().performClick()
        assertEquals(AppThemeMode.LIGHT, currentPrefs.themeMode)

        composeRule.onNodeWithTag("settings_font_size_small").performScrollTo().performClick()
        assertEquals(AppFontSizePreset.SMALL, currentPrefs.fontSizePreset)

        composeRule.onNodeWithTag("settings_font_size_large").performScrollTo().performClick()
        assertEquals(AppFontSizePreset.LARGE, currentPrefs.fontSizePreset)

        composeRule.onNodeWithTag("settings_density_compact").performScrollTo().performClick()
        assertEquals(UiDensityMode.COMPACT, currentPrefs.spacingDensity)

        composeRule.onNodeWithTag("settings_connected_cards_switch").performScrollTo().performClick()
        assertFalse(currentPrefs.groupedListCards)
    }

    @Test
    fun cardShapeForGroup_producesSemiConnectedCornersWhenEnabled() {
        assertEquals(CardGroupPosition.SINGLE, CardGroupPosition.forIndex(0, 1))
        assertEquals(CardGroupPosition.TOP, CardGroupPosition.forIndex(0, 3))
        assertEquals(CardGroupPosition.MIDDLE, CardGroupPosition.forIndex(1, 3))
        assertEquals(CardGroupPosition.BOTTOM, CardGroupPosition.forIndex(2, 3))

        val topConnected = cardShapeForGroup(CardGroupPosition.TOP, connected = true, standardCornerRadius = 26.dp)
        val midConnected = cardShapeForGroup(CardGroupPosition.MIDDLE, connected = true, standardCornerRadius = 26.dp)
        val botConnected = cardShapeForGroup(CardGroupPosition.BOTTOM, connected = true, standardCornerRadius = 26.dp)
        val disconnected = cardShapeForGroup(CardGroupPosition.TOP, connected = false, standardCornerRadius = 26.dp)

        assertNotEquals(topConnected, midConnected)
        assertNotEquals(midConnected, botConnected)
        assertNotEquals(topConnected, disconnected)
    }

    @Test
    fun quickCaptureCard_showsLiveCharCounterAndBlocksSubmitOver100Chars() {
        val now = 1_796_000_000_000L
        val data = DashboardData(
            projects = emptyList(),
            workItems = emptyList(),
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = null
        )
        var createdTitle: String? = null

        composeRule.setContent {
            TaskPulseTheme {
                QuickCaptureFlyoutContent(
                    data = data,
                    nowMillis = now,
                    autoFocus = false,
                    smartCaptureAiEnabled = false,
                    onQuickCreate = { parsed, _ -> createdTitle = parsed.title },
                    onRefine = {}
                )
            }
        }
        composeRule.waitForIdle()

        val input = composeRule.onNodeWithTag("quick_capture_input")
        input.performClick()
        input.performTextInput("Hello")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("quick_capture_char_counter", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("5 / 100", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("quick_capture_add_button").assertIsEnabled()

        val extra100 = "x".repeat(100)
        input.performTextInput(extra100)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("105 / 100", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("quick_capture_add_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("quick_capture_add_button").performClick()
        assertEquals(null, createdTitle)
    }

    @Test
    fun scheduleDateStepping_movesByWeekAndMonthAndClampsWithinHorizon() {
        val startOfToday = SharedTimeFormatting.startOfDayOffsetMillis(0, 1_796_000_000_000L)
        val horizonEnd = SharedTimeFormatting.startOfDayOffsetMillis(729, startOfToday)

        val nextWeek = stepScheduleWeekMillis(startOfToday, +1, startOfToday, horizonEnd)
        assertEquals(SharedTimeFormatting.startOfDayOffsetMillis(7, startOfToday), nextWeek)

        val clampedPastWeek = stepScheduleWeekMillis(startOfToday, -1, startOfToday, horizonEnd)
        assertEquals(startOfToday, clampedPastWeek)

        val month0 = com.example.ui.screens.monthStartMillisFor(startOfToday)
        val month1 = stepScheduleMonthMillis(month0, +1, startOfToday, horizonEnd)
        assertTrue(month1 > month0)
        val monthBack = stepScheduleMonthMillis(month1, -1, startOfToday, horizonEnd)
        assertEquals(month0, monthBack)
    }

    @Test
    fun workItemEditorSheet_tapToTypeRecurrenceIntervalStaysFocusedAndUpdatesCount() {
        val now = 1_796_000_000_000L
        composeRule.setContent {
            TaskPulseTheme {
                WorkItemEditorSheet(
                    projects = emptyList(),
                    existingItem = null,
                    defaultProjectId = null,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("repeat_mode_interval_days").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("stepper_value_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        val numericInput = composeRule.onNodeWithTag("stepper_numeric_input")
        numericInput.assertIsDisplayed()
        numericInput.assertIsFocused()
        numericInput.performTextInput("14")
        composeRule.waitForIdle()
        numericInput.assertTextContains("14")
    }

    @Test
    fun aiCoreTaskEnhancer_mergeAiJsonAppliesRefinedTitleAndComputedDate() {
        val offline = NlpParsedTask(
            rawInput = "Messy fallback note",
            title = "Messy fallback note"
        )
        val merged = AiCoreTaskEnhancer.mergeAiJson(
            rawJson = """{"title":"Ping Sally about gym membership","priority":"HIGH","scheduleDate":"2026-12-16","scheduleTime":"10:30"}""",
            offline = offline,
            projects = emptyList()
        )

        assertEquals(NlpParseSource.AICORE, merged.source)
        assertEquals("Ping Sally about gym membership", merged.title)
        assertEquals("HIGH", merged.priority)
        assertTrue(merged.scheduleHasTime)
        assertTrue(merged.scheduledStartMillis > 0L)
    }

    @Test
    fun workItemEditorSheet_sequentialDigitTypingDoesNotReselectFirstDigit() {
        composeRule.setContent {
            TaskPulseTheme {
                WorkItemEditorSheet(
                    projects = emptyList(),
                    existingItem = null,
                    defaultProjectId = null,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("repeat_mode_interval_days").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("stepper_value_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        val numericInput = composeRule.onNodeWithTag("stepper_numeric_input")
        numericInput.assertIsDisplayed()
        numericInput.assertIsFocused()

        numericInput.performTextInput("2")
        composeRule.waitForIdle()
        numericInput.performTextInput("0")
        composeRule.waitForIdle()

        numericInput.assertTextContains("20")
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun quickCaptureCard_physicalEnterKeySubmitsTaskWithoutManualButtonTap() {
        val now = 1_796_000_000_000L
        val data = DashboardData(
            projects = emptyList(),
            workItems = emptyList(),
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = null
        )
        var createdTitle: String? = null

        composeRule.setContent {
            TaskPulseTheme {
                QuickCaptureFlyoutContent(
                    data = data,
                    nowMillis = now,
                    autoFocus = false,
                    smartCaptureAiEnabled = false,
                    onQuickCreate = { parsed, _ -> createdTitle = parsed.title },
                    onRefine = {}
                )
            }
        }
        composeRule.waitForIdle()

        val input = composeRule.onNodeWithTag("quick_capture_input")
        input.performClick()
        input.performTextInput("Ship sprint demo")
        composeRule.waitForIdle()

        input.performKeyInput { pressKey(Key.Enter) }
        composeRule.waitForIdle()

        assertEquals("Ship sprint demo", createdTitle)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1000dp-h700dp-land")
    fun searchScreen_tabletStaggeredGridStacksCardsCleanlyWithoutOverlap() {
        val now = 1_796_000_000_000L
        val tallItem = WorkItem(
            id = "w1",
            title = "Very long multi-line task title that wraps across two lines on tablet cards",
            scheduledStartMillis = now + 3_600_000L,
            deadlineMillis = now + 86_400_000L,
            priority = "HIGH"
        )
        val shortItem = WorkItem(
            id = "w2",
            title = "Short task",
            priority = "LOW"
        )
        val thirdItem = WorkItem(
            id = "w3",
            title = "Another task title that should sit cleanly below without overlap",
            scheduledStartMillis = now + 7_200_000L
        )
        val fourthItem = WorkItem(
            id = "w4",
            title = "Fourth card below tall item",
            deadlineMillis = now + 172_800_000L
        )
        val data = DashboardData(
            projects = emptyList(),
            workItems = listOf(tallItem, shortItem, thirdItem, fourthItem),
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = null
        )

        composeRule.setContent {
            TaskPulseTheme {
                SearchScreen(
                    data = data,
                    nowMillis = now,
                    onStartOrPauseItem = {},
                    onAdvancePhase = {},
                    onCompleteItem = {},
                    onReopenItem = {},
                    onInspectItem = {},
                    onEditItem = {},
                    onPostponeItem = {},
                    onDuplicateItem = {},
                    onDeleteItem = {},
                    onCreateWorkItem = {}
                )
            }
        }
        composeRule.waitForIdle()

        val bounds1 = composeRule.onNodeWithTag("work_item_card_w1").getBoundsInRoot()
        val bounds2 = composeRule.onNodeWithTag("work_item_card_w2").getBoundsInRoot()
        val bounds3 = composeRule.onNodeWithTag("work_item_card_w3").getBoundsInRoot()
        val bounds4 = composeRule.onNodeWithTag("work_item_card_w4").getBoundsInRoot()

        val cards = listOf(bounds1, bounds2, bounds3, bounds4)
        // Verify two columns exist and cards in the same column never overlap vertically
        val leftCol = cards.filter { kotlin.math.abs((it.left - bounds1.left).value) < 10f }.sortedBy { it.top }
        val rightCol = cards.filter { kotlin.math.abs((it.left - bounds2.left).value) < 10f }.sortedBy { it.top }
        assertTrue("Expected cards distributed across two columns", leftCol.isNotEmpty() && rightCol.isNotEmpty())
        for (col in listOf(leftCol, rightCol)) {
            for (i in 0 until col.lastIndex) {
                assertTrue(
                    "Card ${i + 1} top (${col[i + 1].top}) should be strictly below card $i bottom (${col[i].bottom})",
                    col[i + 1].top > col[i].bottom
                )
            }
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1000dp-h700dp-land")
    fun scheduleScreen_tabletShowsOverdueAndUnscheduledInsteadOfBacklogBeyondTwoYears() {
        val now = 1_796_000_000_000L
        val overdue = WorkItem(
            id = "od1",
            title = "Missed Day 3",
            scheduledStartMillis = now - 3 * 86_400_000L,
            deadlineMillis = 0L
        )
        val unscheduled = WorkItem(
            id = "un1",
            title = "Someday Idea"
        )
        val data = DashboardData(
            projects = emptyList(),
            workItems = listOf(overdue, unscheduled),
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = null
        )

        composeRule.setContent {
            TaskPulseTheme {
                ScheduleScreen(
                    data = data,
                    nowMillis = now,
                    onStartOrPauseItem = {},
                    onAdvancePhase = {},
                    onCompleteItem = {},
                    onReopenItem = {},
                    onInspectItem = {},
                    onEditItem = {},
                    onPostponeItem = {},
                    onDuplicateItem = {},
                    onDeleteItem = {},
                    onAddWorkItem = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("schedule_tablet_split").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_attention_panel_header").assertIsDisplayed()
        composeRule.onNodeWithText("Overdue & Unscheduled").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Overdue (1)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Unscheduled (1)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Backlog & Beyond 2 Years").assertDoesNotExist()
    }

    @Test
    fun workItemExpressiveCard_showsExplicitOverdueBadgeWithoutDeadlineAndWhenPastDeadline() {
        val now = 1_796_000_000_000L
        val pastSchedNoDeadline = WorkItem(
            id = "past_sched",
            title = "Day 3 Past Schedule",
            scheduledStartMillis = now - 3 * 86_400_000L,
            deadlineMillis = 0L
        )
        val pastDeadline = WorkItem(
            id = "past_due",
            title = "Missed Deadline",
            deadlineMillis = now - 2 * 3_600_000L
        )
        val futureItem = WorkItem(
            id = "future_ok",
            title = "Tomorrow Task",
            scheduledStartMillis = now + 86_400_000L,
            deadlineMillis = 0L
        )

        composeRule.setContent {
            TaskPulseTheme {
                androidx.compose.foundation.layout.Column {
                    listOf(pastSchedNoDeadline, pastDeadline, futureItem).forEach { item ->
                        WorkItemExpressiveCard(
                            item = item,
                            project = null,
                            nowMillis = now,
                            onStartOrPause = {},
                            onToggleComplete = {},
                            onClick = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("overdue_badge_past_sched", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("overdue_badge_past_due", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("overdue_badge_future_ok", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun focusScreen_prefersRecentlyPausedAndSwitchesCandidates() {
        val now = 1_796_000_000_000L
        val finalsPaused = WorkItem(
            id = "finals",
            title = "Practice Math Final",
            status = WorkStatus.PAUSED.name,
            scheduledStartMillis = now,
            updatedAt = com.google.firebase.Timestamp(now / 1000L, 0)
        )
        val aocOverdue = WorkItem(
            id = "aoc2",
            title = "AOC Day 2",
            status = WorkStatus.TODO.name,
            deadlineMillis = now - 3 * 86_400_000L
        )
        val todaySecond = WorkItem(
            id = "cookies",
            title = "Bake Cookies",
            status = WorkStatus.TODO.name,
            deadlineMillis = now + 7_200_000L
        )
        val data = DashboardData(
            projects = emptyList(),
            workItems = listOf(aocOverdue, finalsPaused, todaySecond),
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = finalsPaused
        )
        var pickedFocusId: String? = null

        composeRule.setContent {
            TaskPulseTheme {
                com.example.ui.screens.FocusScreen(
                    data = data,
                    nowMillis = now,
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = false,
                    isAndroid16OrAbove = false,
                    selectedFocusItemId = pickedFocusId,
                    onSelectFocusItem = { pickedFocusId = it },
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

        composeRule.onNodeWithText("Practice Math Final").assertIsDisplayed()
        composeRule.onNodeWithTag("focus_switch_task_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("focus_candidate_switcher_list").assertIsDisplayed()
        composeRule.onNodeWithTag("focus_candidate_cookies").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(null, pickedFocusId)
        composeRule.onNodeWithTag("focus_wallet_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals("cookies", pickedFocusId)
    }

    @Test
    fun workItemDetailSheet_projectBadgeNavigatesToProject() {
        val now = 1_796_000_000_000L
        val proj = Project(id = "p_math", name = "Math Class")
        val item = WorkItem(id = "w1", projectId = "p_math", title = "Review Calc")
        var openedProject = false

        composeRule.setContent {
            TaskPulseTheme {
                com.example.ui.sheets.WorkItemDetailSheet(
                    item = item,
                    project = proj,
                    nowMillis = now,
                    onDismiss = {},
                    onStartOrPause = {},
                    onAdvancePhase = {},
                    onComplete = {},
                    onReopen = {},
                    onUpdateProgress = {},
                    onEdit = {},
                    onDelete = {},
                    onOpenProject = { openedProject = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("detail_project_badge").performClick()
        assertTrue(openedProject)
    }

    @Test
    fun settingsScreen_selectsCuratedThemeColorPreset() {
        var currentPrefs = UserPreferences()
        assertEquals(com.example.settings.AppThemeColorPreset.DYNAMIC, currentPrefs.themeColorPreset)

        composeRule.setContent {
            TaskPulseTheme(colorPreset = currentPrefs.themeColorPreset) {
                SettingsScreen(
                    userDisplayName = "Uzair",
                    userEmail = "uzair@example.com",
                    preferences = currentPrefs,
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = false,
                    onClose = {},
                    onSetDefaultWorkMinutes = {},
                    onSetDefaultBreakMinutes = {},
                    onSetDefaultWorkPeriods = {},
                    onResetFocusDefaults = {},
                    onSetHapticsEnabled = {},
                    onSetSmartCaptureAiEnabled = {},
                    onSetLiveUpdateAlertsEnabled = {},
                    onSetThemeColorPreset = { currentPrefs = currentPrefs.copy(themeColorPreset = it) },
                    onRequestNotificationPermission = {},
                    onOpenLiveUpdateSettings = {},
                    onSignOut = {},
                    checkAiCoreSupport = {
                        AiCoreDiagnosticInfo(
                            status = AiCoreSupportStatus.UNAVAILABLE,
                            headline = "Unavailable",
                            summary = "Test",
                            deviceModel = "Test",
                            androidVersionLabel = "Android 16"
                        )
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_category_appearance").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_color_preset_teal").performScrollTo().performClick()
        assertEquals(com.example.settings.AppThemeColorPreset.TEAL, currentPrefs.themeColorPreset)
    }

    @Test
    fun projectEditorSheet_displaysDayOnlyDeadlineWithoutClockTime() {
        val eod = SharedTimeFormatting.endOfDayOffsetMillis(2, 1_796_000_000_000L)
        val proj = Project(id = "p_day", name = "Finals", deadlineMillis = eod)
        composeRule.setContent {
            TaskPulseTheme {
                ProjectEditorSheet(
                    existingProject = proj,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        val expectedText = SharedTimeFormatting.formatDateTime(eod, hasTime = false)
        composeRule.onNodeWithText(expectedText).performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp-port")
    fun projectsScreen_preservesSinglePaneListScrollAfterOpeningAndClosingProject() {
        val now = 1_796_000_000_000L
        val projects = (1..14).map { idx ->
            Project(
                id = "proj_$idx",
                name = "Project Number $idx",
                colorKey = ProjectColor.INDIGO.name,
                iconKey = ProjectIcon.CODE.name
            )
        }
        val stats = projects.map { p ->
            ProjectWithStats(p, emptyList(), 0, 0, 0L, 0L, 0f)
        }
        val data = DashboardData(
            projects = projects,
            workItems = emptyList(),
            projectsWithStats = stats,
            activeRunningItem = null,
            pausedItem = null
        )

        composeRule.setContent {
            TaskPulseTheme {
                ProjectsScreen(
                    data = data,
                    nowMillis = now,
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
                    onDeleteItem = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Scroll far down in single-pane projects list, open Project Number 11, then back out
        composeRule.onNodeWithTag("projects_list")
            .performScrollToNode(hasTestTag("project_card_proj_11"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("project_card_proj_11").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Project Number 11").assertIsDisplayed()
        composeRule.onNodeWithTag("add_item_in_project_button").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back to projects").performClick()
        composeRule.waitForIdle()

        // Project Number 11 remains visible in the preserved list viewport (scroll position retained)
        composeRule.onNodeWithTag("project_card_proj_11").assertIsDisplayed()
    }

    @Test
    fun focusScreen_hidesOverdueInSwitcherAndOmitsVerboseSubtitle() {
        val now = 1_796_000_000_000L
        val pausedToday = WorkItem(
            id = "today_paused",
            title = "Active Today Task",
            status = WorkStatus.PAUSED.name,
            scheduledStartMillis = now,
            updatedAt = com.google.firebase.Timestamp(now / 1000L, 0)
        )
        val overdueCandidate = WorkItem(
            id = "old_overdue",
            title = "Past Due Candidate",
            status = WorkStatus.TODO.name,
            scheduledStartMillis = now - 3 * 86_400_000L,
            deadlineMillis = now - 2 * 86_400_000L
        )
        val todayCandidate = WorkItem(
            id = "today_candidate",
            title = "Fresh Today Candidate",
            status = WorkStatus.TODO.name,
            scheduledStartMillis = now + 3_600_000L
        )
        val data = DashboardData(
            projects = emptyList(),
            workItems = listOf(pausedToday, overdueCandidate, todayCandidate),
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = pausedToday
        )
        var hideOverdue by mutableStateOf(false)

        composeRule.setContent {
            TaskPulseTheme {
                com.example.ui.screens.FocusScreen(
                    data = data,
                    nowMillis = now,
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = false,
                    isAndroid16OrAbove = false,
                    hideOverdueInFocusSwitcher = hideOverdue,
                    selectedFocusItemId = null,
                    onSelectFocusItem = {},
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

        composeRule.onNodeWithTag("focus_switch_task_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Due Today first • Overdue last").assertDoesNotExist()
        composeRule.onNodeWithTag("focus_candidate_old_overdue").performScrollTo().assertIsDisplayed()

        hideOverdue = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("focus_candidate_old_overdue").assertDoesNotExist()
        composeRule.onNodeWithTag("focus_candidate_today_candidate").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp-port")
    fun scheduleScreen_keepOverdueOnOriginalDateShowsHistoryAndPrefersToday() {
        val now = 1_796_000_000_000L
        val overdueTask = WorkItem(
            id = "od_past",
            title = "Missed Earlier Task",
            scheduledStartMillis = now - 2 * 86_400_000L,
            deadlineMillis = 0L
        )
        val todayTask = WorkItem(
            id = "td_now",
            title = "Scheduled For Today",
            scheduledStartMillis = now,
            deadlineMillis = 0L
        )
        val data = DashboardData(
            projects = emptyList(),
            workItems = listOf(overdueTask, todayTask),
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = null
        )

        composeRule.setContent {
            TaskPulseTheme {
                ScheduleScreen(
                    data = data,
                    nowMillis = now,
                    keepOverdueOnOriginalDate = true,
                    onStartOrPauseItem = {},
                    onAdvancePhase = {},
                    onCompleteItem = {},
                    onReopenItem = {},
                    onInspectItem = {},
                    onEditItem = {},
                    onPostponeItem = {},
                    onDuplicateItem = {},
                    onDeleteItem = {},
                    onAddWorkItem = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Today's item is centered on screen; overdue item is NOT pulled into Today's viewport
        composeRule.onNodeWithTag("work_item_card_td_now").assertIsDisplayed()
        composeRule.onNodeWithText("Missed Earlier Task").assertDoesNotExist()

        // Scrolling back in continuous timeline reveals the overdue task on its original historical date
        composeRule.onNodeWithTag("schedule_continuous_list")
            .performScrollToNode(hasText("Missed Earlier Task"))
        composeRule.onNodeWithText("Missed Earlier Task").assertIsDisplayed()
    }

    @Test
    fun workItemEditorSheet_everyNDaysSwapsDeadlineForEndRecurrenceAndShowsInfoDialog() {
        val futureDue = 1_796_500_000_000L
        val existingWithDue = WorkItem(
            id = "w_med",
            title = "Take antibiotic",
            deadlineMillis = futureDue,
            deadlineHasTime = false
        )

        composeRule.setContent {
            TaskPulseTheme {
                WorkItemEditorSheet(
                    projects = emptyList(),
                    existingItem = existingWithDue,
                    defaultProjectId = null,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        // Tap info button to inspect concise Repeat & Deadlines explanation
        composeRule.onNodeWithTag("repeat_deadline_info_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Repeat & Deadlines").assertIsDisplayed()
        composeRule.onNodeWithText("Got it").performClick()
        composeRule.waitForIdle()

        // Switch to Every N days -> Deadline card swaps cleanly for End Recurrence + dismissible "Also due ..." chip
        composeRule.onNodeWithTag("repeat_mode_interval_days").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_end_recurrence_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("interval_also_due_chip").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp-port")
    fun settingsScreen_togglesSyncedOverdueSettingsAndRendersGoogleAvatarFallback() {
        var currentPrefs by mutableStateOf(UserPreferences())
        assertFalse(currentPrefs.keepOverdueOnOriginalDate)
        assertFalse(currentPrefs.hideOverdueInFocusSwitcher)

        composeRule.setContent {
            TaskPulseTheme {
                SettingsScreen(
                    userDisplayName = "Alex Tester",
                    userEmail = "alex@example.com",
                    userPhotoUrl = null,
                    preferences = currentPrefs,
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = false,
                    onClose = {},
                    onSetDefaultWorkMinutes = {},
                    onSetDefaultBreakMinutes = {},
                    onSetDefaultWorkPeriods = {},
                    onResetFocusDefaults = {},
                    onSetHapticsEnabled = {},
                    onSetKeepOverdueOnOriginalDate = {
                        currentPrefs = currentPrefs.copy(keepOverdueOnOriginalDate = it)
                    },
                    onSetHideOverdueInFocusSwitcher = {
                        currentPrefs = currentPrefs.copy(hideOverdueInFocusSwitcher = it)
                    },
                    onSetUseQuickCaptureFab = {
                        currentPrefs = currentPrefs.copy(useQuickCaptureFab = it)
                    },
                    onSetWorkloadSuggestionsEnabled = {
                        currentPrefs = currentPrefs.copy(workloadSuggestionsEnabled = it)
                    },
                    onSetAiCoreSuggestionsEnabled = {
                        currentPrefs = currentPrefs.copy(aiCoreSuggestionsEnabled = it)
                    },
                    onSetSmartCaptureAiEnabled = {},
                    onSetLiveUpdateAlertsEnabled = {},
                    onRequestNotificationPermission = {},
                    onOpenLiveUpdateSettings = {},
                    onSignOut = {},
                    checkAiCoreSupport = {
                        AiCoreDiagnosticInfo(
                            status = AiCoreSupportStatus.AVAILABLE,
                            headline = "Ready",
                            summary = "Test",
                            deviceModel = "Test",
                            androidVersionLabel = "Android 16"
                        )
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Focus & Scheduling category -> overdue toggles
        composeRule.onNodeWithTag("settings_category_focus").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_keep_overdue_original_switch"))
        composeRule.onNodeWithTag("settings_keep_overdue_original_switch").performClick()
        assertTrue(currentPrefs.keepOverdueOnOriginalDate)

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_hide_overdue_switcher_switch"))
        composeRule.onNodeWithTag("settings_hide_overdue_switcher_switch").performClick()
        assertTrue(currentPrefs.hideOverdueInFocusSwitcher)

        // Return to hub -> Smart Capture & AI -> Quick Capture FAB + Two-part Suggestion toggles
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_smart_capture").performClick()
        composeRule.waitForIdle()

        assertTrue(currentPrefs.useQuickCaptureFab)
        composeRule.onNodeWithTag("settings_quick_capture_fab_switch").performClick()
        assertFalse(currentPrefs.useQuickCaptureFab)

        assertTrue(currentPrefs.workloadSuggestionsEnabled)
        composeRule.onNodeWithTag("settings_aicore_suggestions_switch").assertIsEnabled()
        composeRule.onNodeWithTag("settings_workload_suggestions_switch").performClick()
        composeRule.waitForIdle()
        assertFalse(currentPrefs.workloadSuggestionsEnabled)
        composeRule.onNodeWithTag("settings_aicore_suggestions_switch").assertIsNotEnabled()
    }

    @Test
    fun aiCoreTaskEnhancer_parsesWorkloadInsightAndFocusCoachingJsonCleanly() {
        val now = 1_796_000_000_000L
        val itemA = WorkItem(id = "a", title = "Draft report", priority = "HIGH", scheduledStartMillis = now)
        val itemB = WorkItem(id = "b", title = "Email client", priority = "MEDIUM", scheduledStartMillis = now)
        val local = AiCoreTaskEnhancer.buildLocalWorkloadInsight(
            workItems = listOf(itemA, itemB),
            projects = emptyList(),
            nowMillis = now
        )
        val parsedInsight = AiCoreTaskEnhancer.parseWorkloadInsightJson(
            rawJson = """{"recommendedId":"b","headline":"Tackle Email First","rationale":"Knock out Email client fast, then focus deep on Draft report."}""",
            candidates = listOf(itemA, itemB),
            fallback = local
        )
        assertTrue(parsedInsight.usedAiCore)
        assertEquals("b", parsedInsight.recommendedItemId)
        assertEquals("Tackle Email First", parsedInsight.headline)

        val localCoach = AiCoreTaskEnhancer.buildLocalFocusCoaching(itemA, 2, 0, 1)
        val parsedCoach = AiCoreTaskEnhancer.parseFocusCoachingJson(
            rawJson = """{"headline":"Deep Focus","message":"Complete period one on Draft report before checking messages."}""",
            fallback = localCoach
        )
        assertTrue(parsedCoach.usedAiCore)
        assertEquals("Deep Focus", parsedCoach.headline)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp-port")
    fun quickCaptureFlyout_dateChipShowsNaturalPresetsAndCustomPicker() {
        val now = 1_796_000_000_000L
        val data = DashboardData(
            projects = emptyList(),
            workItems = emptyList(),
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = null
        )
        composeRule.setContent {
            TaskPulseTheme {
                QuickCaptureFlyoutContent(
                    data = data,
                    nowMillis = now,
                    autoFocus = false,
                    smartCaptureAiEnabled = false,
                    onQuickCreate = { _, _ -> },
                    onRefine = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("quick_capture_date_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_capture_date_preset_today").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_capture_date_preset_tomorrow").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_capture_date_preset_weekend").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_capture_date_preset_custom").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Day Only").assertExists()
        composeRule.onNodeWithText("Day Only").assertIsDisplayed()
    }

    @Test
    fun focusScreen_rendersTopCoachingBanner() {
        val now = 1_796_000_000_000L
        val active = WorkItem(
            id = "focus_1",
            title = "Write Final Essay",
            priority = "HIGH",
            status = WorkStatus.TODO.name,
            scheduledStartMillis = now
        )
        val data = DashboardData(
            projects = emptyList(),
            workItems = listOf(active),
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = null
        )
        composeRule.setContent {
            TaskPulseTheme {
                FocusScreen(
                    data = data,
                    nowMillis = now,
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = false,
                    isAndroid16OrAbove = false,
                    aiCoreSuggestionsEnabled = false,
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
        composeRule.onNodeWithTag("focus_coaching_banner").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1000dp-h700dp-land")
    fun settingsScreen_largeScreenShowsTwoPaneListDetailLayout() {
        var currentPrefs = UserPreferences()
        composeRule.setContent {
            TaskPulseTheme {
                SettingsScreen(
                    userDisplayName = "Uzair",
                    userEmail = "uzair@example.com",
                    preferences = currentPrefs,
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = false,
                    onClose = {},
                    onSetDefaultWorkMinutes = {},
                    onSetDefaultBreakMinutes = {},
                    onSetDefaultWorkPeriods = {},
                    onResetFocusDefaults = {},
                    onSetHapticsEnabled = {},
                    onSetSmartCaptureAiEnabled = {},
                    onSetWorkloadSuggestionsEnabled = { currentPrefs = currentPrefs.copy(workloadSuggestionsEnabled = it) },
                    onSetAiCoreSuggestionsEnabled = { currentPrefs = currentPrefs.copy(aiCoreSuggestionsEnabled = it) },
                    onSetLiveUpdateAlertsEnabled = {},
                    onRequestNotificationPermission = {},
                    onOpenLiveUpdateSettings = {},
                    onSignOut = {},
                    checkAiCoreSupport = {
                        AiCoreDiagnosticInfo(
                            status = AiCoreSupportStatus.AVAILABLE,
                            headline = "Android AICore Ready",
                            summary = "Gemini Nano detected on device.",
                            deviceModel = "Pixel Tablet",
                            androidVersionLabel = "Android 16"
                        )
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_two_pane_layout").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_pane").assertIsDisplayed()

        // Default selection is Appearance
        composeRule.onNodeWithTag("settings_theme_light").assertIsDisplayed()

        // Switch category directly in the left rail without leaving the two-pane view
        composeRule.onNodeWithTag("settings_category_smart_capture").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_workload_suggestions_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_aicore_suggestions_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_rail").assertIsDisplayed()
    }

    @Test
    fun todayAndFocus_hideSuggestionsWhenDisabledAndExcludeFutureRecurringTasks() {
        val sundayDec13 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 13, 19, 48, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val mondayDec14 = sundayDec13 + 86_400_000L

        val mathFinal = WorkItem(
            id = "math_final",
            title = "Practice Math Final",
            priority = "HIGH",
            scheduledStartMillis = sundayDec13,
            status = WorkStatus.TODO.name
        )
        val dataCamp = WorkItem(
            id = "datacamp",
            title = "DataCamp Extra Credit",
            priority = "MEDIUM",
            scheduledStartMillis = sundayDec13,
            status = WorkStatus.TODO.name
        )
        val tomorrowRecurring = WorkItem(
            id = "genshin_weekly",
            title = "Cook 20 Dishes",
            priority = "HIGH",
            scheduledStartMillis = mondayDec14,
            recurrenceType = SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS,
            recurrenceDaysMask = SharedRecurrenceEngine.BIT_MON,
            status = WorkStatus.TODO.name
        )

        val candidates = AiCoreTaskEnhancer.selectTodayScopedCandidates(
            workItems = listOf(tomorrowRecurring, dataCamp, mathFinal),
            nowMillis = sundayDec13
        )
        assertEquals(2, candidates.rankedItems.size)
        assertFalse(candidates.rankedItems.any { it.id == "genshin_weekly" })

        val localInsight = AiCoreTaskEnhancer.buildLocalWorkloadInsight(
            workItems = listOf(tomorrowRecurring, dataCamp, mathFinal),
            projects = emptyList(),
            nowMillis = sundayDec13
        )
        assertNotEquals("genshin_weekly", localInsight.recommendedItemId)
        assertTrue(
            localInsight.recommendedTitle == "Practice Math Final" ||
                localInsight.recommendedTitle == "DataCamp Extra Credit"
        )

        val data = DashboardData(
            projects = emptyList(),
            workItems = listOf(mathFinal, dataCamp, tomorrowRecurring),
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = null
        )

        var showSuggestions by mutableStateOf(false)
        composeRule.setContent {
            TaskPulseTheme {
                androidx.compose.foundation.layout.Column {
                    TodayScreen(
                        data = data,
                        nowMillis = sundayDec13,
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
                        onCreateWorkItem = {},
                        onOpenQuickCapture = {},
                        workloadSuggestionsEnabled = showSuggestions,
                        aiCoreSuggestionsEnabled = false
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("today_workload_briefing_card").assertDoesNotExist()

        showSuggestions = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("today_workload_briefing_card").assertIsDisplayed()
        composeRule.onNodeWithText("Cook 20 Dishes").assertDoesNotExist()
    }

    @Test
    fun focusScreen_hidesCoachingBannerWhenWorkloadSuggestionsDisabled() {
        val now = 1_796_000_000_000L
        val active = WorkItem(
            id = "focus_off",
            title = "Finish Lab",
            status = WorkStatus.TODO.name,
            scheduledStartMillis = now
        )
        val data = DashboardData(
            projects = emptyList(),
            workItems = listOf(active),
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = null
        )
        composeRule.setContent {
            TaskPulseTheme {
                FocusScreen(
                    data = data,
                    nowMillis = now,
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = false,
                    isAndroid16OrAbove = false,
                    workloadSuggestionsEnabled = false,
                    aiCoreSuggestionsEnabled = false,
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
        composeRule.onNodeWithTag("focus_coaching_banner").assertDoesNotExist()
    }

    @Test
    fun quickCaptureContent_defaultsToInboxAppliesNextWeekSundayPlus7AndSyncsInlineTokens() {
        val sundayDec13 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 13, 19, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val mathProj = Project(id = "math_1", name = "Math Class")
        val data = DashboardData(
            projects = listOf(mathProj),
            workItems = emptyList(),
            projectsWithStats = listOf(ProjectWithStats(mathProj, emptyList(), 0, 0, 0L, 0L, 0f)),
            activeRunningItem = null,
            pausedItem = null
        )
        var captured: NlpParsedTask? = null

        composeRule.setContent {
            TaskPulseTheme {
                QuickCaptureFlyoutContent(
                    data = data,
                    nowMillis = sundayDec13,
                    autoFocus = false,
                    smartCaptureAiEnabled = false,
                    onQuickCreate = { parsed, _ -> captured = parsed },
                    onRefine = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Project chip immediately defaults to #Inbox
        composeRule.onNodeWithTag("quick_capture_project_chip").assertTextContains("#Inbox")

        val input = composeRule.onNodeWithTag("quick_capture_input")
        input.performClick()
        input.performTextInput("Practice final")
        composeRule.waitForIdle()

        // Pick Date -> Next week (on Sunday Dec 13 -> Sunday Dec 20, NOT Tomorrow Dec 14)
        composeRule.onNodeWithTag("quick_capture_date_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_capture_date_preset_next_week").performClick()
        composeRule.waitForIdle()
        input.assertTextContains("next week", substring = true)
        input.assertIsFocused()

        // Pick Priority, Due, Duration, Repeat, Project and verify keyboard focus remains active
        composeRule.onNodeWithTag("quick_capture_priority_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_capture_priority_high").performClick()
        composeRule.waitForIdle()
        input.assertTextContains("!high", substring = true)
        input.assertIsFocused()

        composeRule.onNodeWithTag("quick_capture_duration_chip").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_capture_duration_2x25").performClick()
        composeRule.waitForIdle()
        input.assertTextContains("2x25m", substring = true)
        input.assertIsFocused()

        // Replace text cleanly removing inline date token resets Date chip back to "Date"
        input.performTextReplacement("Practice final")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_capture_date_chip").assertTextContains("Date")

        // Re-select Next week and submit to verify Dec 20 Sunday date
        composeRule.onNodeWithTag("quick_capture_date_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_capture_date_preset_next_week").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_capture_add_button").performClick()
        composeRule.waitForIdle()

        val result = requireNotNull(captured)
        val cal = Calendar.getInstance().apply { timeInMillis = result.scheduledStartMillis }
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
        assertEquals(20, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(SharedRecurrenceEngine.INBOX_PROJECT_ID, result.matchedProjectId)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w891dp-h411dp-land")
    fun scheduleScreen_phoneLandscapeUsesTwoPaneWithCompactMetadata() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 13, 19, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val mathProj = Project(id = "math_1", name = "Hidden Full Project Label")
        val todayItem = WorkItem(
            id = "land_1",
            projectId = "math_1",
            title = "DataCamp Extra Credit",
            scheduledStartMillis = now,
            pomodoroWorkPeriods = 2,
            pomodoroWorkMinutes = 25,
            recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS,
            recurrenceIntervalDays = 1
        )
        val data = DashboardData(
            projects = listOf(mathProj),
            workItems = listOf(todayItem),
            projectsWithStats = listOf(ProjectWithStats(mathProj, listOf(todayItem), 1, 0, 0L, 0L, 0f)),
            activeRunningItem = null,
            pausedItem = null
        )

        composeRule.setContent {
            TaskPulseTheme {
                ScheduleScreen(
                    data = data,
                    nowMillis = now,
                    onStartOrPauseItem = {},
                    onAdvancePhase = {},
                    onCompleteItem = {},
                    onReopenItem = {},
                    onInspectItem = {},
                    onEditItem = {},
                    onPostponeItem = {},
                    onDuplicateItem = {},
                    onDeleteItem = {},
                    onAddWorkItem = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("schedule_phone_landscape_split").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_calendar_container").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_continuous_list").assertIsDisplayed()
        composeRule.onNodeWithTag("compact_schedule_pill_land_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("compact_repeat_pill_land_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("2×25m", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Hidden Full Project Label").assertDoesNotExist()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp-port")
    fun settingsScreen_disablesBothAiTogglesWhenUnsupportedAndTogglesNavBlur() {
        var currentPrefs by mutableStateOf(
            UserPreferences(
                workloadSuggestionsEnabled = true,
                aiCoreSuggestionsEnabled = true,
                smartCaptureAiEnabled = true
            )
        )
        assertFalse(currentPrefs.floatingNavBarBlur)

        composeRule.setContent {
            TaskPulseTheme {
                SettingsScreen(
                    userDisplayName = "Uzair",
                    userEmail = "uzair@example.com",
                    preferences = currentPrefs,
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = false,
                    onClose = {},
                    onSetDefaultWorkMinutes = {},
                    onSetDefaultBreakMinutes = {},
                    onSetDefaultWorkPeriods = {},
                    onResetFocusDefaults = {},
                    onSetHapticsEnabled = {},
                    onSetSmartCaptureAiEnabled = { currentPrefs = currentPrefs.copy(smartCaptureAiEnabled = it) },
                    onSetAiCoreSuggestionsEnabled = { currentPrefs = currentPrefs.copy(aiCoreSuggestionsEnabled = it) },
                    onSetFloatingNavBarBlur = { currentPrefs = currentPrefs.copy(floatingNavBarBlur = it) },
                    onSetLiveUpdateAlertsEnabled = {},
                    onRequestNotificationPermission = {},
                    onOpenLiveUpdateSettings = {},
                    onSignOut = {},
                    checkAiCoreSupport = {
                        AiCoreDiagnosticInfo(
                            status = AiCoreSupportStatus.UNAVAILABLE,
                            headline = "Unavailable",
                            summary = "Not supported",
                            deviceModel = "Test",
                            androidVersionLabel = "Android 16"
                        )
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Both AI toggles must be disabled and shown off when device lacks support
        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_category_smart_capture"))
        composeRule.onNodeWithTag("settings_category_smart_capture").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_aicore_suggestions_switch")
            .assertIsNotEnabled()
            .assertIsOff()
        composeRule.onNodeWithTag("settings_smart_capture_switch")
            .assertIsNotEnabled()
            .assertIsOff()

        // Appearance -> Floating bar blur toggle defaults off and turns on
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_category_appearance"))
        composeRule.onNodeWithTag("settings_category_appearance").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_floating_nav_blur_switch"))
        composeRule.onNodeWithTag("settings_floating_nav_blur_switch")
            .assertIsEnabled()
            .assertIsOff()
            .performClick()
        assertTrue(currentPrefs.floatingNavBarBlur)
    }
}

