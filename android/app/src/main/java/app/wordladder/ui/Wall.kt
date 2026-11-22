package app.wordladder.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.wordladder.data.Store
import app.wordladder.data.Win

private fun hints(n: Int) = when {
    n >= 4 -> "the word shown"
    n == 0 -> "no hints"
    n == 1 -> "1 hint"
    else -> "$n hints"
}

/** Family "words found again" wall. Live via Firestore. */
@Composable
fun WallScreen() {
    val app = LocalApp.current
    val profile = app.profile ?: return
    var wins by remember { mutableStateOf<List<Win>>(emptyList()) }
    var code by remember { mutableStateOf("") }
    LaunchedEffect(profile.circleId) { code = runCatching { Store.inviteCode(profile.circleId) }.getOrDefault("") }
    DisposableEffect(profile.circleId) {
        val reg = Store.subscribeWins(profile.circleId) { wins = it }
        onDispose { reg.remove() }
    }

    ScreenFrame(onBack = { app.screen = Screen.HOME }) {
        Text("Words found again", style = MaterialTheme.typography.headlineMedium)
        if (wins.isEmpty()) Muted("Nothing yet. Wins show up here when a word comes back with fewer hints.")
        wins.forEach { w ->
            val hearts = w.reactions.size
            val mine = profile.uid in w.reactions
            Card(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WordPic(w.word, 72)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(w.word.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleLarge)
                        Muted("found with ${hints(w.latestCueLevel)} (was ${hints(w.firstCueLevel)})")
                    }
                    val label = "❤️ ${if (hearts > 0) hearts else ""}".trim()
                    val m = Modifier.semantics { contentDescription = "Send a heart" }
                    if (mine) FilledTonalButton({ Store.react(profile.circleId, w.id, profile.uid) }, m) { Text(label) }
                    else OutlinedButton({ Store.react(profile.circleId, w.id, profile.uid) }, m) { Text(label) }
                }
            }
        }
        if (code.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Muted("Family invite code")
                Text(code, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                Muted("Family can join from their own phone with this code and send hearts.")
            }
        }
    }
}
