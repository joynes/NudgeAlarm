package se.joynes.nudgealarm.notification

import android.content.Context
import android.content.Intent
import android.provider.Settings
import se.joynes.nudgealarm.storage.SettingsStore
import se.joynes.nudgealarm.ui.QuestTakeoverActivity

/**
 * Opens a full-screen quest list on top of whatever the user is doing, so open
 * quests are impossible to miss when the phone is on silent.
 */
object ScreenTakeover {
    enum class Reason { UNLOCK, NEW_QUEST }

    /** True while NudgeAlarm's own main screen is visible; no takeover is needed then. */
    @Volatile var appInForeground = false

    /** Pure decision logic, kept separate for unit tests. */
    internal fun shouldShow(
        enabled: Boolean,
        canDrawOverlays: Boolean,
        quietMode: Boolean,
        openQuestCount: Int,
        reason: Reason,
        now: Long,
        lastShownAt: Long,
        cooldownMinutes: Int
    ): Boolean {
        if (!enabled || !canDrawOverlays || quietMode || openQuestCount <= 0) return false
        if (reason == Reason.NEW_QUEST) return true
        val elapsed = now - lastShownAt
        return elapsed < 0 || elapsed >= cooldownMinutes * 60_000L
    }

    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun maybeShow(context: Context, openQuestCount: Int, reason: Reason, now: Long = System.currentTimeMillis()): Boolean {
        val settings = SettingsStore(context)
        val show = shouldShow(
            enabled = settings.screenTakeoverEnabled,
            canDrawOverlays = canDrawOverlays(context),
            quietMode = settings.quietMode,
            openQuestCount = openQuestCount,
            reason = reason,
            now = now,
            lastShownAt = settings.screenTakeoverLastShownAt,
            cooldownMinutes = settings.screenTakeoverCooldownMinutes
        )
        if (!show || appInForeground) return false
        settings.screenTakeoverLastShownAt = now
        return try {
            context.startActivity(Intent(context, QuestTakeoverActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
            })
            true
        } catch (_: Exception) {
            false
        }
    }
}
