package com.example.shared

import kotlin.math.abs

/**
 * Generates clean, neutral, human-readable public aliases for tasks inside protected projects
 * so Focus, Today, Schedule, Search, Wear OS, widgets, notifications, and chat never leak
 * sensitive titles.
 */
object PublicAliasGenerator {

    private val adjectives = listOf(
        "Amber", "Azure", "Cedar", "Cobalt", "Coral", "Dawn", "Dusk", "Fern",
        "Flint", "Frost", "Harbor", "Hazel", "Indigo", "Ivory", "Jade", "Linden",
        "Maple", "Meadow", "Mist", "Moss", "Nova", "Opal", "Pebble", "Pine",
        "Quartz", "River", "Sage", "Slate", "Solar", "Spruce", "Stone", "Willow"
    )

    private val nouns = listOf(
        "Block", "Card", "Draft", "Entry", "Item", "Log", "Note", "Plan",
        "Point", "Slot", "Step", "Task", "Unit", "Work"
    )

    fun generate(seed: String = "", existingAliases: Set<String> = emptySet()): String {
        val normalizedExisting = existingAliases.map { it.lowercase() }.toSet()
        val baseHash = abs(if (seed.isNotBlank()) seed.hashCode() else System.nanoTime().hashCode())
        val adjIdx = baseHash % adjectives.size
        val nounIdx = (baseHash / adjectives.size) % nouns.size
        val base = "${adjectives[adjIdx]} ${nouns[nounIdx]}"
        if (base.lowercase() !in normalizedExisting) return base

        for (i in 2..99) {
            val candidate = "$base $i"
            if (candidate.lowercase() !in normalizedExisting) return candidate
        }
        return "Private Task ${(baseHash % 900) + 100}"
    }

    /**
     * Resolves the display title for a task based on whether its owning project is protected
     * and currently locked.
     */
    fun displayTitle(
        item: SharedWorkItem,
        project: SharedProject?,
        unlockedProjectIds: Set<String>
    ): String {
        val isLocked = project?.protectedProject == true && project.id !in unlockedProjectIds
        if (!isLocked) return item.title
        return item.publicName.takeIf { it.isNotBlank() } ?: generate(seed = item.id.ifBlank { item.title })
    }

    fun isProjectLocked(project: SharedProject?, unlockedProjectIds: Set<String>): Boolean =
        project?.protectedProject == true && project.id !in unlockedProjectIds
}
