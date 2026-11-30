package app.wordladder.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.wordladder.ai.Hybrid
import app.wordladder.ai.ModelState
import app.wordladder.data.CueKind
import app.wordladder.data.Role as DataRole

private val ORDERS = listOf(
    listOf(CueKind.USE, CueKind.CATEGORY, CueKind.FIRST_SOUND) to "What it’s for → kind → first sound",
    listOf(CueKind.FIRST_SOUND, CueKind.USE, CueKind.CATEGORY) to "First sound → what it’s for → kind",
    listOf(CueKind.CATEGORY, CueKind.USE, CueKind.FIRST_SOUND) to "Kind → what it’s for → first sound",
)

@Composable
fun SettingsScreen() {
    val app = LocalApp.current
    val profile = app.profile ?: return
    val p = profile.prefs
    val state by rememberModelState()
    var confirm by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    LaunchedEffect(Unit) { Hybrid.recheck() }

    ScreenFrame(onBack = { app.screen = Screen.HOME }, title = "Settings") {
        Eyebrow("Hints")
        Card(Modifier.fillMaxWidth(), padding = 0.dp) {
            Toggle(Icons.AutoMirrored.Rounded.VolumeUp, "Read hints aloud", null, p.speakHints) { app.setPrefs(p.copy(speakHints = it)) }
            HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = cs.outlineVariant)
            Toggle(Icons.Rounded.Visibility, "Skip hints, show the word straight away",
                "Photos and Describe it open with the word. Practice still gives hints.", p.skipHints) { app.setPrefs(p.copy(skipHints = it)) }
            HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = cs.outlineVariant)
            Column(Modifier.padding(18.dp)) {
                Text("Hint order", style = MaterialTheme.typography.titleMedium)
                ORDERS.forEach { (order, label) ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            .selectable(p.cueOrder == order, role = Role.RadioButton) { app.setPrefs(p.copy(cueOrder = order)) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(p.cueOrder == order, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        Eyebrow("Privacy", Modifier.padding(top = 8.dp))
        Card(Modifier.fillMaxWidth(), padding = 0.dp) {
            Toggle(Icons.Rounded.Cloud, "Let the cloud help with photos", "Only when this phone can’t name the thing",
                p.cloudPhotoOptIn) { app.setPrefs(p.copy(cloudPhotoOptIn = it)) }
            HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = cs.outlineVariant)
            Toggle(Icons.Rounded.Insights, "Show where the AI ran", "On device or cloud", p.showSourceBadge) {
                app.setPrefs(p.copy(showSourceBadge = it))
            }
        }

        Eyebrow("Layout", Modifier.padding(top = 8.dp))
        Card(Modifier.fillMaxWidth(), padding = 0.dp) {
            Toggle(Icons.Rounded.PanTool, "Left-hand layout", "Main buttons on the left, for your thumb", p.leftHanded) { app.setPrefs(p.copy(leftHanded = it)) }
        }

        Eyebrow("On-device AI", Modifier.padding(top = 8.dp))
        Card(Modifier.fillMaxWidth(), padding = 18.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PhoneAndroid, null, Modifier.size(28.dp),
                    tint = if (state == ModelState.Available) cs.primary else cs.onSurfaceVariant)
                Spacer(Modifier.width(16.dp))
                Text(
                    when (state) {
                        ModelState.Checking -> "Checking this phone…"
                        ModelState.Available -> "Ready. Hints and photos stay on this phone, even offline."
                        is ModelState.Downloading -> "Getting the on-device model ready. You can keep using the app."
                        ModelState.Downloadable -> "This phone can run AI itself. Download the model once to use it offline."
                        is ModelState.Failed -> "This phone can run AI itself, once the model is downloaded."
                        ModelState.Unavailable -> "This phone can’t run the on-device model. The cloud is used where you allow it."
                    },
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
                )
            }
            when (val s = state) {
                ModelState.Downloadable -> {
                    Spacer(Modifier.padding(top = 12.dp))
                    BigButton("Download the model", Hybrid::startDownload, icon = Icons.Rounded.Download, note = "One time, best on Wi-Fi")
                }
                is ModelState.Downloading -> ModelProgress(s, Modifier.padding(top = 12.dp))
                is ModelState.Failed -> {
                    Muted(s.message, Modifier.padding(top = 8.dp))
                    Spacer(Modifier.padding(top = 4.dp))
                    BigButton("Try again", Hybrid::startDownload, icon = Icons.Rounded.Refresh)
                }
                else -> {}
            }
        }

        Spacer(Modifier.padding(top = 4.dp))
        BigButton(if (profile.role == DataRole.DEMO) "Leave the demo" else "Start over", { confirm = true },
            Kind.QUIET, icon = Icons.Rounded.RestartAlt)
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            text = {
                Text(
                    if (profile.role == DataRole.DEMO) "Leave the demo and start again from the first screen?"
                    else "Start over? This phone will forget this account and its history.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            confirmButton = { TextButton({ confirm = false; app.startOver() }) { Text("Yes, start over") } },
            dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Toggle(icon: ImageVector, label: String, note: String?, on: Boolean, set: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).toggleable(on, role = Role.Switch, onValueChange = set)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(26.dp), tint = cs.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            if (note != null) Muted(note)
        }
        Spacer(Modifier.width(12.dp))
        Switch(on, onCheckedChange = null, colors = androidx.compose.material3.SwitchDefaults.colors(
            uncheckedTrackColor = cs.surfaceContainerHigh, uncheckedThumbColor = cs.onSurfaceVariant, uncheckedBorderColor = cs.onSurfaceVariant,
        ))
    }
}
