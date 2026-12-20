package com.example

import com.example.data.Project
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.nlp.LocalScheduleChatEngine
import com.example.shared.NlpHighlightSpan
import com.example.shared.NlpTokenCategory
import com.example.shared.PublicAliasGenerator
import com.example.shared.SharedCardMaterial
import com.example.shared.SharedProject
import com.example.shared.SharedWorkItem
import com.example.ui.DashboardData
import com.example.ui.sheets.stripOnlyActiveHighlightSpans
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskPulse143Test {

    @Test
    fun publicAliasGenerator_isDeterministicUniqueAndMasksOnlyWhenLocked() {
        val first = PublicAliasGenerator.generate(seed = "item_alpha")
        val second = PublicAliasGenerator.generate(seed = "item_alpha")
        assertEquals(first, second)

        val collisionFree = PublicAliasGenerator.generate(
            seed = "item_alpha",
            existingAliases = setOf(first)
        )
        assertNotEquals(first, collisionFree)

        val lockedProject = SharedProject(id = "p_secret", name = "Vault", protectedProject = true)
        val secretItem = SharedWorkItem(
            id = "w_secret",
            projectId = "p_secret",
            title = "Renew passport",
            publicName = "Cedar Block"
        )

        assertTrue(PublicAliasGenerator.isProjectLocked(lockedProject, emptySet()))
        assertEquals("Cedar Block", PublicAliasGenerator.displayTitle(secretItem, lockedProject, emptySet()))
        assertEquals(
            "Renew passport",
            PublicAliasGenerator.displayTitle(secretItem, lockedProject, setOf("p_secret"))
        )
        assertFalse(PublicAliasGenerator.isProjectLocked(lockedProject, setOf("p_secret")))
    }

    @Test
    fun stripOnlyActiveHighlightSpans_keepsDismissedDateWordsInTitle() {
        val raw = "Review notes tomorrow"
        val resultWithoutDateSpan = stripOnlyActiveHighlightSpans(rawInput = raw, activeSpans = emptyList())
        assertEquals("Review notes tomorrow", resultWithoutDateSpan)

        val withActiveDateSpan = listOf(
            NlpHighlightSpan(category = NlpTokenCategory.SCHEDULE, start = 13, endExclusive = 21)
        )
        assertEquals("Review notes", stripOnlyActiveHighlightSpans(raw, withActiveDateSpan))
    }

    @Test
    fun cardMaterialDeck_hasEightDistinctStyles() {
        assertEquals(8, SharedCardMaterial.entries.size)
        val mapped = (0 until 8).map { SharedCardMaterial.forCardStyleIndex(it) }.toSet()
        assertEquals(8, mapped.size)
    }

    @Test
    fun localScheduleChatEngine_masksProtectedTaskTitlesInReportsAndSuggestions() = runBlocking {
        val now = 1_766_200_000_000L
        val secretProject = Project(
            id = "proj_vault",
            name = "Private Health",
            protectedProject = true
        )
        val openProject = Project(
            id = "proj_study",
            name = "Culinary",
            autoDeleteOnComplete = true
        )
        val secretTask = WorkItem(
            id = "t_secret",
            projectId = "proj_vault",
            title = "Doctor appointment secret",
            publicName = "Slate Entry",
            status = WorkStatus.TODO.name,
            scheduledStartMillis = now
        )
        val openTask = WorkItem(
            id = "t_open",
            projectId = "proj_study",
            title = "Pasta prep",
            status = WorkStatus.TODO.name,
            scheduledStartMillis = now
        )
        val data = DashboardData(
            projects = listOf(secretProject, openProject),
            workItems = listOf(secretTask, openTask),
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = null
        )

        val chips = LocalScheduleChatEngine.buildSuggestionChips(data, now, unlockedProjectIds = emptySet())
        assertTrue(chips.none { it.contains("Private Health", ignoreCase = true) })

        val reply = LocalScheduleChatEngine.respond(
            userPrompt = "Daily report",
            data = data,
            nowMillis = now,
            unlockedProjectIds = emptySet(),
            aiCoreAvailable = false
        )
        assertFalse(reply.text.contains("Doctor appointment secret", ignoreCase = true))
        assertTrue(reply.text.contains("Slate Entry"))
        assertTrue(reply.text.contains("Pasta prep"))

        val unlockedReply = LocalScheduleChatEngine.respond(
            userPrompt = "Daily report",
            data = data,
            nowMillis = now,
            unlockedProjectIds = setOf("proj_vault"),
            aiCoreAvailable = false
        )
        assertTrue(unlockedReply.text.contains("Doctor appointment secret"))

        assertTrue(openProject.toShared().autoDeleteOnComplete)
        assertTrue(secretProject.toShared().protectedProject)
    }
}
