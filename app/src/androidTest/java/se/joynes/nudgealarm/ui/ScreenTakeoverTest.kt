package se.joynes.nudgealarm.ui

import android.app.Activity
import android.content.Context
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import se.joynes.nudgealarm.notification.ScreenTakeover
import se.joynes.nudgealarm.service.ReminderService
import se.joynes.nudgealarm.storage.SettingsStore

class ScreenTakeoverTest {
    @get:Rule val compose = createComposeRule()

    private val quest = ReminderService.ActiveReminder("trash", "Kasta skräp", 1_000L, null, "trash@1")

    @Test fun takeoverListsQuestsAndLaterUnlocksAfterCountdown() {
        val completed = mutableListOf<String>()
        val snoozed = mutableListOf<Pair<String, Int>>()
        var later = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            QuestTakeoverScreen(listOf(quest), onComplete = { completed += it },
                onSnooze = { id, m -> snoozed += id to m }, onOpenApp = {}, onLater = { later++ }, laterDelaySeconds = 2)
        }
        compose.onNodeWithText("KASTA SKRÄP").assertExists()
        compose.onNodeWithTag("takeoverLater").assertIsNotEnabled()
        compose.mainClock.advanceTimeBy(2_100)
        compose.onNodeWithTag("takeoverLater").assertIsEnabled().performClick()
        compose.onNodeWithTag("takeoverComplete").performClick()
        compose.onNodeWithTag("takeoverSnooze").performClick()
        assertEquals(1, later)
        assertEquals(listOf("trash"), completed)
        assertEquals(listOf("trash" to 15), snoozed)
    }

    @Test fun unlockOpensTakeoverOverOtherApps() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.executeShellCommand("appops set ${context.packageName} SYSTEM_ALERT_WINDOW allow").close()
        val settings = SettingsStore(context)
        settings.screenTakeoverEnabled = true
        settings.screenTakeoverLastShownAt = 0L
        ReminderService.dueQuests.value = listOf(quest)
        try {
            var waited = 0
            while (!ScreenTakeover.canDrawOverlays(context) && waited < 5_000) { Thread.sleep(100); waited += 100 }
            assertTrue(ScreenTakeover.maybeShow(context, 1, ScreenTakeover.Reason.UNLOCK))
            var activity: Activity? = null
            repeat(50) {
                if (activity == null) {
                    InstrumentationRegistry.getInstrumentation().runOnMainSync {
                        activity = ActivityLifecycleMonitorRegistry.getInstance()
                            .getActivitiesInStage(Stage.RESUMED).firstOrNull { it is QuestTakeoverActivity }
                    }
                    if (activity == null) Thread.sleep(100)
                }
            }
            assertTrue("takeover activity should be resumed", activity != null)
            // Cooldown blocks an immediate repeat on the next unlock.
            assertTrue(!ScreenTakeover.maybeShow(context, 1, ScreenTakeover.Reason.UNLOCK))
            ReminderService.dueQuests.value = emptyList()
            var finished = false
            repeat(40) {
                if (!finished) { Thread.sleep(100); finished = activity!!.isFinishing || activity!!.isDestroyed }
            }
            assertTrue("takeover closes when no quests remain", finished)
        } finally {
            settings.screenTakeoverEnabled = false
            ReminderService.dueQuests.value = emptyList()
            automation.executeShellCommand("appops set ${context.packageName} SYSTEM_ALERT_WINDOW default").close()
        }
    }
}
