package app.wordladder.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wordladder.data.Store
import app.wordladder.data.Win

private fun hints(n: Int) = when {
    n >= 4 -> "needed the word"
    n == 0 -> "no hints"
    n == 1 -> "1 hint"
    else -> "$n hints"
}

/** Family "words found again" wall. Live via Firestore. */
@Composable
fun WallScreen() {
    val app = LocalApp.current
    val profile = app.profile ?: return
    val ctx = LocalContext.current
    var wins by remember { mutableStateOf<List<Win>?>(null) }
    var code by remember { mutableStateOf("") }
    LaunchedEffect(profile.circleId) { code = runCatching { Store.inviteCode(profile.circleId) }.getOrDefault("") }
    DisposableEffect(profile.circleId) {
        val reg = Store.subscribeWins(profile.circleId) { wins = it }
        onDispose { reg.remove() }
    }
    val cs = MaterialTheme.colorScheme

    ScreenFrame(onBack = { app.screen = Screen.HOME }, title = "Words found again") {
        val list = wins
        when {
            list == null -> Thinking("Loading…")
            list.isEmpty() -> {
                Spacer(Modifier.height(24.dp))
                Centered { IconTile(Icons.Rounded.Favorite, cs.tertiaryContainer, cs.tertiary, 112.dp) }
                Text("Nothing here yet", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth())
                Muted("When a word comes back with fewer hints than before, it shows up here.", center = true,
                    modifier = Modifier.fillMaxWidth())
            }
            else -> {
                Muted("${list.size} word${if (list.size == 1) "" else "s"} came back with less help.")
                list.forEach { w -> WinRow(w, profile.uid in w.reactions) { Store.react(profile.circleId, w.id, profile.uid) } }
            }
        }

        if (code.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Card(Modifier.fillMaxWidth(), color = cs.primaryContainer, padding = 20.dp) {
                Eyebrow("Family invite code")
                Spacer(Modifier.height(6.dp))
                Text(code, style = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 6.sp),
                    color = cs.primary)
                Spacer(Modifier.height(6.dp))
                Text("Family can join on their own phone with this code and send hearts.",
                    style = MaterialTheme.typography.bodyMedium, color = cs.onPrimaryContainer)
                Spacer(Modifier.height(14.dp))
                BigButton("Share the code", {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(
                        Intent.EXTRA_TEXT, "Join me on WordLadder. My family invite code is $code",
                    )
                    ctx.startActivity(Intent.createChooser(send, null))
                }, Kind.PRIMARY, icon = Icons.Rounded.Share)
            }
        }
    }
}

@Composable
private fun WinRow(w: Win, mine: Boolean, onHeart: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val hearts = w.reactions.size
    Card(Modifier.fillMaxWidth(), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WordPic(w.word, 72)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(w.word.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.TrendingDown, null, Modifier.size(18.dp), tint = cs.primary)
                    Spacer(Modifier.width(6.dp))
                    Text("Now: ${hints(w.latestCueLevel)}", style = MaterialTheme.typography.titleSmall, color = cs.primary)
                }
                Muted("Before: ${hints(w.firstCueLevel)}")
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                onClick = onHeart, shape = RoundedCornerShape(18.dp),
                color = if (mine) cs.tertiaryContainer else cs.surface, contentColor = cs.tertiary,
                border = if (mine) null else BorderStroke(2.dp, cs.outline),
                modifier = Modifier.heightIn(min = 56.dp).semantics { contentDescription = if (mine) "Heart sent" else "Send a heart" },
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (mine) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null, Modifier.size(26.dp))
                    if (hearts > 0) { Spacer(Modifier.width(6.dp)); Text("$hearts", style = MaterialTheme.typography.titleMedium) }
                }
            }
        }
    }
}
