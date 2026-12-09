package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SharedTaskSearchEngineTest {

    private val now: Long = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 8, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val projects = listOf(
        SharedProject(id = "p1", name = "Mobile Launch"),
        SharedProject(id = "p2", name = "Chemistry Lab")
    )

    private val items = listOf(
        SharedWorkItem(
            id = "w1",
            projectId = "p1",
            title = "Prepare release checklist",
            notes = "Verify Play Console AAB signatures",
            priority = "HIGH",
            status = "IN_PROGRESS",
            scheduledStartMillis = now + 3_600_000L,
            deadlineMillis = now - 60_000L // overdue
        ),
        SharedWorkItem(
            id = "w2",
            projectId = "p2",
            title = "Balance titration spreadsheet",
            notes = "Include molarity graphs",
            priority = "MEDIUM",
            status = "TODO",
            scheduledStartMillis = 0L,
            deadlineMillis = now + 7_200_000L // due today
        ),
        SharedWorkItem(
            id = "w3",
            projectId = "p1",
            title = "Polish icon contrast",
            notes = "Check round watch faces",
            priority = "LOW",
            status = "DONE",
            scheduledStartMillis = 0L,
            deadlineMillis = 0L
        )
    )

    @Test
    fun exactAndFuzzyQueriesMatchAndRankCorrectly() {
        val exact = SharedTaskSearchEngine.search(
            items = items,
            projects = projects,
            filter = SharedTaskSearchFilter(query = "release checklist"),
            nowMillis = now
        )
        assertEquals(listOf("w1"), exact.map { it.item.id })
        assertEquals(SharedTaskMatchKind.EXACT_PHRASE, exact.first().matchKind)

        // Typo-tolerant fuzzy search: "releese chcklist" or "titraton"
        val fuzzy = SharedTaskSearchEngine.search(
            items = items,
            projects = projects,
            filter = SharedTaskSearchFilter(query = "titraton"),
            nowMillis = now
        )
        assertEquals(listOf("w2"), fuzzy.map { it.item.id })
        assertEquals(SharedTaskMatchKind.FUZZY, fuzzy.first().matchKind)

        // Matches parent project name and notes
        val projectHit = SharedTaskSearchEngine.search(
            items = items,
            projects = projects,
            filter = SharedTaskSearchFilter(query = "chemistry"),
            nowMillis = now
        )
        assertEquals(listOf("w2"), projectHit.map { it.item.id })
    }

    @Test
    fun multiDimensionalFiltersNarrowTasksAccurately() {
        val activeOnly = SharedTaskSearchEngine.search(
            items = items,
            projects = projects,
            filter = SharedTaskSearchFilter(status = SearchStatusFilter.ACTIVE),
            nowMillis = now
        )
        assertEquals(listOf("w1", "w2"), activeOnly.map { it.item.id })

        val doneOnly = SharedTaskSearchEngine.search(
            items = items,
            projects = projects,
            filter = SharedTaskSearchFilter(status = SearchStatusFilter.DONE),
            nowMillis = now
        )
        assertEquals(listOf("w3"), doneOnly.map { it.item.id })

        val overdue = SharedTaskSearchEngine.search(
            items = items,
            projects = projects,
            filter = SharedTaskSearchFilter(dueWindow = SearchDueWindow.OVERDUE),
            nowMillis = now
        )
        assertEquals(listOf("w1"), overdue.map { it.item.id })

        val dueToday = SharedTaskSearchEngine.search(
            items = items,
            projects = projects,
            filter = SharedTaskSearchFilter(dueWindow = SearchDueWindow.DUE_TODAY),
            nowMillis = now
        )
        assertEquals(listOf("w1", "w2"), dueToday.map { it.item.id }.sorted())

        val inboxItem = SharedWorkItem(
            id = "w_inbox",
            projectId = "",
            title = "Pay internet bill",
            priority = "HIGH",
            status = "TODO"
        )
        val combined = SharedTaskSearchEngine.search(
            items = items + inboxItem,
            projects = projects,
            filter = SharedTaskSearchFilter(
                priorities = setOf("MEDIUM"),
                projectIds = setOf("p2"),
                dueWindow = SearchDueWindow.UNSCHEDULED
            ),
            nowMillis = now
        )
        assertEquals(listOf("w2"), combined.map { it.item.id })

        val inboxOnly = SharedTaskSearchEngine.search(
            items = items + inboxItem,
            projects = projects,
            filter = SharedTaskSearchFilter(
                projectIds = setOf(SharedRecurrenceEngine.INBOX_FILTER_KEY)
            ),
            nowMillis = now
        )
        assertEquals(listOf("w_inbox"), inboxOnly.map { it.item.id })

        val multiWorkspace = SharedTaskSearchEngine.search(
            items = items + inboxItem,
            projects = projects,
            filter = SharedTaskSearchFilter(
                projectIds = setOf(SharedRecurrenceEngine.INBOX_FILTER_KEY, "p2")
            ),
            nowMillis = now
        )
        assertEquals(setOf("w2", "w_inbox"), multiWorkspace.map { it.item.id }.toSet())

        assertTrue(SharedTaskSearchFilter(query = "abc", status = SearchStatusFilter.ACTIVE).activeFilterCount == 1)
    }
}
