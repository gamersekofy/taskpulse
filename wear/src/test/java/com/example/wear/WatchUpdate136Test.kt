package com.example.wear

import com.example.wear.ui.components.WATCH_CONFETTI_COUNT
import com.example.wear.ui.components.WATCH_CONFETTI_MAX_SPAWN_Y
import com.example.wear.ui.components.WATCH_CONFETTI_STREAMER_COUNT
import com.example.wear.ui.components.WATCH_SPARK_DELAY_MS
import com.example.wear.ui.components.WATCH_SPARK_FLASH_DURATION_SEC
import com.example.wear.ui.components.WATCH_SPARK_PARTICLE_COUNT
import com.example.wear.ui.components.WATCH_SPARK_STREAK_COUNT
import com.example.wear.ui.components.WATCH_SPOTLIGHT_EXIT_CARD_MS
import com.example.wear.ui.components.WATCH_SPOTLIGHT_EXIT_STAGE_MS
import com.example.wear.ui.components.WATCH_SPOTLIGHT_HOLD_TOTAL_MS
import com.example.wear.ui.components.WatchAuroraClock
import com.example.wear.ui.components.sampleWatchConfettiSpawn
import com.example.wear.ui.components.watchSparkColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.PI
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WatchUpdate136Test {

    @Test
    fun watchAuroraClock_isContinuousDeterministicAndWrapsCleanly() {
        val t = 7_500L
        assertEquals(WatchAuroraClock.wavePhaseRad(t), WatchAuroraClock.wavePhaseRad(t), 0f)
        assertEquals(WatchAuroraClock.hueShiftRad(t), WatchAuroraClock.hueShiftRad(t), 0f)
        assertNotEquals(
            WatchAuroraClock.hueShiftRad(0L),
            WatchAuroraClock.hueShiftRad(WatchAuroraClock.HUE_CYCLE_PERIOD_MS / 2L)
        )
        assertEquals(
            0f,
            WatchAuroraClock.wavePhaseRad(WatchAuroraClock.WAVE_PERIOD_MS),
            1e-5f
        )
        assertEquals(
            0f,
            WatchAuroraClock.hueShiftRad(WatchAuroraClock.HUE_CYCLE_PERIOD_MS),
            1e-5f
        )
        assertEquals(
            WatchAuroraClock.hueShiftRad(t),
            WatchAuroraClock.hueShiftRad(t + WatchAuroraClock.HUE_CYCLE_PERIOD_MS * 3L),
            1e-4f
        )
        assertEquals(
            PI.toFloat(),
            WatchAuroraClock.hueShiftRad(WatchAuroraClock.HUE_CYCLE_PERIOD_MS / 2L),
            1e-4f
        )
    }

    @Test
    fun sampleWatchConfettiSpawn_allLanesOriginateFromTopAndFallDownward() {
        val rng = Random(136)
        repeat(200) { idx ->
            val spawn = sampleWatchConfettiSpawn(index = idx, depth = 1.0f, rng = rng)
            assertTrue(
                "Lane ${idx % 4} spawned too low: y=${spawn.y}",
                spawn.y <= WATCH_CONFETTI_MAX_SPAWN_Y
            )
            assertTrue(
                "Lane ${idx % 4} must travel downward: vy=${spawn.vy}",
                spawn.vy > 0f
            )
            assertTrue("x out of horizontal band: ${spawn.x}", spawn.x in 0f..1f)
            assertTrue("delaySec must be non-negative", spawn.delaySec >= 0f)
        }
    }

    @Test
    fun watchParticleAndSpotlightConstants_matchParitySpec() {
        assertTrue(WATCH_CONFETTI_COUNT >= 64)
        assertTrue(WATCH_CONFETTI_STREAMER_COUNT >= 10)
        assertEquals(96, WATCH_SPARK_PARTICLE_COUNT)
        assertEquals(62, WATCH_SPARK_STREAK_COUNT)
        assertEquals(0.62f, WATCH_SPARK_FLASH_DURATION_SEC, 1e-4f)
        assertEquals(160L, WATCH_SPARK_DELAY_MS)
        assertEquals(3450L, WATCH_SPOTLIGHT_HOLD_TOTAL_MS)
        assertTrue(WATCH_SPOTLIGHT_EXIT_CARD_MS >= 600)
        assertTrue(WATCH_SPOTLIGHT_EXIT_STAGE_MS >= 700)
    }

    @Test
    fun watchSparkColor_coolsFromWhiteHotToDarkEmberAndFadesOut() {
        val hot = watchSparkColor(0f)
        val mid = watchSparkColor(0.5f)
        val ember = watchSparkColor(1f)

        assertTrue("Expected hot core to be bright white-gold", hot.red > 0.9f && hot.blue > 0.8f)
        assertTrue("Expected mid spark to drop blue below red", mid.red > mid.blue + 0.4f)
        assertTrue("Expected ember to cool and dim", ember.red < hot.red && ember.alpha == 0f)
    }
}
