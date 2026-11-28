package se.joynes.nudgealarm.ui

import android.content.Intent
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import se.joynes.nudgealarm.MainActivity
import se.joynes.nudgealarm.service.ReminderService
import se.joynes.nudgealarm.storage.SettingsStore
import se.joynes.nudgealarm.ui.theme.MegadriveBlack
import se.joynes.nudgealarm.ui.theme.MegadriveCyan
import se.joynes.nudgealarm.ui.theme.MegadriveGold
import se.joynes.nudgealarm.ui.theme.MegadriveGreen
import se.joynes.nudgealarm.ui.theme.MegadriveRed
import se.joynes.nudgealarm.ui.theme.MegadriveSurface
import se.joynes.nudgealarm.ui.theme.NudgeAlarmTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Full-screen list of open quests shown over other apps (see ScreenTakeover). */
class QuestTakeoverActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && SettingsStore(this).vibrationEnabled) buzz()
        // Close as soon as every quest is completed or snoozed (independent of UI frames).
        lifecycleScope.launch {
            ReminderService.dueQuests.collectLatest { quests ->
                if (quests.isEmpty()) {
                    delay(400)
                    finish()
                }
            }
        }
        setContent {
            NudgeAlarmTheme {
                val quests by ReminderService.dueQuests.collectAsState()
                QuestTakeoverScreen(
                    quests = quests,
                    onComplete = { sendAction(ReminderService.ACTION_DONE_FROM_UI, it) },
                    onSnooze = { id, minutes -> sendAction(ReminderService.ACTION_SNOOZE_FROM_UI, id, minutes) },
                    onOpenApp = {
                        startActivity(Intent(this, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                        finish()
                    },
                    onLater = { finish() }
                )
            }
        }
    }

    private fun sendAction(action: String, ruleId: String, snoozeMinutes: Int? = null) {
        startService(Intent(this, ReminderService::class.java).apply {
            this.action = action
            putExtra(ReminderService.EXTRA_RULE_ID, ruleId)
            if (snoozeMinutes != null) putExtra(ReminderService.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
        })
    }

    private fun buzz() {
        try {
            getSystemService(Vibrator::class.java)?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 120), -1))
        } catch (_: Exception) {
        }
    }
}

internal const val TAKEOVER_LATER_DELAY_SECONDS = 3

@Composable
internal fun QuestTakeoverScreen(
    quests: List<ReminderService.ActiveReminder>,
    onComplete: (String) -> Unit,
    onSnooze: (String, Int) -> Unit,
    onOpenApp: () -> Unit,
    onLater: () -> Unit,
    laterDelaySeconds: Int = TAKEOVER_LATER_DELAY_SECONDS
) {
    var countdown by remember { mutableIntStateOf(laterDelaySeconds) }
    LaunchedEffect(Unit) {
        while (countdown > 0) {
            delay(1000)
            countdown--
        }
    }
    // Back only works once the short countdown has passed, so it can't be swiped away by reflex.
    BackHandler(enabled = true) { if (countdown == 0) onLater() }

    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MegadriveBlack)
            .safeDrawingPadding()
            .padding(16.dp)
            .testTag("questTakeover")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text("! UNFINISHED QUESTS", color = MegadriveRed, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "${quests.size} open — handle them before you continue",
                color = MegadriveGold,
                fontSize = 15.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
            )
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(quests, key = { it.occurrenceKey }) { quest ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(2.dp, MegadriveGold, RoundedCornerShape(6.dp))
                            .background(MegadriveSurface, RoundedCornerShape(6.dp))
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(quest.title.uppercase(), color = MegadriveGold, fontSize = 20.sp,
                                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(timeFormat.format(Date(quest.triggeredAt)), color = MegadriveCyan, fontSize = 14.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onComplete(quest.ruleId) },
                                colors = ButtonDefaults.buttonColors(containerColor = MegadriveGreen, contentColor = MegadriveBlack),
                                modifier = Modifier.weight(1.4f).height(52.dp).testTag("takeoverComplete")
                            ) { Text("COMPLETE", fontWeight = FontWeight.Bold) }
                            OutlinedButton(
                                onClick = { onSnooze(quest.ruleId, 15) },
                                modifier = Modifier.weight(1f).height(52.dp).testTag("takeoverSnooze")
                            ) { Text("15 MIN", color = MegadriveCyan) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenApp, modifier = Modifier.weight(1f).height(52.dp)) {
                    Text("OPEN APP", color = MegadriveCyan)
                }
                OutlinedButton(
                    onClick = onLater,
                    enabled = countdown == 0,
                    modifier = Modifier.weight(1f).height(52.dp).testTag("takeoverLater")
                ) {
                    Text(if (countdown == 0) "LATER" else "LATER ($countdown)", color = MegadriveRed)
                }
            }
        }
    }
}
