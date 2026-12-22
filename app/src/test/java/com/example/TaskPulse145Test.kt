package com.example

import com.example.data.Project
import com.example.data.WorkItem
import com.example.nlp.AiCoreChatTurn
import com.example.nlp.AiCoreTaskEnhancer
import com.example.ui.safeToastTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskPulse145Test {

    @Test
    fun safeToastTitle_masksProtectedProjectTaskAndPreservesRegularTask() {
        val protectedProject = Project(
            id = "proj_secret",
            name = "Vault",
            protectedProject = true
        )
        val protectedItem = WorkItem(
            id = "item_secret",
            projectId = "proj_secret",
            title = "Shu shau",
            publicName = "Amber Pine"
        )
        assertEquals("Amber Pine", safeToastTitle(protectedItem, protectedProject))

        val normalProject = Project(
            id = "proj_work",
            name = "Work",
            protectedProject = false
        )
        val normalItem = WorkItem(
            id = "item_work",
            projectId = "proj_work",
            title = "Send invoice",
            publicName = "Silver Finch"
        )
        assertEquals("Send invoice", safeToastTitle(normalItem, normalProject))
    }

    @Test
    fun aiCoreTaskEnhancer_estimateTokenCountRoundsUpPerFourChars() {
        assertEquals(0, AiCoreTaskEnhancer.estimateTokenCount(""))
        assertEquals(1, AiCoreTaskEnhancer.estimateTokenCount("Hi"))
        assertEquals(1, AiCoreTaskEnhancer.estimateTokenCount("four"))
        assertEquals(2, AiCoreTaskEnhancer.estimateTokenCount("hello"))
    }

    @Test
    fun aiCoreTaskEnhancer_trimContextForBudgetRespectsLineBoundaries() {
        val context = listOf("Line one", "Line two", "Line three", "Line four").joinToString("\n")
        val trimmed = AiCoreTaskEnhancer.trimContextForBudget(context, maxChars = 20)
        assertEquals("Line one\nLine two", trimmed)
        assertTrue(trimmed.length <= 20)
        assertEquals(context, AiCoreTaskEnhancer.trimContextForBudget(context, maxChars = 200))
    }

    @Test
    fun aiCoreTaskEnhancer_trimHistoryForBudgetCapsTurnsAndChars() {
        val history = (1..6).map { index ->
            AiCoreChatTurn(isUser = index % 2 == 1, text = "Turn $index " + "x".repeat(120))
        }
        val trimmed = AiCoreTaskEnhancer.trimHistoryForBudget(
            history = history,
            maxTurns = 4,
            maxTotalChars = 260
        )
        assertTrue(trimmed.size in 1..4)
        assertEquals(history.last().text.take(180), trimmed.last().text)
        assertTrue(trimmed.sumOf { it.text.length } <= 260)
    }

    @Test
    fun aiCoreTaskEnhancer_describeAiCoreErrorIncludesActionableDetail() {
        val withMessage = AiCoreTaskEnhancer.describeAiCoreError(IllegalStateException("Context exceeded limit"))
        assertTrue(withMessage.contains("IllegalStateException"))
        assertTrue(withMessage.contains("Context exceeded limit"))

        val withoutMessage = AiCoreTaskEnhancer.describeAiCoreError(RuntimeException())
        assertTrue(withoutMessage.contains("RuntimeException"))
        assertFalse(withoutMessage == "On-device AI error")
    }
}
