package app.wordladder.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.wordladder.ai.Hybrid
import app.wordladder.data.CueKind
import app.wordladder.data.Role as DataRole
import kotlinx.coroutines.launch

private val ORDERS = listOf(
    listOf(CueKind.USE, CueKind.CATEGORY, CueKind.FIRST_SOUND) to "Use → category → first sound",
    listOf(CueKind.FIRST_SOUND, CueKind.USE, CueKind.CATEGORY) to "First sound → use → category",
    listOf(CueKind.CATEGORY, CueKind.USE, CueKind.FIRST_SOUND) to "Category → use → first sound",
)

@Composable
fun SettingsScreen() {
    val app = LocalApp.current
    val profile = app.profile ?: return
    val p = profile.prefs
    val scope = rememberCoroutineScope()
    var model by remember { mutableStateOf<String?>(null) }
    var state by remember { mutableStateOf<Hybrid.DeviceState?>(null) }
    var confirm by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { state = Hybrid.deviceState() }

    ScreenFrame(onBack = { app.screen = Screen.HOME }) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Toggle("Read hints aloud", p.speakHints) { app.setPrefs(p.copy(speakHints = it)) }
        Toggle("Allow photos to go to the cloud when this phone can’t read them", p.cloudPhotoOptIn) {
            app.setPrefs(p.copy(cloudPhotoOptIn = it))
        }
        Toggle("Show where the AI ran (on device / cloud)", p.showSourceBadge) { app.setPrefs(p.copy(showSourceBadge = it)) }
        Toggle("Left-hand layout", p.leftHanded) { app.setPrefs(p.copy(leftHanded = it)) }

        Text("Hint order", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        ORDERS.forEach { (order, label) ->
            Row(
                Modifier.fillMaxWidth().selectable(p.cueOrder == order, role = Role.RadioButton) { app.setPrefs(p.copy(cueOrder = order)) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(p.cueOrder == order, onClick = null)
                Spacer(Modifier.width(12.dp))
                Text(label, style = MaterialTheme.typography.bodyLarge)
            }
        }

        Text("On-device AI", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        Muted(
            when (state) {
                null -> "Checking this phone…"
                Hybrid.DeviceState.AVAILABLE -> "📱 Ready. Hints and photos are handled on this phone, even offline."
                Hybrid.DeviceState.DOWNLOADING -> "Downloading the on-device model…"
                Hybrid.DeviceState.DOWNLOADABLE -> "This phone can run AI on the device. Download the model once to use it offline."
                Hybrid.DeviceState.UNAVAILABLE -> "This phone can’t run the on-device model. The cloud is used where you allow it."
            },
        )
        if (state == Hybrid.DeviceState.DOWNLOADABLE) {
            BigButton("Prepare on-device model", {
                scope.launch {
                    model = "Getting the on-device model ready…"
                    val ok = runCatching { Hybrid.prepareOnDevice { model = it } }.getOrDefault(false)
                    model = if (ok) "📱 On-device model ready. Works offline." else "The download didn’t finish. Please try again on Wi-Fi."
                    state = Hybrid.deviceState()
                }
            }, emoji = "📥")
        }
        model?.let { Muted(it) }

        Spacer(Modifier.padding(top = 8.dp))
        BigButton(if (profile.role == DataRole.DEMO) "Leave the demo" else "Start over", { confirm = true },
            Kind.QUIET, emoji = "↺")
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
private fun Toggle(label: String, on: Boolean, set: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = set).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Switch(on, onCheckedChange = null)
    }
}
