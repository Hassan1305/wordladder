package app.wordladder.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.wordladder.data.Demo
import app.wordladder.data.Profile
import app.wordladder.data.Store
import kotlinx.coroutines.launch

/** Pseudonyms only ("Dad", "Sam"). No real names or other personal data. */
@Composable
fun OnboardScreen(uid: String) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var joining by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf<String?>(null) }
    var err by remember { mutableStateOf<String?>(null) }

    fun run(label: String, block: suspend () -> Profile) = scope.launch {
        err = null
        busy = label
        try {
            app.ready(block())
        } catch (e: Exception) {
            err = if (e is Store.InviteNotFound) "That invite code wasn’t found. Please check it and try again."
            else "That didn’t work. Please check the connection and try again."
        } finally {
            busy = null
        }
    }

    ScreenFrame(actions = {
        when {
            busy != null -> {}
            !joining -> {
                BigButton("I want help finding words", { run("Setting up…") { Store.createCircle(uid, "Me") } }, Kind.PRIMARY, emoji = "🙋")
                BigButton("I’m family", { joining = true }, emoji = "👪")
                BigButton(
                    "Explore a demo account", { run("Opening the demo…") { Demo.createAccount(uid) } }, Kind.QUIET, emoji = "👀",
                    note = "Two weeks of a made-up user’s words, wins and a ready practice deck. Yours alone to try.",
                )
            }
            else -> {
                BigButton("Join", { run("Joining…") { Store.joinCircle(uid, code, name.trim().ifEmpty { "Family" }) } }, Kind.PRIMARY,
                    emoji = "🔗", enabled = code.trim().length >= 6)
                BigButton("Back", { joining = false }, Kind.QUIET, emoji = "⬅️")
            }
        }
    }) {
        Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            AssetImage("brand/icon.jpg", Modifier.size(112.dp).clip(RoundedCornerShape(28.dp)))
            Text("WordLadder", style = MaterialTheme.typography.headlineMedium)
            Text("When a word won’t come, get one gentle hint at a time.", style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center)
            Muted("Photos stay on this phone. A support for speech therapy, not a replacement.")
        }
        Spacer(Modifier.height(8.dp))
        val b = busy
        if (b != null) Thinking(b)
        else if (joining) {
            Muted("Ask for the invite code shown on their “Words found again” screen.")
            OutlinedTextField(code, { code = it.uppercase().take(6) }, Modifier.fillMaxWidth(), label = { Text("Invite code") },
                singleLine = true, textStyle = MaterialTheme.typography.titleLarge,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false))
            OutlinedTextField(name, { name = it.take(24) }, Modifier.fillMaxWidth(), label = { Text("Nickname, e.g. Sam") },
                singleLine = true, textStyle = MaterialTheme.typography.titleLarge)
        }
        err?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge) }
    }
}
