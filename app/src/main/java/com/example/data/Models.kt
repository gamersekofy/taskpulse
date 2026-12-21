package com.example.data

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberUrgent
import com.example.ui.theme.BerryAccent
import com.example.ui.theme.BerryContainer
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.DarkAmberContainer
import com.example.ui.theme.DarkAmberUrgent
import com.example.ui.theme.DarkBerryAccent
import com.example.ui.theme.DarkBerryContainer
import com.example.ui.theme.DarkCoralContainer
import com.example.ui.theme.DarkCoralPrimary
import com.example.ui.theme.DarkIndigoContainer
import com.example.ui.theme.DarkIndigoSecondary
import com.example.ui.theme.DarkMintContainer
import com.example.ui.theme.DarkMintTertiary
import com.example.ui.theme.DarkOnAmberContainer
import com.example.ui.theme.DarkOnBerryContainer
import com.example.ui.theme.DarkOnCoralContainer
import com.example.ui.theme.DarkOnIndigoContainer
import com.example.ui.theme.DarkOnMintContainer
import com.example.ui.theme.DarkOnSkyContainer
import com.example.ui.theme.DarkSkyAccent
import com.example.ui.theme.DarkSkyContainer
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintTertiary
import com.example.ui.theme.OnAmberContainer
import com.example.ui.theme.OnBerryContainer
import com.example.ui.theme.OnCoralContainer
import com.example.ui.theme.OnIndigoContainer
import com.example.ui.theme.OnMintContainer
import com.example.ui.theme.OnSkyContainer
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SkyContainer
import com.example.shared.SharedPomodoroEngine
import com.example.shared.SharedPomodoroSlot
import com.example.shared.SharedPomodoroSnapshot
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedWorkItem
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ProjectColor(
    val label: String,
    val solid: Color,
    val darkAccent: Color,
    val container: Color,
    val onContainer: Color,
    val darkContainer: Color,
    val darkOnContainer: Color
) {
    CORAL(
        label = "Coral",
        solid = CoralPrimary,
        darkAccent = DarkCoralPrimary,
        container = CoralContainer,
        onContainer = OnCoralContainer,
        darkContainer = DarkCoralContainer,
        darkOnContainer = DarkOnCoralContainer
    ),
    INDIGO(
        label = "Indigo",
        solid = IndigoSecondary,
        darkAccent = DarkIndigoSecondary,
        container = IndigoContainer,
        onContainer = OnIndigoContainer,
        darkContainer = DarkIndigoContainer,
        darkOnContainer = DarkOnIndigoContainer
    ),
    MINT(
        label = "Mint",
        solid = MintTertiary,
        darkAccent = DarkMintTertiary,
        container = MintContainer,
        onContainer = OnMintContainer,
        darkContainer = DarkMintContainer,
        darkOnContainer = DarkOnMintContainer
    ),
    AMBER(
        label = "Amber",
        solid = AmberUrgent,
        darkAccent = DarkAmberUrgent,
        container = AmberContainer,
        onContainer = OnAmberContainer,
        darkContainer = DarkAmberContainer,
        darkOnContainer = DarkOnAmberContainer
    ),
    BERRY(
        label = "Berry",
        solid = BerryAccent,
        darkAccent = DarkBerryAccent,
        container = BerryContainer,
        onContainer = OnBerryContainer,
        darkContainer = DarkBerryContainer,
        darkOnContainer = DarkOnBerryContainer
    ),
    SKY(
        label = "Sky",
        solid = SkyAccent,
        darkAccent = DarkSkyAccent,
        container = SkyContainer,
        onContainer = OnSkyContainer,
        darkContainer = DarkSkyContainer,
        darkOnContainer = DarkOnSkyContainer
    );

    @Composable
    fun vibrantColor(darkTheme: Boolean = LocalIsDarkTheme.current): Color =
        if (darkTheme) darkAccent else solid

    @Composable
    fun onVibrantColor(darkTheme: Boolean = LocalIsDarkTheme.current): Color =
        if (darkTheme) Color(0xFF13111C) else Color.White

    @Composable
    fun badgeContainerColor(darkTheme: Boolean = LocalIsDarkTheme.current): Color =
        if (darkTheme) darkContainer else container

    @Composable
    fun badgeContentColor(darkTheme: Boolean = LocalIsDarkTheme.current): Color =
        if (darkTheme) darkOnContainer else onContainer

    companion object {
        fun safeValueOf(raw: String): ProjectColor =
            entries.firstOrNull { it.name == raw } ?: CORAL
    }
}

enum class ProjectIcon(val label: String, val vector: ImageVector) {
    ROCKET("Launch", Icons.Rounded.RocketLaunch),
    PALETTE("Design", Icons.Rounded.Palette),
    CODE("Build", Icons.Rounded.Code),
    BOOK("Study", Icons.AutoMirrored.Rounded.MenuBook),
    BOLT("Sprint", Icons.Rounded.Bolt),
    HEART("Life", Icons.Rounded.Favorite),
    CLASS("Class", Icons.Rounded.School);

    companion object {
        fun safeValueOf(raw: String): ProjectIcon =
            entries.firstOrNull { it.name == raw } ?: ROCKET
    }
}

enum class WorkPriority(val label: String, val icon: ImageVector) {
    LOW("Chill", Icons.Rounded.Spa),
    MEDIUM("Focus", Icons.Rounded.Bolt),
    HIGH("Urgent", Icons.Rounded.PriorityHigh);

    companion object {
        fun safeValueOf(raw: String): WorkPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class WorkStatus(val label: String) {
    TODO("Planned"),
    IN_PROGRESS("In Session"),
    PAUSED("Paused"),
    DONE("Completed");

    companion object {
        fun safeValueOf(raw: String): WorkStatus =
            entries.firstOrNull { it.name == raw } ?: TODO
    }
}

enum class PomodoroPhase(val label: String) {
    WORK("Work"),
    BREAK("Break");

    companion object {
        fun safeValueOf(raw: String): PomodoroPhase =
            entries.firstOrNull { it.name == raw } ?: WORK
    }
}

enum class PomodoroSlotState {
    COMPLETED,
    ACTIVE,
    UPCOMING
}

data class PomodoroSlot(
    val isBreak: Boolean,
    val index: Int,
    val durationMinutes: Long,
    val state: PomodoroSlotState
) {
    val label: String
        get() = if (isBreak) "Break $index" else "Work $index"
}

data class PomodoroSnapshot(
    val currentPhase: PomodoroPhase,
    val currentPeriodIndex: Long,
    val totalWorkPeriods: Long,
    val totalBreakCount: Long,
    val phaseDurationSeconds: Long,
    val phaseElapsedSeconds: Long,
    val phaseRemainingSeconds: Long,
    val overtimeSeconds: Long,
    val phaseFraction: Float,
    val overallFraction: Float,
    val slots: List<PomodoroSlot>,
    val activeSlotIndex: Int,
    val nextSlot: PomodoroSlot?,
    val previousSlot: PomodoroSlot? = null
)

@Keep
@IgnoreExtraProperties
data class Project(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val colorKey: String = ProjectColor.CORAL.name,
    val iconKey: String = ProjectIcon.ROCKET.name,
    val deadlineMillis: Long = 0L,
    val archived: Boolean = false,
    val autoDeleteOnComplete: Boolean = false,
    val protectedProject: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val accent: ProjectColor get() = ProjectColor.safeValueOf(colorKey)
    val icon: ProjectIcon get() = ProjectIcon.safeValueOf(iconKey)
}

@Keep
@IgnoreExtraProperties
data class WorkItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val title: String = "",
    val notes: String = "",
    val priority: String = WorkPriority.MEDIUM.name,
    val status: String = WorkStatus.TODO.name,
    val scheduledStartMillis: Long = 0L,
    val scheduleHasTime: Boolean = true,
    val projectedDurationMinutes: Long = 50L,
    val deadlineMillis: Long = 0L,
    val deadlineHasTime: Boolean = false,
    val progressPercent: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val sessionStartedAtMillis: Long = 0L,
    val pomodoroWorkMinutes: Long = 0L,
    val pomodoroBreakMinutes: Long = 5L,
    val pomodoroWorkPeriods: Long = 0L,
    val pomodoroBreakCount: Long = -1L,
    val pomodoroPhase: String = PomodoroPhase.WORK.name,
    val currentPeriodIndex: Long = 1L,
    val phaseElapsedSeconds: Long = 0L,
    val recurrenceType: String = SharedRecurrenceEngine.RECURRENCE_NONE,
    val recurrenceDaysMask: Long = 0L,
    val recurrenceIntervalDays: Long = 1L,
    val recurrenceMaxCount: Long = 0L,
    val recurrenceCompletedCount: Long = 0L,
    val recurrenceEndAfterDays: Long = 0L,
    val recurrenceEndAnchorMillis: Long = 0L,
    val recurrenceSeriesFinished: Boolean = false,
    val enableDndDuringFocus: Boolean = false,
    val publicName: String = "",
    val cardFinishOverride: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val priorityEnum: WorkPriority get() = WorkPriority.safeValueOf(priority)
    val statusEnum: WorkStatus get() = WorkStatus.safeValueOf(status)
    val phaseEnum: PomodoroPhase get() = PomodoroPhase.safeValueOf(pomodoroPhase)

    val isRecurring: Boolean
        get() = SharedRecurrenceEngine.isRecurring(
            recurrenceType = recurrenceType,
            recurrenceDaysMask = recurrenceDaysMask,
            recurrenceIntervalDays = recurrenceIntervalDays
        )

    fun recurrenceSummary(): String = SharedRecurrenceEngine.formatSummaryLabel(
        recurrenceType = recurrenceType,
        recurrenceDaysMask = recurrenceDaysMask,
        recurrenceIntervalDays = recurrenceIntervalDays
    )

    fun recurrenceBoundBadge(): String? = SharedRecurrenceEngine.formatBoundBadgeLabel(
        status = status,
        recurrenceType = recurrenceType,
        recurrenceDaysMask = recurrenceDaysMask,
        recurrenceIntervalDays = recurrenceIntervalDays,
        recurrenceMaxCount = recurrenceMaxCount,
        recurrenceCompletedCount = recurrenceCompletedCount,
        recurrenceEndAfterDays = recurrenceEndAfterDays,
        recurrenceEndAnchorMillis = recurrenceEndAnchorMillis,
        recurrenceSeriesFinished = recurrenceSeriesFinished
    )

    // All Pomodoro math lives in :shared (`SharedPomodoroEngine`) so the phone, the watch,
    // the Live Updates notification, and the Glance widgets cannot silently diverge.
    // `PomodoroEngineParityTest` locks this delegation against the shared implementation.
    val effectiveWorkPeriods: Long get() = sharedProjection.effectiveWorkPeriods
    val effectiveWorkMinutes: Long get() = sharedProjection.effectiveWorkMinutes
    val effectiveBreakCount: Long get() = sharedProjection.effectiveBreakCount
    val effectiveBreakMinutes: Long get() = sharedProjection.effectiveBreakMinutes
    val totalWorkMinutes: Long get() = sharedProjection.totalWorkMinutes
    val totalBreakMinutes: Long get() = sharedProjection.totalBreakMinutes
    val totalPomodoroMinutes: Long get() = sharedProjection.totalPomodoroMinutes
    val projectedSeconds: Long get() = sharedProjection.projectedSeconds

    /** Config-only projection; deliberately excludes timestamps so it is cheap to build. */
    private val sharedProjection: SharedWorkItem
        get() = SharedWorkItem(
            id = id,
            projectId = projectId,
            status = status,
            projectedDurationMinutes = projectedDurationMinutes,
            pomodoroWorkMinutes = pomodoroWorkMinutes,
            pomodoroBreakMinutes = pomodoroBreakMinutes,
            pomodoroWorkPeriods = pomodoroWorkPeriods,
            pomodoroBreakCount = pomodoroBreakCount,
            recurrenceType = recurrenceType,
            recurrenceDaysMask = recurrenceDaysMask,
            recurrenceIntervalDays = recurrenceIntervalDays,
            recurrenceMaxCount = recurrenceMaxCount,
            recurrenceCompletedCount = recurrenceCompletedCount,
            recurrenceEndAfterDays = recurrenceEndAfterDays,
            recurrenceEndAnchorMillis = recurrenceEndAnchorMillis,
            recurrenceSeriesFinished = recurrenceSeriesFinished
        )

    /** Projection carrying the live-session cursor fields needed to compute a snapshot. */
    private fun sharedLiveProjection(): SharedWorkItem = sharedProjection.copy(
        scheduledStartMillis = scheduledStartMillis,
        scheduleHasTime = scheduleHasTime,
        deadlineMillis = deadlineMillis,
        deadlineHasTime = deadlineHasTime,
        pomodoroPhase = pomodoroPhase,
        currentPeriodIndex = currentPeriodIndex,
        phaseElapsedSeconds = phaseElapsedSeconds,
        sessionStartedAtMillis = sessionStartedAtMillis,
        elapsedSeconds = elapsedSeconds,
        progressPercent = progressPercent
    )

    fun buildPomodoroTimeline(): List<PomodoroSlot> =
        SharedPomodoroEngine.buildTimeline(
            effectiveWorkPeriods = effectiveWorkPeriods,
            effectiveWorkMinutes = effectiveWorkMinutes,
            effectiveBreakCount = effectiveBreakCount,
            effectiveBreakMinutes = effectiveBreakMinutes
        ).map { it.toAppSlot(PomodoroSlotState.UPCOMING) }

    fun computePomodoroSnapshot(nowMillis: Long): PomodoroSnapshot =
        sharedLiveProjection().computePomodoroSnapshot(nowMillis).toAppSnapshot()

    fun livePhaseElapsedSeconds(nowMillis: Long): Long =
        computePomodoroSnapshot(nowMillis).phaseElapsedSeconds

    fun liveElapsedSeconds(nowMillis: Long): Long =
        sharedLiveProjection().liveElapsedSeconds(nowMillis)

    fun remainingSessionSeconds(nowMillis: Long): Long =
        computePomodoroSnapshot(nowMillis).phaseRemainingSeconds

    fun remainingPomodoroMinutes(nowMillis: Long): Long =
        ((projectedSeconds - liveElapsedSeconds(nowMillis)).coerceAtLeast(0L) + 59L) / 60L

    fun overtimeSeconds(nowMillis: Long): Long =
        computePomodoroSnapshot(nowMillis).overtimeSeconds

    fun liveProgressFraction(nowMillis: Long): Float =
        sharedLiveProjection().liveProgressFraction(nowMillis)
}

private fun SharedPomodoroSlot.toAppSlot(state: PomodoroSlotState): PomodoroSlot = PomodoroSlot(
    isBreak = isBreak,
    index = index,
    durationMinutes = durationMinutes,
    state = state
)

private fun SharedPomodoroSnapshot.toAppSnapshot(): PomodoroSnapshot = PomodoroSnapshot(
    currentPhase = PomodoroPhase.safeValueOf(currentPhase),
    currentPeriodIndex = currentPeriodIndex,
    totalWorkPeriods = totalWorkPeriods,
    totalBreakCount = totalBreakCount,
    phaseDurationSeconds = phaseDurationSeconds,
    phaseElapsedSeconds = phaseElapsedSeconds,
    phaseRemainingSeconds = phaseRemainingSeconds,
    overtimeSeconds = overtimeSeconds,
    phaseFraction = phaseFraction,
    overallFraction = overallFraction,
    slots = slots.map { slot ->
        val state = when {
            slot.isCompleted -> PomodoroSlotState.COMPLETED
            slot.isActive -> PomodoroSlotState.ACTIVE
            else -> PomodoroSlotState.UPCOMING
        }
        slot.toAppSlot(state)
    },
    activeSlotIndex = activeSlotIndex,
    nextSlot = nextSlot?.toAppSlot(PomodoroSlotState.UPCOMING),
    previousSlot = previousSlot?.toAppSlot(PomodoroSlotState.COMPLETED)
)

data class ProjectWithStats(
    val project: Project,
    val items: List<WorkItem>,
    val doneCount: Int,
    val totalCount: Int,
    val totalProjectedMinutes: Long,
    val totalElapsedSeconds: Long,
    val completionFraction: Float
)

fun Project.toShared(): SharedProject = SharedProject(
    id = id,
    userId = userId,
    name = name,
    description = description,
    colorKey = colorKey,
    iconKey = iconKey,
    deadlineMillis = deadlineMillis,
    archived = archived,
    autoDeleteOnComplete = autoDeleteOnComplete,
    protectedProject = protectedProject,
    createdAtMillis = createdAt?.toDate()?.time ?: 0L,
    updatedAtMillis = updatedAt?.toDate()?.time ?: 0L
)

fun WorkItem.toShared(): SharedWorkItem = SharedWorkItem(
    id = id,
    userId = userId,
    projectId = projectId,
    title = title,
    notes = notes,
    priority = priority,
    status = status,
    scheduledStartMillis = scheduledStartMillis,
    scheduleHasTime = scheduleHasTime,
    projectedDurationMinutes = projectedDurationMinutes,
    deadlineMillis = deadlineMillis,
    deadlineHasTime = deadlineHasTime,
    progressPercent = progressPercent,
    elapsedSeconds = elapsedSeconds,
    sessionStartedAtMillis = sessionStartedAtMillis,
    pomodoroWorkMinutes = pomodoroWorkMinutes,
    pomodoroBreakMinutes = pomodoroBreakMinutes,
    pomodoroWorkPeriods = pomodoroWorkPeriods,
    pomodoroBreakCount = pomodoroBreakCount,
    pomodoroPhase = pomodoroPhase,
    currentPeriodIndex = currentPeriodIndex,
    phaseElapsedSeconds = phaseElapsedSeconds,
    recurrenceType = recurrenceType,
    recurrenceDaysMask = recurrenceDaysMask,
    recurrenceIntervalDays = recurrenceIntervalDays,
    recurrenceMaxCount = recurrenceMaxCount,
    recurrenceCompletedCount = recurrenceCompletedCount,
    recurrenceEndAfterDays = recurrenceEndAfterDays,
    recurrenceEndAnchorMillis = recurrenceEndAnchorMillis,
    recurrenceSeriesFinished = recurrenceSeriesFinished,
    enableDndDuringFocus = enableDndDuringFocus,
    publicName = publicName,
    cardFinishOverride = cardFinishOverride,
    createdAtMillis = createdAt?.toDate()?.time ?: 0L,
    updatedAtMillis = updatedAt?.toDate()?.time ?: 0L
)
