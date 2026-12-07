package com.example.shared

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Moved out of `:app`'s ViewModel so the quick-capture icon heuristic is unit-testable. */
class NlpProjectHeuristicsTest {

    @Test
    fun detectsCourseworkKeywords() {
        listOf(
            "Math 101",
            "CS 61A",
            "Study group",
            "Lab report",
            "Final exam prep",
            "Homework 4",
            "History essay",
            "Chem quiz",
            "Semester planning",
            "Midterm review"
        ).forEach { text ->
            assertTrue("\"$text\" should read as academic", NlpProjectHeuristics.isAcademicKeywordMatch(text))
        }
    }

    @Test
    fun ignoresNonAcademicText() {
        listOf(
            "Ship the release",
            "Grocery run",
            "Call the dentist",
            "Write blog post",
            ""
        ).forEach { text ->
            assertFalse("\"$text\" should not read as academic", NlpProjectHeuristics.isAcademicKeywordMatch(text))
        }
    }

    @Test
    fun matchingIsCaseInsensitive() {
        assertTrue(NlpProjectHeuristics.isAcademicKeywordMatch("MATH"))
        assertTrue(NlpProjectHeuristics.isAcademicKeywordMatch("Homework"))
        assertTrue(NlpProjectHeuristics.isAcademicKeywordMatch("EXAM"))
    }

    @Test
    fun matchesSubstringsNotJustWholeWords() {
        // Deliberate: "bio" and "cs" are short, so substring matching is the documented
        // behavior (e.g. "Biology" -> "bio").
        assertTrue(NlpProjectHeuristics.isAcademicKeywordMatch("Biology notes"))
        assertTrue(NlpProjectHeuristics.isAcademicKeywordMatch("Algorithms course"))
    }
}
