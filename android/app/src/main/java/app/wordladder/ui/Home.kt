package app.wordladder.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.wordladder.data.Role
import app.wordladder.data.Store

@Composable
fun HomeScreen() {
    val app = LocalApp.current
    val p = app.profile ?: return
    var today by remember { mutableStateOf<Int?>(null) }
    var wins by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(p.circleId) { today = runCatching { Store.todaysWords(p.circleId, 50).size }.getOrNull() }
    DisposableEffect(p.circleId) {
        val reg = Store.subscribeWins(p.circleId) { wins = it.size }
        onDispose { reg.remove() }
    }
    val survivor = p.actsAsSurvivor

    ScreenFrame(actions = {
        if (survivor) {
            BigButton("I’m stuck on a word", { app.screen = Screen.STUCK }, Kind.PRIMARY, emoji = "📷",
                note = "Point the camera at the thing")
            BigButton("Describe it", { app.screen = Screen.DESCRIBE }, emoji = "🧩")
        }
        BigButton("Practice", { app.screen = Screen.PRACTICE }, emoji = "✨")
        BigButton("Words found again", { app.screen = Screen.WALL }, if (survivor) Kind.NORMAL else Kind.PRIMARY, emoji = "❤️")
    }) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            AssetImage("brand/icon.jpg", Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)))
            Spacer(Modifier.width(12.dp))
            Text("WordLadder", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = { app.screen = Screen.SETTINGS }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings", modifier = Modifier.size(30.dp))
            }
        }
        if (p.role == Role.DEMO) {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Text("👀 Demo account. “Dad” is made up, and this copy is yours alone to try.",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
            }
        }
        Text(if (survivor) "Take your time." else "Hello, ${p.displayName}.", style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat(today, if (today == 1) "word today" else "words today", Modifier.weight(1f)) { app.screen = Screen.PRACTICE }
            Stat(wins, "found again", Modifier.weight(1f)) { app.screen = Screen.WALL }
        }
    }
}

@Composable
private fun Stat(n: Int?, label: String, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier, onClick = onClick) {
        Text(n?.toString() ?: "–", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
