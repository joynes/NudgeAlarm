package se.joynes.nudgealarm.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import se.joynes.nudgealarm.notification.ScreenTakeover.Reason
import se.joynes.nudgealarm.ui.takeoverCooldownLabel

class ScreenTakeoverTest {
    private fun decide(
        enabled: Boolean = true, overlay: Boolean = true, quiet: Boolean = false, count: Int = 2,
        reason: Reason = Reason.UNLOCK, now: Long = 3_600_000L, last: Long = 0L, cooldown: Int = 10
    ) = ScreenTakeover.shouldShow(enabled, overlay, quiet, count, reason, now, last, cooldown)

    @Test fun showsOnUnlockWhenQuestsOpen() = assertTrue(decide())
    @Test fun hiddenWhenDisabled() = assertFalse(decide(enabled = false))
    @Test fun hiddenWithoutOverlayPermission() = assertFalse(decide(overlay = false))
    @Test fun hiddenInQuietMode() = assertFalse(decide(quiet = true))
    @Test fun hiddenWithoutQuests() = assertFalse(decide(count = 0))

    @Test fun unlockRespectsCooldown() {
        assertFalse(decide(now = 9 * 60_000L, last = 0L))
        assertTrue(decide(now = 10 * 60_000L, last = 0L))
    }

    @Test fun zeroCooldownShowsEveryUnlock() = assertTrue(decide(now = 1_000L, last = 999L, cooldown = 0))
    @Test fun newQuestIgnoresCooldown() = assertTrue(decide(reason = Reason.NEW_QUEST, now = 1_000L, last = 999L))
    @Test fun clockMovedBackwardsShows() = assertTrue(decide(now = 1_000L, last = 5_000L))

    @Test fun cooldownLabels() {
        assertEquals("EVERY UNLOCK", takeoverCooldownLabel(0))
        assertEquals("30M", takeoverCooldownLabel(30))
    }
}
