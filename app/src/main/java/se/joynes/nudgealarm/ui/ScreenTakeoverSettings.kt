package se.joynes.nudgealarm.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import se.joynes.nudgealarm.notification.ScreenTakeover
import se.joynes.nudgealarm.storage.SettingsStore
import se.joynes.nudgealarm.ui.theme.MegadriveRed

internal val TAKEOVER_COOLDOWN_CHOICES = listOf(0, 5, 10, 30, 60)

internal fun takeoverCooldownLabel(minutes: Int) = if (minutes == 0) "EVERY UNLOCK" else "${minutes}M"

@Composable
fun ScreenTakeoverSettings() {
    val context = LocalContext.current
    val settings = remember { SettingsStore(context) }
    var enabled by remember { mutableStateOf(settings.screenTakeoverEnabled) }
    var cooldown by remember { mutableIntStateOf(settings.screenTakeoverCooldownMinutes) }
    var overlayAllowed by remember { mutableStateOf(ScreenTakeover.canDrawOverlays(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) overlayAllowed = ScreenTakeover.canDrawOverlays(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    fun openOverlaySettings() {
        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, MegadriveRed, RoundedCornerShape(4.dp))
            .testTag("screenTakeoverSettings"),
        shape = RoundedCornerShape(4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(">> SCREEN TAKEOVER", style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold, color = MegadriveRed)
                    Text("Show open quests full screen when you unlock the phone or a new quest fires. Works with the phone on silent.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        settings.screenTakeoverEnabled = it
                        if (it && !overlayAllowed) openOverlaySettings()
                    },
                    modifier = Modifier.testTag("screenTakeoverSwitch"),
                    colors = SwitchDefaults.colors(checkedThumbColor = MegadriveRed,
                        checkedTrackColor = MegadriveRed.copy(alpha = 0.5f))
                )
            }
            if (enabled && !overlayAllowed) {
                Text("Needs \"Display over other apps\" permission.", color = MegadriveRed,
                    style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = ::openOverlaySettings) { Text("GRANT PERMISSION") }
            }
            if (enabled) {
                Text("Repeat on unlock at most every:", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TAKEOVER_COOLDOWN_CHOICES) { minutes ->
                        FilterChip(
                            selected = cooldown == minutes,
                            onClick = {
                                cooldown = minutes
                                settings.screenTakeoverCooldownMinutes = minutes
                            },
                            label = { Text(takeoverCooldownLabel(minutes)) }
                        )
                    }
                }
            }
        }
    }
}
