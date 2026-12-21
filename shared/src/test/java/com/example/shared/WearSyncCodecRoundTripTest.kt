package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Exhaustive round-trip coverage for [WearSyncCodec].
 *
 * `WearSyncCodec` hand-enumerates every field on both `encode` and `decode`, and both paths
 * swallow all exceptions into an empty default. A field added to [SharedProject],
 * [SharedWorkItem] or [WearCommand] but forgotten in the codec therefore produces
 * **silently empty data** — no crash, no log, no failing test.
 *
 * These tests build instances where every field holds a distinct sentinel, round-trip them
 * through JSON, and assert every field survived. Each test also asserts that its own sentinel
 * map covers the full property count of the model, so adding a field to a model fails here
 * until the map is extended — the codec can no longer silently fall behind.
 */
class WearSyncCodecRoundTripTest {

    // ---- Sentinel builders ---------------------------------------------------

    /** A [SharedProject] in which every one of the 12 fields is distinct. */
    private fun sentinelProject(): SharedProject = SharedProject(
        id = "proj_sentinel",
        userId = "user_sentinel",
        name = "Project Sentinel",
        description = "Description sentinel",
        colorKey = "MINT",
        iconKey = "PALETTE",
        deadlineMillis = 1_111_111L,
        archived = true,
        autoDeleteOnComplete = true,
        protectedProject = true,
        createdAtMillis = 2_222_222L,
        updatedAtMillis = 3_333_333L
    )

    /** Assertions for every [SharedProject] field. */
    private fun assertProjectEquals(expected: SharedProject, actual: SharedProject, label: String) {
        assertEquals("$label.id", expected.id, actual.id)
        assertEquals("$label.userId", expected.userId, actual.userId)
        assertEquals("$label.name", expected.name, actual.name)
        assertEquals("$label.description", expected.description, actual.description)
        assertEquals("$label.colorKey", expected.colorKey, actual.colorKey)
        assertEquals("$label.iconKey", expected.iconKey, actual.iconKey)
        assertEquals("$label.deadlineMillis", expected.deadlineMillis, actual.deadlineMillis)
        assertEquals("$label.archived", expected.archived, actual.archived)
        assertEquals("$label.autoDeleteOnComplete", expected.autoDeleteOnComplete, actual.autoDeleteOnComplete)
        assertEquals("$label.protectedProject", expected.protectedProject, actual.protectedProject)
        assertEquals("$label.createdAtMillis", expected.createdAtMillis, actual.createdAtMillis)
        assertEquals("$label.updatedAtMillis", expected.updatedAtMillis, actual.updatedAtMillis)
    }

    /** A [SharedWorkItem] in which every field is distinct. */
    private fun sentinelWorkItem(): SharedWorkItem = SharedWorkItem(
        id = "item_sentinel",
        userId = "user_sentinel",
        projectId = "proj_sentinel",
        title = "Title sentinel",
        notes = "Notes sentinel",
        priority = "HIGH",
        status = "PAUSED",
        scheduledStartMillis = 4_444_444L,
        scheduleHasTime = false,
        projectedDurationMinutes = 77L,
        deadlineMillis = 5_555_555L,
        deadlineHasTime = true,
        progressPercent = 42L,
        elapsedSeconds = 6_666L,
        sessionStartedAtMillis = 7_777_777L,
        pomodoroWorkMinutes = 33L,
        pomodoroBreakMinutes = 7L,
        pomodoroWorkPeriods = 4L,
        pomodoroBreakCount = 3L,
        pomodoroPhase = "BREAK",
        currentPeriodIndex = 2L,
        phaseElapsedSeconds = 888L,
        recurrenceType = SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS,
        recurrenceDaysMask = 21L,
        recurrenceIntervalDays = 3L,
        recurrenceMaxCount = 10L,
        recurrenceCompletedCount = 4L,
        recurrenceEndAfterDays = 14L,
        recurrenceEndAnchorMillis = 8_000_000L,
        recurrenceSeriesFinished = true,
        enableDndDuringFocus = true,
        publicName = "Cedar Block",
        cardFinishOverride = "AURORA_SILK",
        createdAtMillis = 8_888_888L,
        updatedAtMillis = 9_999_999L
    )

    /** Assertions for every [SharedWorkItem] field. */
    private fun assertWorkItemEquals(expected: SharedWorkItem, actual: SharedWorkItem, label: String) {
        assertEquals("$label.id", expected.id, actual.id)
        assertEquals("$label.userId", expected.userId, actual.userId)
        assertEquals("$label.projectId", expected.projectId, actual.projectId)
        assertEquals("$label.title", expected.title, actual.title)
        assertEquals("$label.notes", expected.notes, actual.notes)
        assertEquals("$label.priority", expected.priority, actual.priority)
        assertEquals("$label.status", expected.status, actual.status)
        assertEquals("$label.scheduledStartMillis", expected.scheduledStartMillis, actual.scheduledStartMillis)
        assertEquals("$label.scheduleHasTime", expected.scheduleHasTime, actual.scheduleHasTime)
        assertEquals("$label.projectedDurationMinutes", expected.projectedDurationMinutes, actual.projectedDurationMinutes)
        assertEquals("$label.deadlineMillis", expected.deadlineMillis, actual.deadlineMillis)
        assertEquals("$label.deadlineHasTime", expected.deadlineHasTime, actual.deadlineHasTime)
        assertEquals("$label.progressPercent", expected.progressPercent, actual.progressPercent)
        assertEquals("$label.elapsedSeconds", expected.elapsedSeconds, actual.elapsedSeconds)
        assertEquals("$label.sessionStartedAtMillis", expected.sessionStartedAtMillis, actual.sessionStartedAtMillis)
        assertEquals("$label.pomodoroWorkMinutes", expected.pomodoroWorkMinutes, actual.pomodoroWorkMinutes)
        assertEquals("$label.pomodoroBreakMinutes", expected.pomodoroBreakMinutes, actual.pomodoroBreakMinutes)
        assertEquals("$label.pomodoroWorkPeriods", expected.pomodoroWorkPeriods, actual.pomodoroWorkPeriods)
        assertEquals("$label.pomodoroBreakCount", expected.pomodoroBreakCount, actual.pomodoroBreakCount)
        assertEquals("$label.pomodoroPhase", expected.pomodoroPhase, actual.pomodoroPhase)
        assertEquals("$label.currentPeriodIndex", expected.currentPeriodIndex, actual.currentPeriodIndex)
        assertEquals("$label.phaseElapsedSeconds", expected.phaseElapsedSeconds, actual.phaseElapsedSeconds)
        assertEquals("$label.recurrenceType", expected.recurrenceType, actual.recurrenceType)
        assertEquals("$label.recurrenceDaysMask", expected.recurrenceDaysMask, actual.recurrenceDaysMask)
        assertEquals("$label.recurrenceIntervalDays", expected.recurrenceIntervalDays, actual.recurrenceIntervalDays)
        assertEquals("$label.recurrenceMaxCount", expected.recurrenceMaxCount, actual.recurrenceMaxCount)
        assertEquals("$label.recurrenceCompletedCount", expected.recurrenceCompletedCount, actual.recurrenceCompletedCount)
        assertEquals("$label.recurrenceEndAfterDays", expected.recurrenceEndAfterDays, actual.recurrenceEndAfterDays)
        assertEquals("$label.recurrenceEndAnchorMillis", expected.recurrenceEndAnchorMillis, actual.recurrenceEndAnchorMillis)
        assertEquals("$label.recurrenceSeriesFinished", expected.recurrenceSeriesFinished, actual.recurrenceSeriesFinished)
        assertEquals("$label.enableDndDuringFocus", expected.enableDndDuringFocus, actual.enableDndDuringFocus)
        assertEquals("$label.publicName", expected.publicName, actual.publicName)
        assertEquals("$label.cardFinishOverride", expected.cardFinishOverride, actual.cardFinishOverride)
        assertEquals("$label.createdAtMillis", expected.createdAtMillis, actual.createdAtMillis)
        assertEquals("$label.updatedAtMillis", expected.updatedAtMillis, actual.updatedAtMillis)
    }

    /** A [WearCommand] in which every field is distinct. */
    private fun sentinelCommand(type: WearCommandType = WearCommandType.UPDATE_WORK_ITEM): WearCommand =
        WearCommand(
            commandId = "cmd_sentinel",
            type = type,
            issuedAtMillis = 1_010_101L,
            itemId = "item_sentinel",
            projectId = "proj_sentinel",
            expectedPhase = "BREAK",
            expectedPeriodIndex = 3L,
            progressPercent = 64L,
            name = "Name sentinel",
            description = "Description sentinel",
            colorKey = "SKY",
            iconKey = "BOLT",
            title = "Title sentinel",
            notes = "Notes sentinel",
            priority = "LOW",
            scheduledStartMillis = 2_020_202L,
            scheduleHasTime = false,
            deadlineMillis = 3_030_303L,
            deadlineHasTime = true,
            pomodoroWorkMinutes = 45L,
            pomodoroBreakMinutes = 11L,
            pomodoroWorkPeriods = 5L,
            pomodoroBreakCount = 2L,
            recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS,
            recurrenceDaysMask = 12L,
            recurrenceIntervalDays = 4L,
            recurrenceMaxCount = 9L,
            recurrenceEndAfterDays = 15L,
            recurrenceEndAnchorMillis = 4_040_404L,
            archived = true,
            autoDeleteOnComplete = true,
            protectedProject = true,
            publicName = "Cedar Block",
            cardFinishOverride = "HALFTONE_SHIMMER",
            keepOverdueOnOriginalDate = true,
            hideOverdueInFocusSwitcher = true,
            hideOverdueInToday = true,
            settingsUpdatedAtMillis = 5_050_505L
        )

    /** Assertions for every [WearCommand] field. */
    private fun assertCommandEquals(expected: WearCommand, actual: WearCommand, label: String) {
        assertEquals("$label.commandId", expected.commandId, actual.commandId)
        assertEquals("$label.type", expected.type, actual.type)
        assertEquals("$label.issuedAtMillis", expected.issuedAtMillis, actual.issuedAtMillis)
        assertEquals("$label.itemId", expected.itemId, actual.itemId)
        assertEquals("$label.projectId", expected.projectId, actual.projectId)
        assertEquals("$label.expectedPhase", expected.expectedPhase, actual.expectedPhase)
        assertEquals("$label.expectedPeriodIndex", expected.expectedPeriodIndex, actual.expectedPeriodIndex)
        assertEquals("$label.progressPercent", expected.progressPercent, actual.progressPercent)
        assertEquals("$label.name", expected.name, actual.name)
        assertEquals("$label.description", expected.description, actual.description)
        assertEquals("$label.colorKey", expected.colorKey, actual.colorKey)
        assertEquals("$label.iconKey", expected.iconKey, actual.iconKey)
        assertEquals("$label.title", expected.title, actual.title)
        assertEquals("$label.notes", expected.notes, actual.notes)
        assertEquals("$label.priority", expected.priority, actual.priority)
        assertEquals("$label.scheduledStartMillis", expected.scheduledStartMillis, actual.scheduledStartMillis)
        assertEquals("$label.scheduleHasTime", expected.scheduleHasTime, actual.scheduleHasTime)
        assertEquals("$label.deadlineMillis", expected.deadlineMillis, actual.deadlineMillis)
        assertEquals("$label.deadlineHasTime", expected.deadlineHasTime, actual.deadlineHasTime)
        assertEquals("$label.pomodoroWorkMinutes", expected.pomodoroWorkMinutes, actual.pomodoroWorkMinutes)
        assertEquals("$label.pomodoroBreakMinutes", expected.pomodoroBreakMinutes, actual.pomodoroBreakMinutes)
        assertEquals("$label.pomodoroWorkPeriods", expected.pomodoroWorkPeriods, actual.pomodoroWorkPeriods)
        assertEquals("$label.pomodoroBreakCount", expected.pomodoroBreakCount, actual.pomodoroBreakCount)
        assertEquals("$label.recurrenceType", expected.recurrenceType, actual.recurrenceType)
        assertEquals("$label.recurrenceDaysMask", expected.recurrenceDaysMask, actual.recurrenceDaysMask)
        assertEquals("$label.recurrenceIntervalDays", expected.recurrenceIntervalDays, actual.recurrenceIntervalDays)
        assertEquals("$label.recurrenceMaxCount", expected.recurrenceMaxCount, actual.recurrenceMaxCount)
        assertEquals("$label.recurrenceEndAfterDays", expected.recurrenceEndAfterDays, actual.recurrenceEndAfterDays)
        assertEquals("$label.recurrenceEndAnchorMillis", expected.recurrenceEndAnchorMillis, actual.recurrenceEndAnchorMillis)
        assertEquals("$label.archived", expected.archived, actual.archived)
        assertEquals("$label.autoDeleteOnComplete", expected.autoDeleteOnComplete, actual.autoDeleteOnComplete)
        assertEquals("$label.protectedProject", expected.protectedProject, actual.protectedProject)
        assertEquals("$label.publicName", expected.publicName, actual.publicName)
        assertEquals("$label.cardFinishOverride", expected.cardFinishOverride, actual.cardFinishOverride)
        assertEquals("$label.keepOverdueOnOriginalDate", expected.keepOverdueOnOriginalDate, actual.keepOverdueOnOriginalDate)
        assertEquals("$label.hideOverdueInFocusSwitcher", expected.hideOverdueInFocusSwitcher, actual.hideOverdueInFocusSwitcher)
        assertEquals("$label.hideOverdueInToday", expected.hideOverdueInToday, actual.hideOverdueInToday)
        assertEquals("$label.settingsUpdatedAtMillis", expected.settingsUpdatedAtMillis, actual.settingsUpdatedAtMillis)
    }

    // ---- Coverage guards -----------------------------------------------------
    //
    // These fail as soon as a field is added to a model, forcing the codec (and the
    // assertion helper above) to be updated deliberately rather than silently.

    @Test
    fun sentinelCoverageMatchesDeclaredFieldCounts() {
        assertEquals(
            "SharedWorkItem gained a field: extend sentinelWorkItem() AND assertWorkItemEquals(), " +
                "then add it to WearSyncCodec.encode/decode.",
            35,
            SharedWorkItem::class.java.declaredFields.count { it.name != "Companion" }
        )
        assertEquals(
            "SharedProject gained a field: extend sentinelProject() AND assertProjectEquals(), " +
                "then add it to WearSyncCodec.encode/decode.",
            12,
            SharedProject::class.java.declaredFields.count { it.name != "Companion" }
        )
        assertEquals(
            "WearCommand gained a field: extend sentinelCommand() AND assertCommandEquals(), " +
                "then add it to WearSyncCodec.encode/decode.",
            38,
            WearCommand::class.java.declaredFields.count { it.name != "Companion" }
        )
    }

    // ---- Snapshot round-trip -------------------------------------------------

    @Test
    fun snapshotRoundTripPreservesEveryProjectAndWorkItemField() {
        val project = sentinelProject()
        val workItem = sentinelWorkItem()
        val snapshot = WearSyncSnapshot(
            userId = "user_sentinel",
            userName = "Name Sentinel",
            userEmail = "sentinel@example.com",
            userPhotoUrl = "https://example.com/avatar.png",
            keepOverdueOnOriginalDate = true,
            hideOverdueInFocusSwitcher = true,
            hideOverdueInToday = true,
            settingsUpdatedAtMillis = 987_654_321L,
            publishedAtMillis = 1_234_567_890L,
            projects = listOf(project),
            workItems = listOf(workItem)
        )

        val decoded = WearSyncCodec.decodeSnapshot(WearSyncCodec.encodeSnapshot(snapshot))

        assertEquals(snapshot.userId, decoded.userId)
        assertEquals(snapshot.userName, decoded.userName)
        assertEquals(snapshot.userEmail, decoded.userEmail)
        assertEquals(snapshot.userPhotoUrl, decoded.userPhotoUrl)
        assertEquals(snapshot.keepOverdueOnOriginalDate, decoded.keepOverdueOnOriginalDate)
        assertEquals(snapshot.hideOverdueInFocusSwitcher, decoded.hideOverdueInFocusSwitcher)
        assertEquals(snapshot.hideOverdueInToday, decoded.hideOverdueInToday)
        assertEquals(snapshot.settingsUpdatedAtMillis, decoded.settingsUpdatedAtMillis)
        assertEquals(snapshot.publishedAtMillis, decoded.publishedAtMillis)
        assertEquals("expected exactly one project", 1, decoded.projects.size)
        assertEquals("expected exactly one work item", 1, decoded.workItems.size)

        assertProjectEquals(project, decoded.projects.first(), "SharedProject")
        assertWorkItemEquals(workItem, decoded.workItems.first(), "SharedWorkItem")
    }

    @Test
    fun snapshotRoundTripPreservesMultipleItemsInOrder() {
        val projects = (0 until 3).map { sentinelProject().copy(id = "proj_$it", name = "Project $it") }
        val items = (0 until 4).map {
            sentinelWorkItem().copy(id = "item_$it", projectId = "proj_${it % 3}", elapsedSeconds = 100L + it)
        }
        val decoded = WearSyncCodec.decodeSnapshot(
            WearSyncCodec.encodeSnapshot(WearSyncSnapshot(projects = projects, workItems = items))
        )

        assertEquals(3, decoded.projects.size)
        assertEquals(4, decoded.workItems.size)
        decoded.projects.forEachIndexed { i, p -> assertProjectEquals(projects[i], p, "SharedProject[$i]") }
        decoded.workItems.forEachIndexed { i, w -> assertWorkItemEquals(items[i], w, "SharedWorkItem[$i]") }
    }

    // ---- Command round-trip --------------------------------------------------

    @Test
    fun commandRoundTripPreservesEveryField() {
        val sentinel = sentinelCommand()
        val decoded = WearSyncCodec.decodeCommand(WearSyncCodec.encodeCommand(sentinel))
        assertNotNull("command failed to decode", decoded)
        assertCommandEquals(sentinel, decoded!!, "WearCommand")
    }

    @Test
    fun everyCommandTypeSurvivesRoundTrip() {
        WearCommandType.entries.forEach { type ->
            val command = sentinelCommand(type).copy(commandId = "cmd_${type.name}")
            val decoded = WearSyncCodec.decodeCommand(WearSyncCodec.encodeCommand(command))
            assertNotNull("$type failed to decode", decoded)
            assertEquals("$type did not survive round-trip", type, decoded!!.type)
            assertEquals("$type did not preserve commandId", command.commandId, decoded.commandId)
            // Every other field must survive for commands of every type, not just one.
            assertCommandEquals(command, decoded, "WearCommand[$type]")
        }
    }

    // ---- Malformed input -----------------------------------------------------

    @Test
    fun decodeSnapshotReturnsEmptyForNullOrBlank() {
        listOf(null, "", "   ").forEach { input ->
            val decoded = WearSyncCodec.decodeSnapshot(input)
            assertEquals("userId for input=$input", "", decoded.userId)
            assertTrue("projects for input=$input", decoded.projects.isEmpty())
            assertTrue("workItems for input=$input", decoded.workItems.isEmpty())
        }
    }

    @Test
    fun decodeSnapshotReturnsEmptyForMalformedJson() {
        val decoded = WearSyncCodec.decodeSnapshot("{not valid json")
        assertEquals("", decoded.userId)
        assertTrue(decoded.projects.isEmpty())
        assertTrue(decoded.workItems.isEmpty())
    }

    @Test
    fun decodeSnapshotToleratesMissingArrays() {
        val decoded = WearSyncCodec.decodeSnapshot("""{"userId":"u1"}""")
        assertEquals("u1", decoded.userId)
        assertTrue(decoded.projects.isEmpty())
        assertTrue(decoded.workItems.isEmpty())
    }

    @Test
    fun decodeCommandReturnsNullForNullOrBlank() {
        assertNull(WearSyncCodec.decodeCommand(null))
        assertNull(WearSyncCodec.decodeCommand(""))
        assertNull(WearSyncCodec.decodeCommand("   "))
    }

    @Test
    fun decodeCommandReturnsNullForUnknownType() {
        assertNull(WearSyncCodec.decodeCommand("""{"commandId":"c","type":"NOT_A_REAL_TYPE"}"""))
    }

    @Test
    fun decodeCommandReturnsNullForMalformedJson() {
        assertNull(WearSyncCodec.decodeCommand("{not valid json"))
    }

    // ---- Backward compatibility ---------------------------------------------
    //
    // A snapshot published by an older build omits newer fields. Decoded values must match
    // SharedWorkItem/SharedProject's own defaults — not arbitrary codec-local defaults — so
    // phone and watch agree on legacy payloads.

    @Test
    fun workItemDecodesWithSharedModelDefaultsWhenFieldsAbsent() {
        val item = WearSyncCodec.decodeSnapshot(
            """{"userId":"u1","workItems":[{"id":"legacy","title":"Legacy"}]}"""
        ).workItems.single()
        val d = SharedWorkItem()
        assertEquals("id", "legacy", item.id)
        assertEquals("title", "Legacy", item.title)
        assertEquals("projectId", d.projectId, item.projectId)
        assertEquals("priority", d.priority, item.priority)
        assertEquals("status", d.status, item.status)
        assertEquals("scheduleHasTime", d.scheduleHasTime, item.scheduleHasTime)
        assertEquals("projectedDurationMinutes", d.projectedDurationMinutes, item.projectedDurationMinutes)
        assertEquals("pomodoroWorkMinutes", d.pomodoroWorkMinutes, item.pomodoroWorkMinutes)
        assertEquals("pomodoroBreakMinutes", d.pomodoroBreakMinutes, item.pomodoroBreakMinutes)
        assertEquals("pomodoroWorkPeriods", d.pomodoroWorkPeriods, item.pomodoroWorkPeriods)
        assertEquals("pomodoroBreakCount", d.pomodoroBreakCount, item.pomodoroBreakCount)
        assertEquals("pomodoroPhase", d.pomodoroPhase, item.pomodoroPhase)
        assertEquals("currentPeriodIndex", d.currentPeriodIndex, item.currentPeriodIndex)
        assertEquals("phaseElapsedSeconds", d.phaseElapsedSeconds, item.phaseElapsedSeconds)
        assertEquals("progressPercent", d.progressPercent, item.progressPercent)
        assertEquals("elapsedSeconds", d.elapsedSeconds, item.elapsedSeconds)
        assertEquals("sessionStartedAtMillis", d.sessionStartedAtMillis, item.sessionStartedAtMillis)
        assertEquals("recurrenceType", d.recurrenceType, item.recurrenceType)
        assertEquals("recurrenceDaysMask", d.recurrenceDaysMask, item.recurrenceDaysMask)
        assertEquals("recurrenceIntervalDays", d.recurrenceIntervalDays, item.recurrenceIntervalDays)
    }

    @Test
    fun projectDecodesWithSharedModelDefaultsWhenFieldsAbsent() {
        val project = WearSyncCodec.decodeSnapshot(
            """{"userId":"u1","projects":[{"id":"legacy"}]}"""
        ).projects.single()
        val d = SharedProject()
        assertEquals("id", "legacy", project.id)
        assertEquals("name", d.name, project.name)
        assertEquals("description", d.description, project.description)
        assertEquals("colorKey", d.colorKey, project.colorKey)
        assertEquals("iconKey", d.iconKey, project.iconKey)
        assertEquals("archived", d.archived, project.archived)
    }

    @Test
    fun commandDecodesWithSharedModelDefaultsWhenFieldsAbsent() {
        val decoded = WearSyncCodec.decodeCommand("""{"commandId":"c","type":"START_SESSION"}""")
        assertNotNull(decoded)
        // issuedAtMillis defaults to System.currentTimeMillis() at construction time, so it can
        // differ by 1ms between two separate constructions. Pin it before comparing.
        assertCommandEquals(
            WearCommand(commandId = "c", type = WearCommandType.START_SESSION, issuedAtMillis = decoded!!.issuedAtMillis),
            decoded,
            "WearCommand defaults"
        )
    }
}
