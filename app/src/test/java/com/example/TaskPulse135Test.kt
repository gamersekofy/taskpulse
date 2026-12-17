package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.shared.ProjectStatsCalculator
import com.example.ui.components.EscapeAction
import com.example.ui.components.PullToRefreshBurstGuard
import com.example.ui.components.computeAdaptiveTiltParams
import com.example.ui.components.resolveEscapeAction
import com.example.ui.components.tuneAuroraTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TaskPulse135Test {

    @Test
    fun pickRandomCandidate_handlesEmptySingleAndExcludesCurrent() {
        assertNull(
            ProjectStatsCalculator.pickRandomCandidate<String>(
                candidates = emptyList(),
                currentId = null,
                idSelector = { it }
            )
        )
        assertEquals(
            "only",
            ProjectStatsCalculator.pickRandomCandidate(
                candidates = listOf("only"),
                currentId = "only",
                idSelector = { it }
            )
        )

        val candidates = listOf("a", "b", "c")
        val rng = Random(42)
        val seen = mutableSetOf<String>()
        repeat(40) {
            val pick = ProjectStatsCalculator.pickRandomCandidate(
                candidates = candidates,
                currentId = "b",
                idSelector = { it },
                random = rng
            )
            assertNotEquals("b", pick)
            if (pick != null) seen.add(pick)
        }
        assertEquals(setOf("a", "c"), seen)
    }

    @Test
    fun mediaPlayerPrimaryLabel_mapsRunningPausedAndIdle() {
        assertEquals("Pause", ProjectStatsCalculator.mediaPlayerPrimaryLabel(isRunning = true, isPaused = false))
        assertEquals("Resume", ProjectStatsCalculator.mediaPlayerPrimaryLabel(isRunning = false, isPaused = true))
        assertEquals("Focus", ProjectStatsCalculator.mediaPlayerPrimaryLabel(isRunning = false, isPaused = false))
    }

    @Test
    fun pullToRefreshBurstGuard_blocksContinuousOverscrollAndResetsAfterIdleOrTouch() {
        val guard = PullToRefreshBurstGuard(idleResetMs = 260L)

        // Scrolling upward consumes list scroll; leftover overscroll in same tick is absorbed.
        assertTrue(guard.shouldAbsorbOverscroll(consumedY = 48f, availableY = 12f, nowMs = 1_000L))
        // Immediately following wheel ticks within 260ms are absorbed.
        assertTrue(guard.shouldAbsorbOverscroll(consumedY = 0f, availableY = 30f, nowMs = 1_080L))
        assertTrue(guard.shouldAbsorbOverscroll(consumedY = 0f, availableY = 20f, nowMs = 1_160L))
        // Fling carryover right after burst is also absorbed.
        assertTrue(guard.shouldAbsorbFling(availableY = 420f, nowMs = 1_200L))
        guard.onFlingFinished(nowMs = 1_200L)

        // Still blocked before the idle timeout expires.
        assertTrue(guard.shouldAbsorbOverscroll(consumedY = 0f, availableY = 24f, nowMs = 1_350L))

        // After >= 260ms idle pause, a fresh upward scroll passes through to pull-to-refresh.
        assertFalse(guard.shouldAbsorbOverscroll(consumedY = 0f, availableY = 24f, nowMs = 1_700L))

        // A fresh touch press resets an active burst immediately without waiting 260ms.
        assertFalse(guard.shouldAbsorbOverscroll(consumedY = 60f, availableY = 0f, nowMs = 2_000L))
        assertTrue(guard.shouldAbsorbOverscroll(consumedY = 0f, availableY = 18f, nowMs = 2_040L))
        guard.onNewTouchDown()
        assertFalse(guard.shouldAbsorbOverscroll(consumedY = 0f, availableY = 18f, nowMs = 2_060L))
    }

    @Test
    fun computeAdaptiveTiltParams_scalesStrongerOnNarrowScreens() {
        val watch = computeAdaptiveTiltParams(widthDp = 180f)
        val phone = computeAdaptiveTiltParams(widthDp = 340f)
        val tablet = computeAdaptiveTiltParams(widthDp = 580f)

        assertTrue("Expected watch tilt (${watch.maxDegrees}) > phone (${phone.maxDegrees})", watch.maxDegrees > phone.maxDegrees)
        assertTrue("Expected phone tilt (${phone.maxDegrees}) > tablet (${tablet.maxDegrees})", phone.maxDegrees > tablet.maxDegrees)
        assertTrue("Expected tighter camera distance on phone than tablet", phone.cameraDistanceFactor < tablet.cameraDistanceFactor)
        assertTrue("Expected subtle press scale < 1", phone.pressScale < 1f)
    }

    @Test
    fun resolveEscapeAction_followsPopupThenFocusThenDismiss() {
        assertEquals(
            EscapeAction.CLOSE_INNER_POPUP,
            resolveEscapeAction(hasInnerPopup = true, hasFocusedTextInput = true)
        )
        assertEquals(
            EscapeAction.CLOSE_INNER_POPUP,
            resolveEscapeAction(hasInnerPopup = true, hasFocusedTextInput = false)
        )
        assertEquals(
            EscapeAction.CLEAR_TEXT_FOCUS,
            resolveEscapeAction(hasInnerPopup = false, hasFocusedTextInput = true)
        )
        assertEquals(
            EscapeAction.DISMISS,
            resolveEscapeAction(hasInnerPopup = false, hasFocusedTextInput = false)
        )
    }

    @Test
    fun tuneAuroraTone_boostsMutedSaturationInLightAndDarkModes() {
        val muted = Color(0xFFB8A9C9) // muted lavender
        val origHsv = FloatArray(3).also { android.graphics.Color.colorToHSV(muted.toArgb(), it) }
        val light = tuneAuroraTone(muted, darkTheme = false)
        val dark = tuneAuroraTone(muted, darkTheme = true)
        val lightHsv = FloatArray(3).also { android.graphics.Color.colorToHSV(light.toArgb(), it) }
        val darkHsv = FloatArray(3).also { android.graphics.Color.colorToHSV(dark.toArgb(), it) }

        assertTrue("Light mode aurora should boost saturation (${lightHsv[1]} vs ${origHsv[1]})", lightHsv[1] > origHsv[1])
        assertTrue("Dark mode aurora should boost saturation (${darkHsv[1]} vs ${origHsv[1]})", darkHsv[1] > origHsv[1])
    }
}
