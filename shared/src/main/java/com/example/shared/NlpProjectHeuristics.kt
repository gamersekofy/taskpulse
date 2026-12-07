package com.example.shared

/**
 * Small heuristics shared by the quick-capture flow so phone and watch pick the same
 * project icon/color when a natural-language capture implicitly creates a new project.
 *
 * Lives in `:shared` (rather than `:app`'s ViewModel) so it is unit-testable on the JVM and
 * reusable if quick capture is ever exposed on the watch.
 */
object NlpProjectHeuristics {

    private val ACADEMIC_KEYWORDS = listOf(
        "class", "course", "math", "calc", "bio", "chem", "phys", "cs",
        "hist", "eng", "lecture", "exam", "midterm", "final", "homework",
        "hw", "study", "lab", "semester", "quiz", "essay"
    )

    /** True when [text] looks like coursework, so a new project gets the CLASS icon. */
    fun isAcademicKeywordMatch(text: String): Boolean {
        val lower = text.lowercase()
        return ACADEMIC_KEYWORDS.any { lower.contains(it) }
    }
}
